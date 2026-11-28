package net.macolabo.sform2.domain.services.Group.get

import play.api.libs.json.{Format, Json}

case class GroupGetResponse(
  group_code: String,
  group_name: String,
  status: Int,
  is_system: Boolean,
  max_users: Option[Int],
  max_forms: Option[Int]
)

object GroupGetResponse {
  implicit val format: Format[GroupGetResponse] = Json.format[GroupGetResponse]
}
