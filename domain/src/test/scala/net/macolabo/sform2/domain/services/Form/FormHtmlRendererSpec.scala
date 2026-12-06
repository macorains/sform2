package net.macolabo.sform2.domain.services.Form

import net.macolabo.sform2.domain.services.Form.render.{FormHtmlRenderer, RenderCol, RenderSelect}
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.PlaySpec

class FormHtmlRendererSpec extends PlaySpec with Matchers {

  private val combo = RenderCol("色", "color", 2, None, Seq(
    RenderSelect("赤", "r", is_default = false),
    RenderSelect("青", "b", is_default = true)
  ))
  private val checkbox = RenderCol("趣味", "hobby", 3, None, Seq(
    RenderSelect("読書", "book", is_default = false),
    RenderSelect("映画", "movie", is_default = false)
  ))
  private val cols = Seq(
    RenderCol("氏名", "name", 1, None, Nil),
    combo,
    checkbox,
    RenderCol("備考", "note", 5, None, Nil),
    RenderCol("隠し", "hid", 6, Some("hv"), Nil),
    RenderCol("説明", "disp", 7, Some("<b>説明文</b>"), Nil)
  )

  private def divBalanced(html: String) =
    "<div".r.findAllIn(html).size mustBe "</div".r.findAllIn(html).size

  "inputForm" must {
    "ヘッダ・各項目・ボタンを出力する" in {
      val html = FormHtmlRenderer.inputForm(Some("<p>入力</p>"), cols, Map.empty, Map.empty)
      html must include("<p>入力</p>")
      html must include("""<input class="sform-col-form-text" type="text" id="name" name="name" value="">""")
      html must include("""<textarea name="note" id="note"></textarea>""")
      html must include("""id="sform_button_confirm"""")
      divBalanced(html)
    }

    "hidden と表示テキストは default_value の中身を出力する（Some(...) にならない）" in {
      val html = FormHtmlRenderer.inputForm(None, cols, Map.empty, Map.empty)
      html must include("""<input type="hidden" id="hid" name="hid" value="hv">""")
      html must include("<b>説明文</b>")
      html must not include "Some("
    }

    "未入力なら is_default の選択肢を、入力済みならその値を選択する" in {
      FormHtmlRenderer.inputForm(None, Seq(combo), Map.empty, Map.empty) must include("""value="b" name="color" selected>青""")
      val posted = FormHtmlRenderer.inputForm(None, Seq(combo), Map("color" -> "r"), Map.empty)
      posted must include("""value="r" name="color" selected>赤""")
      posted must not include """value="b" name="color" selected"""
    }

    "入力値とエラーメッセージを再表示する" in {
      val html = FormHtmlRenderer.inputForm(None, cols, Map("name" -> "山田"), Map("name" -> "氏名は必須です"))
      html must include("""id="name" name="name" value="山田"""")
      html must include("氏名は必須です")
    }
  }

  "confirmForm" must {
    "入力値を表示し、選択肢は表示テキストに変換する" in {
      val values = Map("name" -> "山田", "color" -> "b", "hobby" -> "book,movie")
      val html = FormHtmlRenderer.confirmForm(Some("<p>確認</p>"), cols, Some(values), Some("cid"))
      html must include("<p>確認</p>")
      html must include("""<span id="name">山田</span>""")
      html must include("""<span id="color">青</span>""")
      html must include("""<span id="hobby">読書,映画</span>""")
      html must include("""<input type="hidden" id="sform_cache_id" value="cid">""")
      divBalanced(html)
    }

    "入力値が無い場合は項目を出力しない" in {
      val html = FormHtmlRenderer.confirmForm(Some("<p>確認</p>"), cols, None, None)
      html must not include "sform-col"
      html must include("""value=""""")
    }
  }

  "completeForm" must {
    "文言と完了後のURLを出力する" in {
      val html = FormHtmlRenderer.completeForm(Some("<p>完了</p>"), "https://example.com/done")
      html must include("<p>完了</p>")
      html must include("""<input type="hidden" id="complete_url" value="https://example.com/done">""")
      divBalanced(html)
    }
  }
}
