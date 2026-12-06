package net.macolabo.sform2.domain.services.Form.preview

import play.api.libs.json.{Json, Reads}

/**
 * フォーム画面プレビューAPI・リクエスト
 *
 * 管理画面で編集中（未保存）のフォームを受け取る。キー名は FormUpdateRequest と同じなので、
 * 管理画面はフォームのデータをそのまま送ればよい（不要なキーは無視する）。
 *
 * @param screen 画面種別（input / confirm / complete）
 * @param input_header 入力画面のヘッダ文言
 * @param confirm_header 確認画面のヘッダ文言
 * @param complete_text 完了時の文言
 * @param complete_url 完了時遷移先URL
 * @param form_cols フォーム項目
 */
case class FormPreviewRequest(
  screen: String,
  input_header: Option[String],
  confirm_header: Option[String],
  complete_text: Option[String],
  complete_url: Option[String],
  form_cols: List[FormPreviewColRequest]
)

object FormPreviewRequest {
  implicit val reads: Reads[FormPreviewRequest] = Json.reads[FormPreviewRequest]
}

/**
 * フォーム画面プレビューAPI・フォーム項目
 *
 * @param name 項目名
 * @param col_id 項目ID
 * @param col_index 順番
 * @param col_type 項目種別
 * @param default_value 初期値
 * @param select_list 選択リスト
 */
case class FormPreviewColRequest(
  name: String,
  col_id: String,
  col_index: Int,
  col_type: Int,
  default_value: Option[String],
  select_list: List[FormPreviewColSelectRequest]
)

object FormPreviewColRequest {
  implicit val reads: Reads[FormPreviewColRequest] = Json.reads[FormPreviewColRequest]
}

/**
 * フォーム画面プレビューAPI・フォーム項目・選択リスト
 *
 * @param select_index 順番
 * @param select_name 表示テキスト
 * @param select_value 値
 * @param is_default デフォルト値とするか
 */
case class FormPreviewColSelectRequest(
  select_index: Int,
  select_name: String,
  select_value: String,
  is_default: Boolean
)

object FormPreviewColSelectRequest {
  implicit val reads: Reads[FormPreviewColSelectRequest] = Json.reads[FormPreviewColSelectRequest]
}
