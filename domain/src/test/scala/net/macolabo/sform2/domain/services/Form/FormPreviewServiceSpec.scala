package net.macolabo.sform2.domain.services.Form

import net.macolabo.sform2.domain.services.Form.preview.{FormPreviewColRequest, FormPreviewColSelectRequest, FormPreviewRequest, FormPreviewService}
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.PlaySpec
import play.api.libs.json.Json

class FormPreviewServiceSpec extends PlaySpec with Matchers {

  private val service = new FormPreviewService

  private def select(index: Int, value: String, isDefault: Boolean = false) =
    FormPreviewColSelectRequest(index, s"label_$value", value, isDefault)

  private val cols = List(
    // col_index の順に並べ替えられることを確認するため、わざと逆順にしている
    FormPreviewColRequest("備考", "note", 2, 5, None, Nil),
    FormPreviewColRequest("色", "color", 1, 2, None, List(select(2, "b"), select(1, "r"))),
    FormPreviewColRequest("趣味", "hobby", 0, 3, None, List(select(0, "book", isDefault = true), select(1, "movie", isDefault = true)))
  )

  private def request(screen: String) = FormPreviewRequest(
    screen, Some("<p>入力</p>"), Some("<p>確認</p>"), Some("<p>完了</p>"), Some("https://example.com/done"), cols
  )

  "FormPreviewService.preview" must {
    "input: 入力画面を項目の順番どおりに出力する" in {
      val html = service.preview(request("input")).get.html
      html must include("<p>入力</p>")
      html.indexOf("hobby") must be < html.indexOf("color")
      html.indexOf("color") must be < html.indexOf("note")
      // 選択肢も select_index の順
      html.indexOf(">label_r</option>") must be < html.indexOf(">label_b</option>")
    }

    "confirm: 仮の入力値で確認画面を出力する" in {
      val html = service.preview(request("confirm")).get.html
      html must include("<p>確認</p>")
      html must include(s"""<span id="note">${FormPreviewService.SAMPLE_TEXT}</span>""")
      // デフォルトが無い選択肢は先頭、ある場合はデフォルトのもの（複数可）
      html must include("""<span id="color">label_r</span>""")
      html must include("""<span id="hobby">label_book,label_movie</span>""")
    }

    "complete: 完了画面を出力する" in {
      val html = service.preview(request("complete")).get.html
      html must include("<p>完了</p>")
      html must include("https://example.com/done")
    }

    "不正な画面種別は None" in {
      service.preview(request("close")) mustBe None
    }
  }

  "FormPreviewRequest" must {
    "管理画面のフォームデータ（FormUpdateRequest と同じキー）を読める。不要なキーと null は無視する" in {
      val json = Json.parse(
        """{
          |  "screen": "input",
          |  "id": 1, "name": "form", "status": 1, "cancel_url": "https://example.com",
          |  "input_header": "<p>入力</p>", "confirm_header": null, "complete_text": "c", "complete_url": "https://example.com/done",
          |  "form_transfer_tasks": [{"id": 1}],
          |  "form_cols": [{
          |    "id": 1, "form_id": 1, "name": "色", "col_id": "color", "col_index": 0, "col_type": 2, "default_value": null,
          |    "validations": {"input_type": 1, "required": true},
          |    "select_list": [{"id": 1, "select_index": 0, "select_name": "赤", "select_value": "r", "is_default": true, "edit_style": "", "view_style": ""}]
          |  }]
          |}""".stripMargin)
      val req = json.as[FormPreviewRequest]
      req.confirm_header mustBe None
      req.form_cols.head.default_value mustBe None
      req.form_cols.head.select_list.head.select_value mustBe "r"
    }
  }
}
