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
      html must include("<textarea class=\"sform-col-form-text\" name=\"note\" id=\"note\">\n</textarea>")
      html must include("""id="sform_button_confirm"""")
      divBalanced(html)
    }

    "値を入力する要素（テキスト・セレクト・テキストエリア）にはレシーバが値を集める sform-col-form-text クラスが付く" in {
      val html = FormHtmlRenderer.inputForm(None, cols, Map.empty, Map.empty)
      // チェックボックス・ラジオは別の方法で集め、hidden はレシーバから送らない
      val fields = "<(input|select|textarea)\\b[^>]*>".r.findAllIn(html).toList
        .filterNot(_.matches(""".*type="(hidden|checkbox|radio)".*"""))
      fields.size mustBe 3
      all(fields) must include("class=\"sform-col-form-text\"")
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

    "テキストエリアは開始タグ直後に改行を入れ、先頭の改行や行頭の | を含む値もそのまま再表示する" in {
      val html = FormHtmlRenderer.inputForm(None, cols, Map("note" -> "\n本文\n  |行頭の記号"), Map.empty)
      html must include("<textarea class=\"sform-col-form-text\" name=\"note\" id=\"note\">\n\n本文\n  |行頭の記号</textarea>")
    }

    "入力値とエラーメッセージを再表示する" in {
      val html = FormHtmlRenderer.inputForm(None, cols, Map("name" -> "山田"), Map("name" -> "氏名は必須です"))
      html must include("""id="name" name="name" value="山田"""")
      html must include("氏名は必須です")
    }

    "入力項目ごとに、レシーバの JS が探す id（sform-col-error-<項目ID>）のエラー表示欄を出力する" in {
      val html = FormHtmlRenderer.inputForm(None, cols, Map.empty, Map("name" -> "氏名は必須です"))
      html must include("""<div class="sform-col-input-error" id="sform-col-error-name">氏名は必須です</div>""")
      Seq("color", "hobby", "note").foreach { id =>
        html must include(s"""<div class="sform-col-input-error" id="sform-col-error-$id"></div>""")
      }
      html must not include "sform-col-error-hid"
      html must not include "sform-col-error-disp"
      divBalanced(html)
    }

    "エラー表示欄の id は項目IDをエスケープする" in {
      val html = FormHtmlRenderer.inputForm(None, Seq(RenderCol("名", "a\"b", 1, None, Nil)), Map.empty, Map.empty)
      html must include("""id="sform-col-error-a&quot;b"""")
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

    "テキストエリアの改行は <br> にして表示する（改行以外はエスケープする）" in {
      val html = FormHtmlRenderer.confirmForm(None, cols, Some(Map("note" -> "1行目\r\n<b>2行目</b>\n\n4行目")), None)
      html must include("""<span id="note">1行目<br>&lt;b&gt;2行目&lt;/b&gt;<br><br>4行目</span>""")
    }

    "入力値が無い場合は項目を出力しない" in {
      val html = FormHtmlRenderer.confirmForm(Some("<p>確認</p>"), cols, None, None)
      html must not include "sform-col"
      html must include("""value=""""")
    }
  }

  "利用者の入力値のエスケープ" must {
    val attack = "\"><img src=x onerror=alert(1)>"
    val textareaAttack = "</textarea><script>alert(1)</script>"

    "確認画面のテキスト・テキストエリアの値をエスケープする" in {
      val html = FormHtmlRenderer.confirmForm(None, cols, Some(Map("name" -> attack, "note" -> textareaAttack)), None)
      html must not include "<img"
      html must not include "<script"
      html must include("""<span id="name">&quot;&gt;&lt;img src=x onerror=alert(1)&gt;</span>""")
      html must include("""<span id="note">&lt;/textarea&gt;&lt;script&gt;alert(1)&lt;/script&gt;</span>""")
    }

    "確認画面のキャッシュIDをエスケープする" in {
      val html = FormHtmlRenderer.confirmForm(None, cols, None, Some(attack))
      html must not include "<img"
      html must include("""id="sform_cache_id" value="&quot;&gt;&lt;img src=x onerror=alert(1)&gt;">""")
    }

    "入力画面で再表示する値をエスケープする" in {
      val html = FormHtmlRenderer.inputForm(None, cols, Map("name" -> attack, "note" -> textareaAttack), Map.empty)
      html must not include "<img"
      html must not include "<script"
      html must include("""id="name" name="name" value="&quot;&gt;&lt;img src=x onerror=alert(1)&gt;">""")
      html must include("<textarea class=\"sform-col-form-text\" name=\"note\" id=\"note\">\n" + """&lt;/textarea&gt;&lt;script&gt;alert(1)&lt;/script&gt;</textarea>""")
    }

    "& と ' もエスケープし、通常の文字はそのまま出力する" in {
      FormHtmlRenderer.esc("a&b'c 山田") mustBe "a&amp;b&#39;c 山田"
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
