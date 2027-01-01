package net.macolabo.sform2.domain.services.FormPostData

import net.macolabo.sform2.domain.models.daos.{FormColDAO, FormColSelectDAO, FormDAO, PostdataDAO}
import net.macolabo.sform2.domain.models.entity.Postdata
import net.macolabo.sform2.domain.models.entity.form.{Form, FormCol, FormColSelect}
import net.macolabo.sform2.domain.models.helper.SformTestHelper
import net.macolabo.sform2.domain.services.FormPostData.list.{FormPostDataCol, FormPostDataListRequest, FormPostDataListResponse, FormPostDataListService, FormPostDataRow}
import org.mockito.ArgumentMatchersSugar._
import org.mockito.MockitoSugar
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.{JsNull, JsValue, Json}

import java.time.{ZoneId, ZonedDateTime}

class FormPostDataListServiceSpec extends AnyWordSpec with Matchers with MockitoSugar with SformTestHelper {

  private val created = ZonedDateTime.of(2026, 12, 1, 9, 30, 0, 0, ZoneId.systemDefault())

  private def setUp(cols: List[FormCol], postdata: List[Postdata], total: Int = -1, selects: Map[Int, List[(String, String)]] = Map.empty) = {
    val formDAO = mock[FormDAO]
    val formColDAO = mock[FormColDAO]
    val formColSelectDAO = mock[FormColSelectDAO]
    val postdataDAO = mock[PostdataDAO]
    when(formDAO.findByHashedId(*, *)(*)).thenReturn(None)
    when(formDAO.findByHashedId(eqTo("hoge"), eqTo("form1"))(*)).thenReturn(Some(testForm))
    when(formColDAO.getList(eqTo(BigInt(1)))(*)).thenReturn(cols)
    when(formColSelectDAO.getList(*, *)(*)).thenReturn(List.empty)
    selects.foreach { case (colId, opts) =>
      when(formColSelectDAO.getList(eqTo(BigInt(1)), eqTo(BigInt(colId)))(*)).thenReturn(opts.map { case (v, n) => select(colId, v, n) })
    }
    when(postdataDAO.listByForm(*, *, *, *)(*)).thenReturn(postdata)
    when(postdataDAO.countByForm(*, *)(*)).thenReturn(if (total < 0) postdata.size else total)
    (new FormPostDataListService(formDAO, formColDAO, formColSelectDAO, postdataDAO), postdataDAO)
  }

  private def request(page: Int = 1, perPage: Int = 50, includeDeleted: Boolean = false) =
    FormPostDataListRequest("form1", page, perPage, includeDeleted)

