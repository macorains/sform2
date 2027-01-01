package net.macolabo.sform2.domain.services

import org.apache.pekko.actor.ActorSystem
import org.apache.pekko.testkit.{TestActorRef, TestKit, TestProbe}
import net.macolabo.sform2.domain.models.daos.{FormColDAO, FormColSelectDAO, FormColValidationDAO, FormDAO, PostdataDAO}
import net.macolabo.sform2.domain.models.entity.form.{Form, FormCol, FormColValidation}
import net.macolabo.sform2.domain.models.helper.SformTestHelper
import net.macolabo.sform2.domain.services.Form.FormExecuteService
import net.macolabo.sform2.domain.services.Form.post.FormPostRequest
import net.macolabo.sform2.domain.services.Transfer.TransferReceiver
import org.mockito.ArgumentMatchersSugar._
import org.mockito.MockitoSugar
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpecLike
import play.api.cache.SyncCacheApi
import play.api.libs.json.Json

import java.time.{ZoneId, ZonedDateTime}
import scala.concurrent.ExecutionContext.Implicits.global

class FormExecuteServiceSpec
  extends TestKit(ActorSystem("Test"))
    with AnyWordSpecLike
    with Matchers
    with MockitoSugar
    with SformTestHelper
{
  "FormExecuteService" must {
    "FormExecuteService.load" in {
      val mockCache = mock[SyncCacheApi]
      val mockFormDAO = mock[FormDAO]
      val mockFormColDAO = mock[FormColDAO]
      val mockFormColSelectDAO = mock[FormColSelectDAO]
      val mockFormColValidationDAO = mock[FormColValidationDAO]
      val mockPostdataDAO = mock[PostdataDAO]
      val mockActor = TestActorRef[TransferReceiver]

      val f: Form = testForm
      val c: List[FormCol] = List(testFormCol(1, "fuga", "fuga", 1, 1))

      when(mockFormDAO.findByHashedId(eqTo("Admin"), eqTo("hoge"))(*)).thenReturn(Option(f))
      when(mockFormColDAO.getList(eqTo(BigInt(1)))(*)).thenReturn(c)
      val formService = new FormExecuteService(mockCache, mockFormDAO, mockFormColDAO, mockFormColSelectDAO, mockFormColValidationDAO, mockPostdataDAO, mockActor)
      val loadRequest = Json.parse("{\"hashed_form_id\":\"hoge\", \"receiver_path\":\"http://\", \"cache_id\":null}")
      val result = formService.load(loadRequest, "", "Admin")

      // 生成されたHTMLを表示
      println("*** FormExecuteService.load ***")
      println(result.getOrElse(""))

      // 結果が空ではない
      result.isEmpty mustBe false

      // div開始タグとdiv終了タグの個数が等しい
      "<div".r.findAllIn(result.get).size == "</div".r.findAllIn(result.get).size mustBe true
    }

    "FormExecuteService.validate without errors" in {
      val mockCache = mock[SyncCacheApi]
      val mockFormDAO = mock[FormDAO]
      val mockFormColDAO = mock[FormColDAO]
      val mockFormColSelectDAO = mock[FormColSelectDAO]
      val mockFormColValidationDAO = mock[FormColValidationDAO]
      val mockPostdataDAO = mock[PostdataDAO]
      val mockActor = TestActorRef[TransferReceiver]

      val f: Form = testForm
      val c: List[FormCol] = List(testFormCol(1, "fuga", "fuga", 1, 1))
      val v: FormColValidation = testFormColValidation(1, 1, None, None, None, None, 1, required = true)

      when(mockFormDAO.findByHashedId(eqTo("Admin"), eqTo("hoge"))(*)).thenReturn(Option(f))
      when(mockFormColDAO.getList(eqTo(BigInt(1)))(*)).thenReturn(c)
      when(mockFormColValidationDAO.get(eqTo("Admin"),eqTo(BigInt(1)),eqTo(BigInt(1)))(*)).thenReturn(Option(v))
      val formService = new FormExecuteService(mockCache, mockFormDAO, mockFormColDAO, mockFormColSelectDAO, mockFormColValidationDAO, mockPostdataDAO, mockActor)
      val validateRequestJson =
        s"""
           |{
           |  "hashed_form_id":"hoge",
           |  "postdata": {
           |    "fuga":"1"
           |  },
           |  "cache_id":"foo"
           |}
           |""".stripMargin
      val result = formService.validate(Json.parse(validateRequestJson), "", "Admin")
      println("*** FormExecuteService.validate without errors ***")
      println(result)

      // 結果は空ではない
      result.nonEmpty mustBe true

      val resultContent = result.get

      // バリデーションエラーが無いのでキャッシュに登録されている
      resultContent.cache_id.nonEmpty mustBe true

      // バリデーションエラーのメッセージMapは空である
      resultContent.validate_result.isEmpty mustBe true
    }

    "FormExecuteService.validate with errors" in {
      val mockCache = mock[SyncCacheApi]
      val mockFormDAO = mock[FormDAO]
      val mockFormColDAO = mock[FormColDAO]
      val mockFormColSelectDAO = mock[FormColSelectDAO]
      val mockFormColValidationDAO = mock[FormColValidationDAO]
      val mockPostdataDAO = mock[PostdataDAO]
      val mockActor = TestActorRef[TransferReceiver]

      val f: Form = testForm
      val c: List[FormCol] = List(
        testFormCol(1, "fuga1", "fuga1", 1, 1),
        testFormCol(2, "fuga2", "fuga2", 2, 1),
        testFormCol(3, "fuga3", "fuga3", 3, 1),
        testFormCol(4, "fuga4", "fuga4", 4, 1),
        testFormCol(5, "fuga5", "fuga5", 5, 1),
        testFormCol(6, "fuga6", "fuga6", 6, 1),
        testFormCol(7, "fuga7", "fuga7", 7, 1),
      )
      val v: List[FormColValidation] = List(
        testFormColValidation(1, 1, Some(3), None, None, None, 1, required = true),
        testFormColValidation(2, 2, None, Some(2), None, None, 1, required = true),
        testFormColValidation(3, 3, Some(5), Some(2), None, None, 1, required = true),
        testFormColValidation(4, 4, None, None, Some(4), None, 1, required = true),
        testFormColValidation(5, 5, None, None, None, Some(2), 1, required = true),
        testFormColValidation(6, 6, None, None, Some(4), Some(2), 1, required = true),
        testFormColValidation(7, 7, None, None, None, None, 1, required = true),
      )

      when(mockFormDAO.findByHashedId(eqTo("Admin"), eqTo("hoge"))(*)).thenReturn(Option(f))
      when(mockFormColDAO.getList(eqTo(BigInt(1)))(*)).thenReturn(c)

      c.foreach(col => {
        val targetValidation = v.filter(validation => validation.form_col_id == col.id).last
        when(mockFormColValidationDAO.get(eqTo("Admin"), eqTo(BigInt(1)), eqTo(col.id))(*)).thenReturn(Option(targetValidation))
      })

      val formService = new FormExecuteService(mockCache, mockFormDAO, mockFormColDAO, mockFormColSelectDAO, mockFormColValidationDAO, mockPostdataDAO, mockActor)
      val validateRequestJson =
        s"""
           |{
           |  "hashed_form_id":"hoge",
           |  "postdata": {
           |    "fuga1":"4",
           |    "fuga2":"1",
           |    "fuga3":"6",
           |    "fuga4":"aaaaa",
           |    "fuga5":"b",
           |    "fuga6":"hogehoge",
           |    "fuga7":""
           |  },
           |  "cache_id":"foo"
           |}
           |""".stripMargin
      val result = formService.validate(Json.parse(validateRequestJson), "", "Admin")
      println("*** FormExecuteService.validate with errors ***")
      println(result)

      // 結果は空ではない
      result.nonEmpty mustBe true

      val resultContent = result.get

      // バリデーションエラーがあるのでキャッシュに登録されていない
      resultContent.cache_id.isEmpty mustBe true

      // バリデーションエラーのメッセージMapは空ではない
      resultContent.validate_result.nonEmpty mustBe true
    }

    "FormExecuteService.confirm" must {
      val cacheId = "0f8fad5b-d9cb-469f-a165-70867728950e"
      def confirmRequest(hashedFormId: String, postedValue: String, cid: String = cacheId) =
        Json.obj("hashed_form_id" -> hashedFormId, "postdata" -> Json.obj("fuga" -> postedValue), "cache_id" -> cid)

      def setUp(cached: Option[FormPostRequest], colType: Int = 1) = {
        val mockCache = mock[SyncCacheApi]
        val mockFormDAO = mock[FormDAO]
        val mockFormColDAO = mock[FormColDAO]
        when(mockFormDAO.findByHashedId(*, *)(*)).thenReturn(None)
        when(mockFormDAO.findByHashedId(eqTo("Admin"), eqTo("hoge"))(*)).thenReturn(Option(testForm))
        when(mockFormColDAO.getList(eqTo(BigInt(1)))(*)).thenReturn(List(testFormCol(1, "fuga", "fuga", 1, colType)))
        when(mockCache.get[FormPostRequest](*)(*)).thenReturn(None)
        when(mockCache.get[FormPostRequest](eqTo(cacheId))(*)).thenReturn(cached)
        new FormExecuteService(mockCache, mockFormDAO, mockFormColDAO, mock[FormColSelectDAO], mock[FormColValidationDAO], mock[PostdataDAO], TestProbe().ref)
      }

      "リクエストの postdata ではなく、バリデート済みとしてキャッシュした値を表示する" in {
        val formService = setUp(Some(FormPostRequest("hoge", Some(Json.obj("fuga" -> "validated")), None)))

        val result = formService.confirm(confirmRequest("hoge", "tampered"), "", "Admin").get
        result must include("sform_button_submit")
        result must include("validated")
        result must not include "tampered"
        result must include(s"""value="$cacheId"""")
      }

      "テキストエリアの複数行の値は、改行を <br> にして表示する" in {
        val formService = setUp(Some(FormPostRequest("hoge", Some(Json.obj("fuga" -> "1行目\n2行目")), None)), colType = 5)

        val result = formService.confirm(confirmRequest("hoge", "tampered"), "", "Admin").get
        result must include("""<span id="fuga">1行目<br>2行目</span>""")
      }

      "キャッシュが無ければ確認画面ではなく空の入力画面を返す" in {
        val formService = setUp(None)

        val result = formService.confirm(confirmRequest("hoge", "unvalidated"), "", "Admin").get
        result must include("sform_button_confirm")
        result must not include "sform_button_submit"
        result must not include "unvalidated"
      }

      "別のフォームでバリデートしたキャッシュは使わず、入力画面を返す" in {
        val formService = setUp(Some(FormPostRequest("other-form", Some(Json.obj("fuga" -> "other")), None)))

        val result = formService.confirm(confirmRequest("hoge", "tampered"), "", "Admin").get
        result must not include "sform_button_submit"
        result must not include "other"
        result must not include "tampered"
      }

      "UUID でないキャッシュ ID は無いものとして扱い、入力画面を返す" in {
        val formService = setUp(Some(FormPostRequest("hoge", Some(Json.obj("fuga" -> "validated")), None)))

        val result = formService.confirm(confirmRequest("hoge", "tampered", "foo"), "", "Admin").get
        result must not include "sform_button_submit"
        result must not include "tampered"
      }

      "別グループのフォームは見つからない扱いにする" in {
        val formService = setUp(Some(FormPostRequest("hoge", Some(Json.obj("fuga" -> "validated")), None)))

        formService.confirm(confirmRequest("hoge", "tampered"), "", "OtherGroup") mustBe None
      }
    }

    "FormExecuteService.complete" must {
      val cacheId = "0f8fad5b-d9cb-469f-a165-70867728950e"
      def completeRequest(hashedFormId: String) =
        Json.parse(s"""{"hashed_form_id":"$hashedFormId","cache_id":"$cacheId"}""")

      def setUp(cached: Option[FormPostRequest]) = {
        val mockCache = mock[SyncCacheApi]
        val mockFormDAO = mock[FormDAO]
        val mockPostdataDAO = mock[PostdataDAO]
        when(mockFormDAO.findByHashedId(*, *)(*)).thenReturn(None)
        when(mockFormDAO.findByHashedId(eqTo("Admin"), eqTo("hoge"))(*)).thenReturn(Option(testForm))
        when(mockCache.get[FormPostRequest](eqTo(cacheId))(*)).thenReturn(cached)
        when(mockPostdataDAO.save(*, *, *)(*)).thenReturn(1L)
        val formService = new FormExecuteService(mockCache, mockFormDAO, mock[FormColDAO], mock[FormColSelectDAO], mock[FormColValidationDAO], mockPostdataDAO, TestProbe().ref)
        (formService, mockCache, mockPostdataDAO)
      }

      "同じフォームでバリデートしたデータをフォームのグループで保存し、キャッシュを消す" in {
        val (formService, mockCache, mockPostdataDAO) =
          setUp(Some(FormPostRequest("hoge", Some(Json.obj("fuga" -> "1")), None)))

        formService.complete(completeRequest("hoge"), "", "Admin").nonEmpty mustBe true
        verify(mockPostdataDAO).save(eqTo("hoge"), eqTo("Admin"), eqTo("""{"fuga":"1"}"""))(*)
        verify(mockCache).remove(cacheId)
      }

      "別のフォームでバリデートしたデータは保存しない" in {
        val (formService, mockCache, mockPostdataDAO) =
          setUp(Some(FormPostRequest("other-form", Some(Json.obj("fuga" -> "1")), None)))

        formService.complete(completeRequest("hoge"), "", "Admin") mustBe None
        verify(mockPostdataDAO, never).save(*, *, *)(*)
        verify(mockCache, never).remove(*)
      }

      "別グループのフォームは見つからない扱いにし、保存しない" in {
        val (formService, mockCache, mockPostdataDAO) =
          setUp(Some(FormPostRequest("hoge", Some(Json.obj("fuga" -> "1")), None)))

        formService.complete(completeRequest("hoge"), "", "OtherGroup") mustBe None
        verify(mockPostdataDAO, never).save(*, *, *)(*)
        verify(mockCache, never).remove(*)
      }

      "キャッシュが無ければ保存しない" in {
        val (formService, _, mockPostdataDAO) = setUp(None)

        formService.complete(completeRequest("hoge"), "", "Admin") mustBe None
        verify(mockPostdataDAO, never).save(*, *, *)(*)
      }
    }
  }

  private def testForm = Form(
    BigInt(1),
    "hogehoge",
    1,
    "form1",
    "title1",
    1,
    "http://hoge.net",
    "http://fuga.com",
    Option("input"),
    Option("confirm"),
    Option("complete"),
    Option("close"),
    "{}",
    "Admin",
    "test",
    "test",
    ZonedDateTime.of(2020, 8, 20, 12, 0, 0, 0, ZoneId.of("Asia/Tokyo")),
    ZonedDateTime.of(2020, 8, 20, 12, 0, 0, 0, ZoneId.of("Asia/Tokyo"))
  )

  private def testFormCol(id: BigInt, name: String, col_id: String, col_index:Int, col_type: Int) = FormCol(
    id,
    BigInt(1),
    name,
    col_id,
    col_index,
    col_type,
    None,
    "Admin",
    "test",
    "test",
    ZonedDateTime.of(2020, 8, 20, 12, 0, 0, 0, ZoneId.of("Asia/Tokyo")),
    ZonedDateTime.of(2020, 8, 20, 12, 0, 0, 0, ZoneId.of("Asia/Tokyo"))
  )

  private def testFormColValidation(id: BigInt, formColId: BigInt, maxValue: Option[Int], minValue: Option[Int], maxLength: Option[Int], minLength: Option[Int], inputType: Int, required: Boolean) = FormColValidation(
    id,
    formColId,
    BigInt(1),
    maxValue,
    minValue,
    maxLength,
    minLength,
    inputType,
    required,
    "Admin",
    "test",
    "test",
    ZonedDateTime.of(2020, 8, 20, 12, 0, 0, 0, ZoneId.of("Asia/Tokyo")),
    ZonedDateTime.of(2020, 8, 20, 12, 0, 0, 0, ZoneId.of("Asia/Tokyo"))
  )
}
