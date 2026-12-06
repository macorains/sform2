package net.macolabo.sform2.domain.services.Form.preview

import play.api.libs.json.{Format, Json}

/**
 * フォーム画面プレビューAPI・レスポンス
 *
 * @param html レシーバに返すものと同じ画面の HTML
 */
case class FormPreviewResponse(html: String)

object FormPreviewResponse {
  implicit val format: Format[FormPreviewResponse] = Json.format[FormPreviewResponse]
}
