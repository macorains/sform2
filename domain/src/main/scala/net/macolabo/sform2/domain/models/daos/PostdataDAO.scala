package net.macolabo.sform2.domain.models.daos

import net.macolabo.sform2.domain.models.entity.Postdata
import scalikejdbc._

trait PostdataDAO {

  /** HashedFormIdによるpostdata一覧取得 */
  def getPostdataByFormHashedId(form_hashed_id: String, transfer_type_id: Int)(implicit session: DBSession): List[Postdata]

  /** postdata一覧取得 */
  def getPostdata(form_hashed_id: String)(implicit session: DBSession): List[Postdata]

  /**
   * 管理画面向けの送信データ一覧（新しい順）
   * d_postdata.user_group は古いデータで NULL のため、グループは d_form と結合して判定する。
   * @param userGroup ユーザーグループ
   * @param hashedFormId フォームハッシュID
   * @param limit 取得件数
   * @param offset 開始位置
   */
  def listByForm(userGroup: String, hashedFormId: String, limit: Int, offset: Int)(implicit session: DBSession): List[Postdata]

  /** listByForm と同じ条件の件数 */
  def countByForm(userGroup: String, hashedFormId: String)(implicit session: DBSession): Int

  /**
   * フォーム送信データ保存
   * @param form_id フォームハッシュID
   * @param user_group フォームのユーザーグループ
   * @param postdata Ajaxからの送信データをJSON文字列にしたもの
   * @return
   */
  def save(form_id: String, user_group: String, postdata: String)(implicit session: DBSession): Long

}
