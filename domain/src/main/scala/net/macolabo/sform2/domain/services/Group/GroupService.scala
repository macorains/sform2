package net.macolabo.sform2.domain.services.Group

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.entity.group.Group
import net.macolabo.sform2.domain.services.Group.get.GroupGetResponse
import net.macolabo.sform2.domain.services.Group.insert.{GroupInsertRequest, GroupInsertResponse}
import net.macolabo.sform2.domain.services.Group.list.GroupListResponse
import net.macolabo.sform2.domain.services.Group.update.{GroupUpdateRequest, GroupUpdateResponse}
import net.macolabo.sform2.domain.services.Group.usage.GroupUsageResponse

/**
 * グループ管理（システム管理者向け）と、認証時のグループ判定
 */
trait GroupService {

  /** グループ一覧 */
  def getList: GroupListResponse

  /** グループ取得 */
  def get(groupCode: String): Option[GroupGetResponse]

  /** グループ作成（最初の管理者ユーザーも同じトランザクションで作成する） */
  def insert(request: GroupInsertRequest, sessionInfo: SessionInfo): Either[GroupServiceError, GroupInsertResponse]

  /** グループ更新（表示名・ステータス・上限数） */
  def update(request: GroupUpdateRequest, sessionInfo: SessionInfo): Either[GroupServiceError, GroupUpdateResponse]

  /** グループの利用状況（ユーザー数・フォーム数と上限） */
  def getUsage(groupCode: String): Option[GroupUsageResponse]

  /**
   * 有効なグループの取得（ログイン時・各リクエストの認証時に使う）
   * @return 存在して有効（status = 有効）な場合のみ Some
   */
  def getActiveGroup(groupCode: String): Option[Group]
}