  "FormPostDataListService.list" must {
    "項目を col_index 順の列にし、各送信データを列ごとの値と送信日時にする" in {
      val (service, _) = setUp(
        List(col(2, "mail", "メール", 2), col(1, "name", "氏名", 1)),
        List(postdata(10, Json.obj("name" -> "山田", "mail" -> "a@example.com")))
      )

      val res = service.list("hoge", request()).get

      res.form_name mustBe "フォーム1"
      res.cols mustBe List(FormPostDataCol("name", "氏名", deleted = false), FormPostDataCol("mail", "メール", deleted = false))
      res.rows mustBe List(FormPostDataRow(10, Some("2026-12-01 09:30:00"), Map("name" -> "山田", "mail" -> "a@example.com")))
      res.total mustBe 1
    }

    "送信後に追加された項目は、古い送信データでは値が無い" in {
      val (service, _) = setUp(
        List(col(1, "name", "氏名", 1), col(2, "tel", "電話", 2)),
        List(postdata(10, Json.obj("name" -> "山田")))
      )

      val res = service.list("hoge", request()).get

      res.cols.map(_.col_id) mustBe List("name", "tel")
      res.rows.head.values mustBe Map("name" -> "山田")
    }

    "include_deleted = false なら、削除済みの項目は列に出さない" in {
      val (service, _) = setUp(
        List(col(1, "name", "氏名", 1)),
        List(postdata(10, Json.obj("name" -> "山田", "old" -> "x")))
      )

      val res = service.list("hoge", request()).get

      res.cols.map(_.col_id) mustBe List("name")
      res.rows.head.values mustBe Map("name" -> "山田")
    }

    "include_deleted = true なら、削除済みの項目を現在の項目の後ろに出現順で追加する" in {
      val (service, _) = setUp(
        List(col(1, "name", "氏名", 1), col(2, "tel", "電話", 2)),
        List(
          postdata(11, Json.obj("name" -> "佐藤", "old2" -> "y")),
          postdata(10, Json.obj("name" -> "山田", "old1" -> "x", "old2" -> "z"))
        )
      )

      val res = service.list("hoge", request(includeDeleted = true)).get

      res.cols mustBe List(
        FormPostDataCol("name", "氏名", deleted = false),
        FormPostDataCol("tel", "電話", deleted = false),
        FormPostDataCol("old2", "old2", deleted = true),
        FormPostDataCol("old1", "old1", deleted = true)
      )
      res.rows.map(_.values) mustBe List(
        Map("name" -> "佐藤", "old2" -> "y"),
        Map("name" -> "山田", "old1" -> "x", "old2" -> "z")
      )
    }

    "文字列以外の値も文字列にする（配列はカンマ区切り、null は値なし）" in {
      val (service, _) = setUp(
        List(col(1, "a", "a", 1), col(2, "b", "b", 2), col(3, "c", "c", 3), col(4, "d", "d", 4)),
        List(postdata(10, Json.obj("a" -> 12, "b" -> Json.arr("x", "y", 3), "c" -> JsNull, "d" -> true)))
      )

      val res = service.list("hoge", request()).get

      res.rows.head.values mustBe Map("a" -> "12", "b" -> "x,y,3", "d" -> "true")
    }

    "コンボ・チェックボックス・ラジオの値は選択肢名にする（複数はカンマ区切り、削除された選択肢の値はそのまま）" in {
      val (service, _) = setUp(
        List(col(1, "combo", "コンボ", 1, colType = 2), col(2, "check", "チェック", 2, colType = 3),
          col(3, "radio", "ラジオ", 3, colType = 4), col(4, "text", "テキスト", 4)),
        List(postdata(10, Json.obj("combo" -> "a", "check" -> "1,3,9", "radio" -> "", "text" -> "1"))),
        selects = Map(
          1 -> List("a" -> "選択A"),
          2 -> List("1" -> "いち", "3" -> "さん"),
          3 -> List("x" -> "エックス"),
          4 -> List("1" -> "使われない")
        )
      )

      val res = service.list("hoge", request()).get

      res.rows.head.values mustBe Map("combo" -> "選択A", "check" -> "いち,さん,9", "radio" -> "", "text" -> "1")
    }

    "表示テキスト（非入力項目）は列に出さない" in {
      val (service, _) = setUp(
        List(col(1, "name", "氏名", 1), col(2, "note", "注意書き", 3, colType = 7)),
        List.empty
      )

      service.list("hoge", request()).get.cols.map(_.col_id) mustBe List("name")
    }

    "存在しない・別グループのフォームは None" in {
      val (service, _) = setUp(List.empty, List.empty)

      service.list("other", request()) mustBe None
      service.list("hoge", request().copy(hashed_form_id = "nothing")) mustBe None
    }

    "page と per_page から limit / offset を求め、レスポンスに返す" in {
      val (service, postdataDAO) = setUp(List.empty, List.empty, total = 120)

      val res = service.list("hoge", request(page = 3, perPage = 20)).get

      verify(postdataDAO).listByForm(eqTo("hoge"), eqTo("form1"), eqTo(20), eqTo(40))(*)
      (res.total, res.page, res.per_page) mustBe ((120, 3, 20))
    }

    "page が 1 未満なら 1、per_page が 1 未満なら既定値、上限を超えたら上限にする" in {
      val (service, postdataDAO) = setUp(List.empty, List.empty)

      val res1 = service.list("hoge", request(page = 0, perPage = 0)).get
      verify(postdataDAO).listByForm(eqTo("hoge"), eqTo("form1"), eqTo(FormPostDataListService.DefaultPerPage), eqTo(0))(*)
      (res1.page, res1.per_page) mustBe ((1, FormPostDataListService.DefaultPerPage))

      val res2 = service.list("hoge", request(page = -5, perPage = 100000)).get
      verify(postdataDAO).listByForm(eqTo("hoge"), eqTo("form1"), eqTo(FormPostDataListService.MaxPerPage), eqTo(0))(*)
      res2.per_page mustBe FormPostDataListService.MaxPerPage
    }

    "page が大きすぎても offset が Int を超えない" in {
      val (service, postdataDAO) = setUp(List.empty, List.empty)

      val res = service.list("hoge", request(page = Int.MaxValue, perPage = 50)).get

      val maxPage = Int.MaxValue / 50
      verify(postdataDAO).listByForm(eqTo("hoge"), eqTo("form1"), eqTo(50), eqTo((maxPage - 1) * 50))(*)
      res.page mustBe maxPage
    }
  }

  "FormPostDataListResponse の JSON" must {
    "snake_case のキーで出力する" in {
      val res = FormPostDataListResponse(
        "f", List(FormPostDataCol("c", "n", deleted = true)), List(FormPostDataRow(1, Some("t"), Map("c" -> "v"))), 1, 1, 50
      )

      Json.toJson(res) mustBe Json.parse(
        """{"form_name":"f","cols":[{"col_id":"c","name":"n","deleted":true}],
          |"rows":[{"postdata_id":1,"created":"t","values":{"c":"v"}}],"total":1,"page":1,"per_page":50}""".stripMargin
      )
    }
  }

  private def postdata(id: Int, data: JsValue) =
    Postdata(id, "form1", data, null, null, created, null, created)

  private def col(id: Int, colId: String, name: String, index: Int, colType: Int = 1) =
    FormCol(BigInt(id), BigInt(1), name, colId, index, colType, None, "hoge", "u", "u", created, created)

  private def select(colId: Int, value: String, name: String) =
    FormColSelect(BigInt(colId * 100), BigInt(colId), BigInt(1), 0, name, value, is_default = false, None, None, "hoge", "u", "u", created, created)

  private def testForm = Form(
    BigInt(1), "form1", 1, "フォーム1", "title1", 1, "http://example.com", "http://example.com",
    None, None, None, None, "{}", "hoge", "u", "u", created, created
  )
}
