package net.macolabo.sform2.domain.services.Group.update

import play.api.libs.json.{Format, Json}

/**
 * グループ更新。group_code は識別子として使うだけで変更はできない
 */
case class GroupUpdateRequest(
  group_code: String,
  group_name: String,
  status: Int,
  max_users: Option[Int],
  max_forms: Option[Int]
)

object GroupUpdateRequest {
  implicit val format: Format[GroupUpdateRequest] = Json.format[GroupUpdateRequest]
}
