package net.macolabo.sform2.domain.services.Group.update

import play.api.libs.json.{Format, Json}

case class GroupUpdateResponse(
  group_code: String
)

object GroupUpdateResponse {
  implicit val format: Format[GroupUpdateResponse] = Json.format[GroupUpdateResponse]
}
