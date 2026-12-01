package net.macolabo.sform2.domain.services.Group.quota

/**
 * グループの上限数を超える作成。code は API のレスポンス（{"message": code}）としてそのまま返す
 */
sealed abstract class GroupQuotaExceeded(val code: String)

object GroupQuotaExceeded {
  case object Users extends GroupQuotaExceeded("USER_LIMIT_EXCEEDED")
  case object Forms extends GroupQuotaExceeded("FORM_LIMIT_EXCEEDED")
}
