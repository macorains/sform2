package net.macolabo.sform2.domain.services.Group.list

import play.api.libs.json.{Format, Json}

case class GroupResponse(
  group_code: String,
  group_name: String,
  status: Int,
  is_system: Boolean,
  user_count: Int
)

object GroupResponse {
  implicit val format: Format[GroupResponse] = Json.format[GroupResponse]
}

case class GroupListResponse(
  groups: List[GroupResponse]
)

object GroupListResponse {
  implicit val format: Format[GroupListResponse] = Json.format[GroupListResponse]
}
