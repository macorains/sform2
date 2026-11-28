package net.macolabo.sform2.domain.services.User

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.daos.UserDAO
import net.macolabo.sform2.domain.models.entity.user.User
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.MockitoSugar
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.PlaySpec
import scalikejdbc.DBSession

import java.time.ZonedDateTime
import java.util.UUID
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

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
      new UserServiceImpl(userDAO).checkSaveRequest(request(None, "new@example.com"), sessionInfo) mustBe None
    }

    "reject an email address used by a user in any group" in {
      val userDAO = mock[UserDAO]
      when(userDAO.isEmailTaken(eqTo("taken@example.com"), eqTo(None))(any[DBSession])).thenReturn(true)
      new UserServiceImpl(userDAO).checkSaveRequest(request(None, "taken@example.com"), sessionInfo) mustBe Some("ALREADY_EXISTS")
    }

    "accept updating a user of the same group without changing the email address" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.find(eqTo(id))).thenReturn(Future.successful(Some(user(id, "ACME"))))
      when(userDAO.isEmailTaken(eqTo("u@example.com"), eqTo(Some(id.toString)))(any[DBSession])).thenReturn(false)
      new UserServiceImpl(userDAO).checkSaveRequest(request(Some(id.toString)), sessionInfo) mustBe None
    }

    "reject updating a user of another group" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.find(eqTo(id))).thenReturn(Future.successful(Some(user(id, "other"))))
      new UserServiceImpl(userDAO).checkSaveRequest(request(Some(id.toString)), sessionInfo) mustBe Some("NOT_FOUND")
      verify(userDAO, never).isEmailTaken(any[String], any[Option[String]])(any[DBSession])
    }

    "reject an unknown or malformed user id" in {
      val id = UUID.randomUUID()
      val userDAO = mock[UserDAO]
      when(userDAO.find(eqTo(id))).thenReturn(Future.successful(None))
      val service = new UserServiceImpl(userDAO)
      service.checkSaveRequest(request(Some(id.toString)), sessionInfo) mustBe Some("NOT_FOUND")
      service.checkSaveRequest(request(Some("not-a-uuid")), sessionInfo) mustBe Some("NOT_FOUND")
    }
  }
}
