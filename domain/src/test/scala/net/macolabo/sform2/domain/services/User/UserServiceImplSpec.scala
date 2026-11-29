package net.macolabo.sform2.domain.services.User

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.daos.UserDAO
import net.macolabo.sform2.domain.models.entity.user.User
import net.macolabo.sform2.domain.services.Group.quota.{GroupQuotaExceeded, GroupQuotaService}
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.MockitoSugar
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.PlaySpec
import scalikejdbc.DBSession

import java.time.ZonedDateTime
import java.util.UUID
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration.Duration
import scala.concurrent.{Await, Future}

class UserServiceImplSpec extends PlaySpec with MockitoSugar with Matchers {

  private val sessionInfo = SessionInfo("me", "acme", "admin")

  private def user(id: UUID, group: String) = User(
    id, "u@example.com", None, Some(group), Some("operator"), None, None, None, Some("u@example.com"), None,
    activated = true, deletable = true, ZonedDateTime.now(), ZonedDateTime.now()
  )

  private def request(userId: Option[String], email: String = "u@example.com") =
    UserSaveRequest(userId, None, None, "operator", "太郎", "山田", "山田 太郎", email, None)

  "UserService.checkSaveRequest" must {
    "accept a new user with an unused email address" in {
      val userDAO = mock[UserDAO]
      when(userDAO.isEmailTaken(eqTo("new@example.com"), eqTo(None))(any[DBSession])).thenReturn(false)
      new UserServiceImpl(userDAO, mock[GroupQuotaService]).checkSaveRequest(request(None, "new@example.com"), sessionInfo.user_group) mustBe None
    }

    "reject an email address used by a user in any group" in {
      val userDAO = mock[UserDAO]
      when(userDAO.isEmailTaken(eqTo("taken@example.com"), eqTo(None))(any[DBSession])).thenReturn(true)
      new UserServiceImpl(userDAO, mock[GroupQuotaService]).checkSaveRequest(request(None, "taken@example.com"), sessionInfo.user_group) mustBe Some("ALREADY_EXISTS")
    }

    "accept updating a user of the same group without changing the email address" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.find(eqTo(id))).thenReturn(Future.successful(Some(user(id, "ACME"))))
      when(userDAO.isEmailTaken(eqTo("u@example.com"), eqTo(Some(id.toString)))(any[DBSession])).thenReturn(false)
      new UserServiceImpl(userDAO, mock[GroupQuotaService]).checkSaveRequest(request(Some(id.toString)), sessionInfo.user_group) mustBe None
    }

    "reject updating a user of another group" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.find(eqTo(id))).thenReturn(Future.successful(Some(user(id, "other"))))
      new UserServiceImpl(userDAO, mock[GroupQuotaService]).checkSaveRequest(request(Some(id.toString)), sessionInfo.user_group) mustBe Some("NOT_FOUND")
      verify(userDAO, never).isEmailTaken(any[String], any[Option[String]])(any[DBSession])
    }

    "reject an unknown role" in {
      val userDAO = mock[UserDAO]
      new UserServiceImpl(userDAO, mock[GroupQuotaService]).checkSaveRequest(request(None).copy(role = "root"), "acme") mustBe Some("INVALID_ROLE")
      verify(userDAO, never).isEmailTaken(any[String], any[Option[String]])(any[DBSession])
    }

    "reject an unknown or malformed user id" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.find(eqTo(id))).thenReturn(Future.successful(None))
      val service = new UserServiceImpl(userDAO, mock[GroupQuotaService])
      service.checkSaveRequest(request(Some(id.toString)), sessionInfo.user_group) mustBe Some("NOT_FOUND")
      service.checkSaveRequest(request(Some("not-a-uuid")), sessionInfo.user_group) mustBe Some("NOT_FOUND")
    }
  }

  // block を実行せずに上限超過を返す / block をそのまま実行する GroupQuotaService
  private def quota(exceeded: Boolean): GroupQuotaService = new GroupQuotaService {
    private def run[T](e: GroupQuotaExceeded)(block: DBSession => T) =
      if (exceeded) Left(e) else Right(block(mock[DBSession]))
    def withinUserQuota[T](groupCode: String)(block: DBSession => T) = run(GroupQuotaExceeded.Users)(block)
    def withinFormQuota[T](groupCode: String)(block: DBSession => T) = run(GroupQuotaExceeded.Forms)(block)
    def withGroupLock[T](groupCode: String)(block: DBSession => T): T = block(mock[DBSession])
  }

  "UserService.save" must {
    "create a new user within the group's user limit" in {
      val userDAO = mock[UserDAO]
      val result = Await.result(new UserServiceImpl(userDAO, quota(exceeded = false)).save(request(None), sessionInfo.user_group, sessionInfo.user_id), Duration.Inf)
      result.map(_.user_group) mustBe Right(Some("acme"))
      verify(userDAO).create(any[User])(any[DBSession])
    }

    "not create a user when the group's user limit is reached" in {
      val userDAO = mock[UserDAO]
      val result = Await.result(new UserServiceImpl(userDAO, quota(exceeded = true)).save(request(None), sessionInfo.user_group, sessionInfo.user_id), Duration.Inf)
      result mustBe Left(GroupQuotaExceeded.Users.code)
      verify(userDAO, never).create(any[User])(any[DBSession])
    }

    "update an existing user without checking the limit" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.save(any[User])).thenAnswer((u: User) => Future.successful(u))
      val result = Await.result(new UserServiceImpl(userDAO, quota(exceeded = true)).save(request(Some(id.toString)), sessionInfo.user_group, sessionInfo.user_id), Duration.Inf)
      result.map(_.id) mustBe Right(id)
      verify(userDAO, never).create(any[User])(any[DBSession])
    }
  }

  "UserService.save by the operating user themselves" must {
    def selfRequest(id: UUID, role: String) = request(Some(id.toString)).copy(role = role)

    "not demote the last admin of the group" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.countAdmins(eqTo("acme"), eqTo(id.toString))(any[DBSession])).thenReturn(0)
      val result = Await.result(new UserServiceImpl(userDAO, quota(exceeded = false)).save(selfRequest(id, "operator"), "acme", id.toString), Duration.Inf)
      result mustBe Left("CANNOT_DEMOTE_LAST_ADMIN")
      verify(userDAO, never).updateUser(any[User])(any[DBSession])
      verify(userDAO, never).save(any[User])
    }

    "demote themselves when another admin remains" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.countAdmins(eqTo("acme"), eqTo(id.toString))(any[DBSession])).thenReturn(1)
      val result = Await.result(new UserServiceImpl(userDAO, quota(exceeded = false)).save(selfRequest(id, "operator"), "acme", id.toString), Duration.Inf)
      result.map(_.role) mustBe Right(Some("operator"))
      verify(userDAO).updateUser(any[User])(any[DBSession])
    }

    "update themselves as admin without counting admins" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.save(any[User])).thenAnswer((u: User) => Future.successful(u))
      val result = Await.result(new UserServiceImpl(userDAO, quota(exceeded = false)).save(selfRequest(id, "admin"), "acme", id.toString), Duration.Inf)
      result.isRight mustBe true
      verify(userDAO, never).countAdmins(any[String], any[String])(any[DBSession])
    }
  }

  "UserService.delete" must {
    "delete another user of the group" in {
      val userDAO = mock[UserDAO]
      new UserServiceImpl(userDAO, mock[GroupQuotaService]).delete("other-id", "acme", "me") mustBe None
      verify(userDAO).delete("other-id", "acme")
    }

    "not delete the operating user themselves" in {
      val userDAO = mock[UserDAO]
      val id = UUID.randomUUID().toString
      val service = new UserServiceImpl(userDAO, mock[GroupQuotaService])
      service.delete(id, "acme", id) mustBe Some("CANNOT_DELETE_SELF")
      service.delete(id.toUpperCase, "acme", id) mustBe Some("CANNOT_DELETE_SELF")
      verify(userDAO, never).delete(any[String], any[String])
    }
  }
}
