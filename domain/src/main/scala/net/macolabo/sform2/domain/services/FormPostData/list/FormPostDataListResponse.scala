package net.macolabo.sform2.domain.services.FormPostData.list

import play.api.libs.json.{Format, Json}

/**
 * 送信データ一覧の列
 * @param col_id 項目ID（送信データのキー）
 * @param name 表示名。削除済みの項目は名前が残っていないので col_id
 * @param deleted 現在のフォームに無い（削除済みの）項目か
 */
case class FormPostDataCol(col_id: String, name: String, deleted: Boolean)

object FormPostDataCol {
  implicit val format: Format[FormPostDataCol] = Json.format[FormPostDataCol]
}

/**
 * 送信データ一覧の行
 * @param postdata_id 送信データID
 * @param created 送信日時（yyyy-MM-dd HH:mm:ss）
 * @param values 列（col_id）ごとの値。値の無い列はキーごと含まない
 */
case class FormPostDataRow(postdata_id: Int, created: Option[String], values: Map[String, String])

object FormPostDataRow {
  implicit val format: Format[FormPostDataRow] = Json.format[FormPostDataRow]
}

case class FormPostDataListResponse(
  form_name: String,
  cols: List[FormPostDataCol],
  rows: List[FormPostDataRow],
  total: Int,
  page: Int,
  per_page: Int
)

object FormPostDataListResponse {
  implicit val format: Format[FormPostDataListResponse] = Json.format[FormPostDataListResponse]
}
