package net.macolabo.sform2.domain.models.daos

import net.macolabo.sform2.domain.models.entity.user.User
import play.api.libs.json.JsValue
import scalikejdbc.{AutoSession, DBSession}

import java.util.UUID
import scala.concurrent.Future

/**
 * Give access to the user object.
 */
trait UserDAO {

  /**
   * Finds a user by its user ID.
   *
   * @param userID The ID of the user to find.
   * @return The found user or None if no user for the given ID could be found.
   */
  def find(userID: UUID): Future[Option[User]]
  def find(username: String): Future[Option[User]]
  def findByEmail(email: String, group: String): Future[Option[User]]

  /**
   * ユーザー検索(pac4j)
   * @param fields DBフィールド
   * @param key 検索キー
   * @param value 検索値
   * @param session DBSession
   * @return
   */
  def find(fields: String, key: String, value: String)(implicit session: DBSession): List[Map[String, Any]]

  /**
   * ユーザー作成(pac4j)
   * @param attributes 属性リスト
   * @param session DBSession
   */
  def insert(attributes: Seq[(String,AnyRef)])(implicit session: DBSession): Unit

  /**
   * ユーザー更新(pac4j)
   * @param attributes 属性リスト
   * @param session DBSession
   */
  def update(attributes: Seq[(String,AnyRef)])(implicit session: DBSession): Unit

  /**
   * Saves a user.
   *
   * @param user The user to save.
   * @return The saved user.
   */
  def save(user: User): Future[User]

  /**
   * ユーザー作成（呼び出し元のトランザクション内で実行する）
   * activated = false / deletable = true で作成する
   * @param user ユーザー
   * @param session DBSession
   */
  def create(user: User)(implicit session: DBSession): Unit

  /**
   * Delete a user.
   * @param userID The ID of the user to delete.
   */
  def delete(userID: String, group: String): Unit

  /**
   * ユーザー削除(pac4j)
   * @param userID ユーザーID
   */
  def delete(userID: String): Unit

  /**
   * メールアドレスが（グループを問わず）既に使われているか
   * ログインはメールアドレスだけでユーザーを特定するため、グループをまたいで一意である必要がある
   * @param email メールアドレス（username / email のどちらかに一致すれば使用済みとみなす）
   * @param excludeUserId 除外するユーザーID（更新時の自分自身）
   * @param session DBSession
   */
  def isEmailTaken(email: String, excludeUserId: Option[String])(implicit session: DBSession = AutoSession): Boolean

  /**
   * ユーザー更新（呼び出し側のトランザクションで行う。password が None ならパスワードは変更しない）
   */
  def updateUser(user: User)(implicit session: DBSession): Unit

  /**
   * グループの管理者（role = admin）の人数
   * @param excludeUserId 数えないユーザー（降格しようとしているユーザー）
   */
  def countAdmins(userGroup: String, excludeUserId: String)(implicit session: DBSession): Int

  def getList(userGroup: String): List[User]
  def countAdminUsers() :Int
}
