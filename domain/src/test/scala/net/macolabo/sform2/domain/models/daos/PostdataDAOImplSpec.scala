package net.macolabo.sform2.domain.models.daos

import net.macolabo.sform2.domain.models.helper.SformTestHelper
import net.macolabo.sform2.domain.models.entity.Postdata
import net.macolabo.sform2.domain.models.entity.form.Form
import net.macolabo.sform2.domain.models.entity.transfer.TransferDetailLog
import org.scalatest.flatspec.FixtureAnyFlatSpec
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import play.api.libs.json.{JsNull, Json}
import scalikejdbc.scalatest.AutoRollback
import scalikejdbc._

import java.time.ZonedDateTime

class PostdataDAOImplSpec extends FixtureAnyFlatSpec  with GuiceOneServerPerSuite with SformTestHelper with AutoRollback {
  behavior of "Postdata"

  private val dao = new PostdataDAOImpl()

  it should "getPostdataByFormHashedId" in { implicit session =>
    val postdata = dao.getPostdataByFormHashedId("aaa", 1)

    assert(postdata.nonEmpty)
  }

  it should "getPostdata" in { implicit session =>
    val postdata = dao.getPostdata("aaa")

    assert(postdata.nonEmpty)
  }

  behavior of "listByForm"

  it should "自分のグループのフォームの送信データだけを、新しい順に返す" in { implicit session =>
    val list = dao.listByForm("hoge", "listform", 10, 0)

    assert(list.map(p => (p.postdata \ "n").as[Int]) == List(4, 3, 2, 1))
    assert(list.forall(_.form_hashed_id == "listform"))
  }

  it should "別グループのフォームとしては取得できない" in { implicit session =>
    assert(dao.listByForm("other", "listform", 10, 0).isEmpty)
    assert(dao.countByForm("other", "listform") == 0)
  }

  it should "user_group が NULL の送信データも、フォームのグループで取得できる" in { implicit session =>
    val list = dao.listByForm("hoge", "listform", 10, 0)

    assert(list.exists(p => (p.postdata \ "n").as[Int] == 1 && p.user_group == null))
  }

  it should "created が同じなら postdata_id の大きい順に並べる" in { implicit session =>
    val list = dao.listByForm("hoge", "listform", 10, 0)
    val sameTime = list.filter(p => (p.postdata \ "n").as[Int] >= 3)

    assert(sameTime.map(_.postdata_id) == sameTime.map(_.postdata_id).sorted.reverse)
  }

  it should "limit / offset で指定したページだけを返す" in { implicit session =>
    assert(dao.listByForm("hoge", "listform", 3, 0).map(p => (p.postdata \ "n").as[Int]) == List(4, 3, 2))
    assert(dao.listByForm("hoge", "listform", 3, 3).map(p => (p.postdata \ "n").as[Int]) == List(1))
  }

  it should "送信データの無いフォームは空" in { implicit session =>
    assert(dao.listByForm("hoge", "emptyform", 10, 0).isEmpty)
    assert(dao.countByForm("hoge", "emptyform") == 0)
  }

  it should "postdata が NULL の行も例外にせず JsNull として返す" in { implicit session =>
    withSQL {
      val c = Postdata.column
      insertInto(Postdata).namedValues(
        c.form_hashed_id -> "emptyform",
        c.postdata -> None,
        c.user_group -> "hoge",
        c.created -> ZonedDateTime.now(),
        c.modified -> ZonedDateTime.now()
      )
    }.update().apply()

    assert(dao.listByForm("hoge", "emptyform", 10, 0).map(_.postdata) == List(JsNull))
  }

  behavior of "countByForm"

  it should "ページングに関係なく、そのフォームの全件数を返す" in { implicit session =>
    assert(dao.countByForm("hoge", "listform") == 4)
  }

  behavior of "save"

  it should "user_group と作成・更新日時を保存する" in { implicit session =>
    val id = dao.save("emptyform", "hoge", """{"x":"1"}""")

    val saved = withSQL {
      val pd = Postdata.syntax("pd")
      select(pd.postdata_id, pd.form_hashed_id, pd.postdata, pd.user_group, pd.created_user, pd.created, pd.modified_user, pd.modified)
        .from(Postdata as pd).where.eq(pd.postdata_id, id)
    }.map(rs => Postdata(rs)).single().apply().get

    assert(saved.form_hashed_id == "emptyform")
    assert(saved.user_group == "hoge")
    assert(saved.postdata == Json.obj("x" -> "1"))
    assert(saved.created != null)
    assert(saved.modified != null)
    assert(dao.countByForm("hoge", "emptyform") == 1)
  }

  /*
  Fixture
  */
  override def fixture(implicit session: DBSession): Unit = {
    val postdata_id = insertPostdata("aaa", """{"a":"xxx"}""", Some("hoge"), ZonedDateTime.now())

    withSQL {
      val c = TransferDetailLog.column
      insertInto(TransferDetailLog).namedValues(
        c.postdata_id -> postdata_id,
        c.transfer_type_id -> 1,
        c.status -> 0,
        c.postdata -> """{"a":"xxx"}""",
        c.modified_postdata -> """{"a":"xxx"}""",
        c.result_code -> 1,
        c.message -> """{"msg":"hoge"}""",
        c.user_group -> "hoge",
        c.created_user -> "fuga",
        c.created -> ZonedDateTime.now(),
        c.modified_user -> "fuga",
        c.modified -> ZonedDateTime.now()
      )
    }.update().apply()

    insertForm("listform", "hoge")
    insertForm("emptyform", "hoge")
    insertForm("otherform", "other")

    val base = ZonedDateTime.of(2026, 1, 1, 12, 0, 0, 0, java.time.ZoneId.systemDefault())
    // 実際の送信データと同じく user_group が NULL の行
    insertPostdata("listform", """{"n":1}""", None, base)
    insertPostdata("listform", """{"n":2}""", Some("hoge"), base.plusMinutes(1))
    insertPostdata("listform", """{"n":3}""", Some("hoge"), base.plusMinutes(2))
    insertPostdata("listform", """{"n":4}""", Some("hoge"), base.plusMinutes(2))
    insertPostdata("otherform", """{"n":99}""", Some("other"), base)
  }

  private def insertForm(hashedId: String, userGroup: String)(implicit session: DBSession): Unit = {
    withSQL {
      val c = Form.column
      insertInto(Form).namedValues(
        c.hashed_id -> hashedId,
        c.form_index -> 1,
        c.name -> hashedId,
        c.title -> hashedId,
        c.status -> 1,
        c.cancel_url -> "http://example.com",
        c.complete_url -> "http://example.com",
        c.form_data -> "{}",
        c.user_group -> userGroup,
        c.created_user -> "foo",
        c.modified_user -> "foo",
        c.created -> ZonedDateTime.now(),
        c.modified -> ZonedDateTime.now()
      )
    }.update().apply()
  }

  private def insertPostdata(hashedId: String, postdata: String, userGroup: Option[String], created: ZonedDateTime)(implicit session: DBSession): Long = {
    withSQL {
      val c = Postdata.column
      insertInto(Postdata).namedValues(
        c.form_hashed_id -> hashedId,
        c.postdata -> postdata,
        c.user_group -> userGroup,
        c.created_user -> "fuga",
        c.created -> created,
        c.modified_user -> "fuga",
        c.modified -> created
      )
    }.updateAndReturnGeneratedKey("postdata_id").apply()
  }
}
