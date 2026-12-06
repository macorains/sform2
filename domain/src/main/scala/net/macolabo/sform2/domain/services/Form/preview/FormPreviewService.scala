package net.macolabo.sform2.domain.services.Form.preview

import net.macolabo.sform2.domain.services.Form.render.{FormHtmlRenderer, RenderCol, RenderSelect}
import net.macolabo.sform2.domain.utils.forms.{FormColType_Checkbox, FormColType_Combo, FormColType_Radio, FormColType_Text, FormColType_TextArea}

/**
 * 管理画面で編集中のフォームから、入力・確認・完了画面のプレビュー HTML を生成する。
 * formApi と同じ FormHtmlRenderer を使うので、出力される HTML は実際の画面と同じ。
 * DB にはアクセスしない（未保存の内容をそのまま描画する）。
 */
class FormPreviewService {

  /**
   * @return 画面種別が不正な場合は None
   */
  def preview(request: FormPreviewRequest): Option[FormPreviewResponse] = {
    val cols = request.form_cols.sortBy(_.col_index).map(toRenderCol)
    val html = request.screen match {
      case FormPreviewService.SCREEN_INPUT =>
        Some(FormHtmlRenderer.inputForm(request.input_header, cols, Map.empty, Map.empty))
      case FormPreviewService.SCREEN_CONFIRM =>
        Some(FormHtmlRenderer.confirmForm(request.confirm_header, cols, Some(sampleValues(cols)), None))
      case FormPreviewService.SCREEN_COMPLETE =>
        Some(FormHtmlRenderer.completeForm(request.complete_text, request.complete_url.getOrElse("")))
      case _ => None
    }
    html.map(FormPreviewResponse(_))
  }

  private def toRenderCol(col: FormPreviewColRequest): RenderCol = RenderCol(
    col.name,
    col.col_id,
    col.col_type,
    col.default_value,
    col.select_list.sortBy(_.select_index).map(s => RenderSelect(s.select_name, s.select_value, s.is_default))
  )

  /**
   * 確認画面用の仮の入力値。選択肢はデフォルトのもの（無ければ先頭）を選んだことにする。
   */
  private def sampleValues(cols: Seq[RenderCol]): Map[String, String] = {
    def defaultsOrFirst(col: RenderCol): Seq[RenderSelect] = {
      val defaults = col.selects.filter(_.is_default)
      if (defaults.nonEmpty) defaults else col.selects.take(1)
    }
    cols.flatMap(col => col.col_type match {
      case t if t == FormColType_Text.col_type || t == FormColType_TextArea.col_type =>
        Some(col.col_id -> FormPreviewService.SAMPLE_TEXT)
      case t if t == FormColType_Combo.col_type || t == FormColType_Radio.col_type =>
        defaultsOrFirst(col).headOption.map(s => col.col_id -> s.select_value)
      case t if t == FormColType_Checkbox.col_type =>
        Some(col.col_id -> defaultsOrFirst(col).map(_.select_value).mkString(","))
      case _ => None
    }).toMap
  }
}

object FormPreviewService {
  val SCREEN_INPUT = "input"
  val SCREEN_CONFIRM = "confirm"
  val SCREEN_COMPLETE = "complete"
  val SAMPLE_TEXT = "（入力例）"
}
