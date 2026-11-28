package net.macolabo.sform2.domain.services.Group

/**
 * グループ操作のエラー。code は API のレスポンス（{"message": code}）としてそのまま返す
 */
sealed abstract class GroupServiceError(val code: String)

object GroupServiceError {
  case object NotFound extends GroupServiceError("NOT_FOUND")
  case object AlreadyExists extends GroupServiceError("ALREADY_EXISTS")
  case object EmailAlreadyExists extends GroupServiceError("EMAIL_ALREADY_EXISTS")
  case object InvalidGroupCode extends GroupServiceError("INVALID_GROUP_CODE")
  case object InvalidGroupName extends GroupServiceError("INVALID_GROUP_NAME")
  case object InvalidStatus extends GroupServiceError("INVALID_STATUS")
  case object InvalidAdminUser extends GroupServiceError("INVALID_ADMIN_USER")
  case object InvalidLimit extends GroupServiceError("INVALID_LIMIT")
  /** ルーティング（/system/group/list）と衝突するなど、グループコードとして使えない値 */
  case object ReservedGroupCode extends GroupServiceError("RESERVED_GROUP_CODE")
  /** システム管理グループを停止すると誰もグループ管理できなくなるため禁止 */
  case object CannotDisableSystemGroup extends GroupServiceError("CANNOT_DISABLE_SYSTEM_GROUP")
}
