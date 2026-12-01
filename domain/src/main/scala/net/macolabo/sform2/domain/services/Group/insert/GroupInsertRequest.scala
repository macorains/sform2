package net.macolabo.sform2.domain.services.Group.insert

import play.api.libs.json.{Format, Json}

/**
 * グループ作成時に同時に登録する、そのグループの最初の管理者ユーザー
 * （グループ内のユーザー追加はグループ管理者が行うため、作成時に1人は必要）
 */
case class GroupInsertAdminUserRequest(
  email: String,
  last_name: String,
  first_name: String
)

object GroupInsertAdminUserRequest {
  implicit val format: Format[GroupInsertAdminUserRequest] = Json.format[GroupInsertAdminUserRequest]
}

case class GroupInsertRequest(
  group_code: String,
  group_name: String,
  status: Int,
  max_users: Option[Int],
  max_forms: Option[Int],
  admin_user: GroupInsertAdminUserRequest
)

object GroupInsertRequest {
  implicit val format: Format[GroupInsertRequest] = Json.format[GroupInsertRequest]
}
