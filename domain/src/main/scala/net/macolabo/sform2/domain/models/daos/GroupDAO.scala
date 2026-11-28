package net.macolabo.sform2.domain.models.daos

import net.macolabo.sform2.domain.models.entity.group.Group
import scalikejdbc.{AutoSession, DBSession}

trait GroupDAO {

  /**
   * グループ取得
   * group_code は大文字小文字を区別せずに一致する（m_group.group_code の照合順序による）
   * @param groupCode グループコード
   * @param session DB Session
   * @return グループ
   */
  def get(groupCode: String)(implicit session: DBSession = AutoSession): Option[Group]

  /**
   * グループ取得（行ロック付き: SELECT ... FOR UPDATE）
   * 上限数のチェックと登録を同じトランザクションで行い、同時リクエストで上限を超えないようにするために使う
   * @param groupCode グループコード
   * @param session トランザクション内の DB Session
   * @return グループ
   */
  def getForUpdate(groupCode: String)(implicit session: DBSession): Option[Group]

  /**
   * グループ一覧取得
   * @param session DB Session
   * @return グループのリスト（group_code 順）
   */
  def getList()(implicit session: DBSession = AutoSession): List[Group]

  /**
   * グループ作成
   * @param group グループ
   * @param session DB Session
   * @return 作成件数
   */
  def create(group: Group)(implicit session: DBSession = AutoSession): Int

  /**
   * グループ更新（group_name / status / max_users / max_forms / modified_user / modified のみ。
   * group_code と is_system は更新しない）
   * @param group グループ
   * @param session DB Session
   * @return 更新件数
   */
  def update(group: Group)(implicit session: DBSession = AutoSession): Int

  /**
   * グループごとのユーザー数
   * @param session DB Session
   * @return group_code(小文字) -> ユーザー数
   */
  def countUsersByGroup()(implicit session: DBSession = AutoSession): Map[String, Int]

  /**
   * グループのユーザー数
   * @param groupCode グループコード（大文字小文字を区別しない）
   */
  def countUsers(groupCode: String)(implicit session: DBSession = AutoSession): Int

  /**
   * グループのフォーム数
   * @param groupCode グループコード（大文字小文字を区別しない）
   */
  def countForms(groupCode: String)(implicit session: DBSession = AutoSession): Int

  /**
   * グループごとのフォーム数
   * @return group_code(小文字) -> フォーム数
   */
  def countFormsByGroup()(implicit session: DBSession = AutoSession): Map[String, Int]
}
