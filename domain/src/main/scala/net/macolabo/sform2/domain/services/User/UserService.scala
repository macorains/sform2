package net.macolabo.sform2.domain.services.User

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.entity.user.User
import net.macolabo.sform2.domain.services.Group.quota.GroupQuotaExceeded

import java.util.UUID
import scala.concurrent.Future

// TODO silhouette関係ない形に直す
/**
 * Handles actions to users.
 */
trait UserService {

  /**
   * Retrieves a user that matches the specified ID.
   *
   * @param id The ID to retrieve a user.
   * @return The retrieved user or None if no user could be retrieved for the given ID.
   */
  def retrieve(id: UUID): Future[Option[User]]
  def retrieve(username: String): Future[Option[User]]
  def retrieveByEmail(email: String, sessionInfo: SessionInfo): Future[Option[User]]
  def getList(sessionInfo: SessionInfo): UserListResponse

  /**
   * Saves a user.
   *
   * @param user The user to save.
   * @return The saved user.
   */
  def save(user: User): Future[User]

  /**
   * ユーザー保存リクエストによる作成・更新（checkSaveRequest で事前チェックしてから呼ぶ）
   * @return 新規作成でグループのユーザー数上限に達している場合は Left
   */
  def save(userSaveRequest: UserSaveRequest, sessionInfo: SessionInfo): Future[Either[GroupQuotaExceeded, User]]

  /**
   * ユーザー保存リクエストの事前チェック
   * - 更新（user_id あり）の場合、対象ユーザーがログイン中のグループに属していること
   *   （他グループのユーザー ID を指定して自グループへ付け替えるのを防ぐ）
   * - メールアドレスがグループを問わず他のユーザーに使われていないこと
   *   （ログインはメールアドレスだけでユーザーを特定するため）
   * @return 問題があればエラーコード（"NOT_FOUND" / "ALREADY_EXISTS"）、なければ None
   */
  def checkSaveRequest(userSaveRequest: UserSaveRequest, sessionInfo: SessionInfo): Option[String]
  /**
   * Saves the social profile for a user.
   *
   * If a user exists for this profile then update the user, otherwise create a new user with the given profile.
   *
   * @param profile The social profile to save.
   * @return The user for whom the profile was saved.
   */
  //def save(profile: CommonSocialProfile): Future[User]

  def delete(userId: String, sessionInfo: SessionInfo): Unit

  /**
   * Adminグループのユーザー存在チェック
   * @return Adminグループのユーザー数が0の場合はfalse、1以上でtrue
   */
  def checkAdminExists: Boolean

}
