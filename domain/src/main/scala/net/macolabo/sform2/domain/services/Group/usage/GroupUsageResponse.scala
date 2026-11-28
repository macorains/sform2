package net.macolabo.sform2.domain.services.Group.usage

import play.api.libs.json.{Format, Json}

/**
 * グループの利用状況（現在数と上限。上限 None は無制限）
 */
case class GroupUsageResponse(
  user_count: Int,
  max_users: Option[Int],
  form_count: Int,
  max_forms: Option[Int]
)

object GroupUsageResponse {
  implicit val format: Format[GroupUsageResponse] = Json.format[GroupUsageResponse]
}
