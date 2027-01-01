package net.macolabo.sform2.domain.services.FormPostData.list

/**
 * 送信データ一覧取得リクエスト
 * @param hashed_form_id フォームハッシュID
 * @param page ページ番号（1始まり）
 * @param per_page 1ページの件数
 * @param include_deleted 削除済みの項目も列にするか
 */
case class FormPostDataListRequest(
  hashed_form_id: String,
  page: Int,
  per_page: Int,
  include_deleted: Boolean
)
