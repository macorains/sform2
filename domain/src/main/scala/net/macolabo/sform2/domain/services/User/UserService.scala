package net.macolabo.sform2.domain.services.User

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.entity.user.User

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
  /** グループのユーザー一覧 */
  def getList(userGroup: String): UserListResponse

  /**
   * Saves a user.
   *
   * @param user The user to save.
   * @return The saved user.
   */
  def save(user: User): Future[User]

  /**
   * ユーザー保存リクエストによる、userGroup のユーザーとしての作成・更新（checkSaveRequest で事前チェックしてから呼ぶ）
   * @param operatorUserId 操作しているユーザーの ID
   * @return 保存できない場合はエラーコードの Left
   *         - "USER_LIMIT_EXCEEDED": 新規作成でグループのユーザー数上限に達している
   *         - "CANNOT_DEMOTE_LAST_ADMIN": グループ最後の管理者が自分自身を管理者以外に変更しようとした
   */
  def save(userSaveRequest: UserSaveRequest, userGroup: String, operatorUserId: String): Future[Either[String, User]]

  /**
   * ユーザー保存リクエストの事前チェック
   * - 更新（user_id あり）の場合、対象ユーザーが userGroup に属していること
   *   （他グループのユーザー ID を指定して自グループへ付け替えるのを防ぐ）
   * - メールアドレスがグループを問わず他のユーザーに使われていないこと
   *   （ログインはメールアドレスだけでユーザーを特定するため）
   * - ロールが admin / operator のいずれかであること
   * @return 問題があればエラーコード（"NOT_FOUND" / "INVALID_ROLE" / "ALREADY_EXISTS"）、なければ None
   */
  def checkSaveRequest(userSaveRequest: UserSaveRequest, userGroup: String): Option[String]
  /**
   * Saves the social profile for a user.
   *
   * If a user exists for this profile then update the user, otherwise create a new user with the given profile.
   *
   * @param profile The social profile to save.
   * @return The user for whom the profile was saved.
   */
  //def save(profile: CommonSocialProfile): Future[User]

  /**
   * userGroup に属するユーザーの削除（他グループのユーザーは削除しない）
   * @param operatorUserId 操作しているユーザーの ID（自分自身は削除できない）
   * @return 削除できない場合はエラーコード（"CANNOT_DELETE_SELF"）、それ以外は None
   */
  def delete(userId: String, userGroup: String, operatorUserId: String): Option[String]

  /**
   * Adminグループのユーザー存在チェック
   * @return Adminグループのユーザー数が0の場合はfalse、1以上でtrue
   */
  def checkAdminExists: Boolean

}
