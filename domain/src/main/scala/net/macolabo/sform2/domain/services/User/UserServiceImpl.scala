package net.macolabo.sform2.domain.services.User

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.daos.UserDAO
import net.macolabo.sform2.domain.models.entity.user.User
import net.macolabo.sform2.domain.services.Group.quota.{GroupQuotaExceeded, GroupQuotaService}
import org.apache.shiro.authc.credential.DefaultPasswordService
import org.pac4j.core.credentials.password.ShiroPasswordEncoder

import java.time.ZonedDateTime
import java.util.UUID
import javax.inject.Inject
import scala.concurrent.duration.Duration
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.util.Try

/**
 * Handles actions to users.
 *
 * @param userDAO The user DAO implementation.
 * @param ex      The execution context.
 */
class UserServiceImpl @Inject() (
  userDAO: UserDAO,
  groupQuotaService: GroupQuotaService
)(implicit ex: ExecutionContext) extends UserService {

  /**
   * Retrieves a user that matches the specified ID.
   *
   * @param id The ID to retrieve a user.
   * @return The retrieved user or None if no user could be retrieved for the given ID.
   */
  def retrieve(id: UUID): Future[Option[User]] = userDAO.find(id)

  def retrieve(username: String): Future[Option[User]] = {
    userDAO.find(username)
  }

  def retrieveByEmail(email: String, sessionInfo: SessionInfo): Future[Option[User]] = {
    userDAO.findByEmail(email, sessionInfo.user_group)
  }

  def getList(sessionInfo: SessionInfo): UserListResponse = {
    UserListResponse(userDAO.getList(sessionInfo.user_group).map(user => {
      UserResponse(
        user.id.toString,
        user.username,
        user.user_group,
        user.role,
        user.first_name,
        user.last_name,
        user.email,
        user.avatar_url,
        user.activated,
        user.deletable
      )
    }))
  }

  /**
   * Saves a user.
   *
   * @param user The user to save.
   * @return The saved user.
   */
  def save(user: User): Future[User] = userDAO.save(user)

  def save(userSaveRequest: UserSaveRequest, sessionInfo: SessionInfo): Future[Either[GroupQuotaExceeded, User]] = {
    val userId = userSaveRequest.userId.map(UUID.fromString).getOrElse(UUID.randomUUID())
    val encoder = new ShiroPasswordEncoder(new DefaultPasswordService)
    val password = userSaveRequest.userId
      .flatMap(_ => userSaveRequest.password)
      .orElse(Some(encoder.encode(UUID.randomUUID().toString)))

    val user = User(
      id = userId,
      username = userSaveRequest.email,
      password = password,
      user_group = Option(sessionInfo.user_group),
      role = Option(userSaveRequest.role),
      first_name = Option(userSaveRequest.firstName),
      last_name = Option(userSaveRequest.lastName),
      full_name = Option(userSaveRequest.fullName),
      email = Option(userSaveRequest.email),
      avatar_url = userSaveRequest.avatarUrl,
      activated = userSaveRequest.userId.isDefined,
      deletable = true,
      created = ZonedDateTime.now(),
      modified = ZonedDateTime.now()
    )

    if (userSaveRequest.userId.isDefined) {
      save(user).map(Right(_))
    } else {
      // 新規作成はグループのユーザー数上限を確認し、同じトランザクションで登録する
      Future.successful(groupQuotaService.withinUserQuota(sessionInfo.user_group) { implicit session =>
        userDAO.create(user)
        user
      })
    }
  }

  def checkSaveRequest(userSaveRequest: UserSaveRequest, sessionInfo: SessionInfo): Option[String] = {
    val targetInGroup = userSaveRequest.userId.forall(id =>
      Try(UUID.fromString(id)).toOption
        .flatMap(uuid => Await.result(userDAO.find(uuid), Duration.Inf))
        .exists(_.user_group.exists(_.equalsIgnoreCase(sessionInfo.user_group)))
    )
    if (!targetInGroup) Some("NOT_FOUND")
    else if (userDAO.isEmailTaken(userSaveRequest.email, userSaveRequest.userId)) Some("ALREADY_EXISTS")
    else None
  }

  def delete(userId: String, sessionInfo: SessionInfo): Unit = {
    userDAO.delete(userId, sessionInfo.user_group)
  }

  /**
   * Adminグループのユーザー存在チェック
   * @return Adminグループのユーザー数が0の場合はfalse、1以上でtrue
   */
  def checkAdminExists: Boolean = {
    !userDAO.countAdminUsers().equals(0)
  }
}
