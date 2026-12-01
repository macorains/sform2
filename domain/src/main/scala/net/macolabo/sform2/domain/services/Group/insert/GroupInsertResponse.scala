package net.macolabo.sform2.domain.services.Group.insert

import play.api.libs.json.{Format, Json}

case class GroupInsertResponse(
  group_code: String
)

object GroupInsertResponse {
  implicit val format: Format[GroupInsertResponse] = Json.format[GroupInsertResponse]
}
