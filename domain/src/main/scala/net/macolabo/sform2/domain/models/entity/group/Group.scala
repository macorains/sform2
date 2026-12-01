package net.macolabo.sform2.domain.models.entity.group

import scalikejdbc._

import java.time.ZonedDateTime

/**
 * グループ（会社・団体の単位）
 * @param group_code グループコード。各テーブルの user_group と同じ値で、作成後は変更しない
 * @param group_name 表示名
 * @param status ステータス（Group.STATUS_ACTIVE / Group.STATUS_DISABLED）
 * @param is_system システム管理グループ（サービス運営者）かどうか
 * @param max_users 登録できるユーザー数の上限（None は無制限）
 * @param max_forms 作成できるフォーム数の上限（None は無制限）
 * @param created_user 作成ユーザー
 * @param modified_user 更新ユーザー
 * @param created 作成日
 * @param modified 更新日
 */
case class Group(
  group_code: String,
  group_name: String,
  status: Int,
  is_system: Boolean,
  max_users: Option[Int],
  max_forms: Option[Int],
  created_user: String,
  modified_user: String,
  created: ZonedDateTime,
  modified: ZonedDateTime
) {
  def isActive: Boolean = status == Group.STATUS_ACTIVE
}

object Group extends SQLSyntaxSupport[Group] {
  override val tableName = "m_group"

  val STATUS_DISABLED = 0
  val STATUS_ACTIVE = 1

  def apply(rs: WrappedResultSet): Group = {
    Group(
      rs.string("group_code"),
      rs.string("group_name"),
      rs.int("status"),
      rs.boolean("is_system"),
      rs.intOpt("max_users"),
      rs.intOpt("max_forms"),
      rs.string("created_user"),
      rs.string("modified_user"),
      rs.zonedDateTime("created"),
      rs.zonedDateTime("modified")
    )
  }
}
