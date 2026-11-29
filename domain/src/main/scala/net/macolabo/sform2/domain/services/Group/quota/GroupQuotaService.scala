package net.macolabo.sform2.domain.services.Group.quota

import scalikejdbc.DBSession

/**
 * グループの上限数（ユーザー数・フォーム数）の確認
 *
 * 作成処理は withinUserQuota / withinFormQuota の block の中で、渡された DBSession を使って行うこと。
 * グループの行をロックしてから件数を数えるので、同時に作成されても上限を超えない。
 * 上限を下げても既存のデータは削除しない（新規作成だけを拒否する）。
 */
trait GroupQuotaService {

  /** ユーザー数が上限未満なら、同じトランザクションで block を実行する */
  def withinUserQuota[T](groupCode: String)(block: DBSession => T): Either[GroupQuotaExceeded, T]

  /** フォーム数が上限未満なら、同じトランザクションで block を実行する */
  def withinFormQuota[T](groupCode: String)(block: DBSession => T): Either[GroupQuotaExceeded, T]

  /**
   * グループの行をロックしたトランザクションで block を実行する
   * （グループ内の件数を確認してから更新する処理を、同時リクエストに対して直列化するため）
   */
  def withGroupLock[T](groupCode: String)(block: DBSession => T): T
}
