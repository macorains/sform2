package net.macolabo.sform2.domain.services.Group

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.daos.{GroupDAO, UserDAO}
import net.macolabo.sform2.domain.models.entity.group.Group
import net.macolabo.sform2.domain.models.entity.user.User
import net.macolabo.sform2.domain.models.helper.SformTestHelper
import net.macolabo.sform2.domain.services.Group.insert.{GroupInsertAdminUserRequest, GroupInsertRequest, GroupInsertResponse}
import net.macolabo.sform2.domain.services.Group.update.{GroupUpdateRequest, GroupUpdateResponse}
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.{ArgumentCaptor, MockitoSugar}
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.PlaySpec
import scalikejdbc.DBSession

import java.time.ZonedDateTime

class GroupServiceImplSpec extends PlaySpec
  with SformTestHelper
  with MockitoSugar
  with Matchers
{
  private val sessionInfo = SessionInfo("sysadmin-user", "Admin", "admin")
  private val now = ZonedDateTime.now()

  private def group(code: String, status: Int = Group.STATUS_ACTIVE, isSystem: Boolean = false) =
    Group(code, s"$code name", status, isSystem, None, None, "u", "u", now, now)

  private val adminUser = GroupInsertAdminUserRequest("taro@example.com", "山田", "太郎")
  private def insertRequest(code: String = "acme", user: GroupInsertAdminUserRequest = adminUser) =
    GroupInsertRequest(code, "Acme 株式会社", Group.STATUS_ACTIVE, Some(10), None, user)

  private def newService(groupDAO: GroupDAO, userDAO: UserDAO) = new GroupServiceImpl(groupDAO, userDAO)

  "GroupService.insert" must {
    "create the group and its first admin user" in {
      val groupDAO = mock[GroupDAO]
      val userDAO = mock[UserDAO]
      when(groupDAO.get(any[String])(any[DBSession])).thenReturn(None)
      when(userDAO.isEmailTaken(any[String], any[Option[String]])(any[DBSession])).thenReturn(false)
      when(groupDAO.create(any[Group])(any[DBSession])).thenReturn(1)

      newService(groupDAO, userDAO).insert(insertRequest(), sessionInfo) mustBe Right(GroupInsertResponse("acme"))

      val groupCaptor = ArgumentCaptor.forClass(classOf[Group])
      verify(groupDAO).create(groupCaptor.capture())(any[DBSession])
      groupCaptor.getValue.group_code mustBe "acme"
      groupCaptor.getValue.group_name mustBe "Acme 株式会社"
      groupCaptor.getValue.is_system mustBe false
      groupCaptor.getValue.created_user mustBe "sysadmin-user"
      groupCaptor.getValue.max_users mustBe Some(10)
      groupCaptor.getValue.max_forms mustBe None

      val userCaptor = ArgumentCaptor.forClass(classOf[User])
      verify(userDAO).create(userCaptor.capture())(any[DBSession])
      userCaptor.getValue.user_group mustBe Some("acme")
      userCaptor.getValue.role mustBe Some("admin")
      userCaptor.getValue.username mustBe "taro@example.com"
      userCaptor.getValue.email mustBe Some("taro@example.com")
      userCaptor.getValue.last_name mustBe Some("山田")
      userCaptor.getValue.password.exists(_.nonEmpty) mustBe true
    }

    "reject an invalid group code" in {
      val groupDAO = mock[GroupDAO]
      val userDAO = mock[UserDAO]
      val service = newService(groupDAO, userDAO)
      Seq("", "has space", "日本語", "a/b", "x" * 31).foreach { code =>
        service.insert(insertRequest(code), sessionInfo) mustBe Left(GroupServiceError.InvalidGroupCode)
      }
      verify(groupDAO, never).create(any[Group])(any[DBSession])
    }

    "reject group codes reserved by the routes" in {
      val groupDAO = mock[GroupDAO]
      val service = newService(groupDAO, mock[UserDAO])
      Seq("list", "LIST", "new").foreach { code =>
        service.insert(insertRequest(code), sessionInfo) mustBe Left(GroupServiceError.ReservedGroupCode)
      }
      verify(groupDAO, never).create(any[Group])(any[DBSession])
    }

    "reject negative or too large limits" in {
      val groupDAO = mock[GroupDAO]
      val service = newService(groupDAO, mock[UserDAO])
      Seq((Some(-1), None), (None, Some(GroupServiceImpl.MaxLimit + 1))).foreach { case (maxUsers, maxForms) =>
        service.insert(insertRequest().copy(max_users = maxUsers, max_forms = maxForms), sessionInfo) mustBe
          Left(GroupServiceError.InvalidLimit)
      }
      verify(groupDAO, never).create(any[Group])(any[DBSession])
    }

    "reject an invalid admin user" in {
      val groupDAO = mock[GroupDAO]
      val userDAO = mock[UserDAO]
      val service = newService(groupDAO, userDAO)
      Seq(
        adminUser.copy(email = "not-an-email"),
        adminUser.copy(last_name = " "),
        adminUser.copy(first_name = "x" * 31)
      ).foreach { user =>
        service.insert(insertRequest(user = user), sessionInfo) mustBe Left(GroupServiceError.InvalidAdminUser)
      }
      verify(groupDAO, never).create(any[Group])(any[DBSession])
    }

    "reject an existing group code" in {
      val groupDAO = mock[GroupDAO]
      val userDAO = mock[UserDAO]
      when(groupDAO.get(eqTo("acme"))(any[DBSession])).thenReturn(Some(group("Acme")))

      newService(groupDAO, userDAO).insert(insertRequest(), sessionInfo) mustBe Left(GroupServiceError.AlreadyExists)
      verify(groupDAO, never).create(any[Group])(any[DBSession])
      verify(userDAO, never).create(any[User])(any[DBSession])
    }

    "reject an email address already used in any group" in {
      val groupDAO = mock[GroupDAO]
      val userDAO = mock[UserDAO]
      when(groupDAO.get(any[String])(any[DBSession])).thenReturn(None)
      when(userDAO.isEmailTaken(eqTo("taro@example.com"), eqTo(None))(any[DBSession])).thenReturn(true)

      newService(groupDAO, userDAO).insert(insertRequest(), sessionInfo) mustBe Left(GroupServiceError.EmailAlreadyExists)
      verify(groupDAO, never).create(any[Group])(any[DBSession])
    }
  }

  "GroupService.update" must {
    "update name and status, keeping the stored group code" in {
      val groupDAO = mock[GroupDAO]
      val userDAO = mock[UserDAO]
      when(groupDAO.get(eqTo("acme"))(any[DBSession])).thenReturn(Some(group("Acme")))
      when(groupDAO.update(any[Group])(any[DBSession])).thenReturn(1)

      newService(groupDAO, userDAO).update(GroupUpdateRequest("acme", "新しい名前", Group.STATUS_DISABLED, Some(5), Some(0)), sessionInfo) mustBe
        Right(GroupUpdateResponse("Acme"))

      val captor = ArgumentCaptor.forClass(classOf[Group])
      verify(groupDAO).update(captor.capture())(any[DBSession])
      captor.getValue.group_code mustBe "Acme"
      captor.getValue.group_name mustBe "新しい名前"
      captor.getValue.status mustBe Group.STATUS_DISABLED
      captor.getValue.modified_user mustBe "sysadmin-user"
      captor.getValue.max_users mustBe Some(5)
      captor.getValue.max_forms mustBe Some(0)
    }

    "not disable the system group" in {
      val groupDAO = mock[GroupDAO]
      val userDAO = mock[UserDAO]
      when(groupDAO.get(eqTo("Admin"))(any[DBSession])).thenReturn(Some(group("Admin", isSystem = true)))

      newService(groupDAO, userDAO).update(GroupUpdateRequest("Admin", "Admin", Group.STATUS_DISABLED, None, None), sessionInfo) mustBe
        Left(GroupServiceError.CannotDisableSystemGroup)
      verify(groupDAO, never).update(any[Group])(any[DBSession])
    }

    "return NotFound for an unknown group" in {
      val groupDAO = mock[GroupDAO]
      val userDAO = mock[UserDAO]
      when(groupDAO.get(any[String])(any[DBSession])).thenReturn(None)

      newService(groupDAO, userDAO).update(GroupUpdateRequest("nope", "x", Group.STATUS_ACTIVE, None, None), sessionInfo) mustBe
        Left(GroupServiceError.NotFound)
    }

    "reject an invalid status" in {
      val service = newService(mock[GroupDAO], mock[UserDAO])
      service.update(GroupUpdateRequest("acme", "x", 9, None, None), sessionInfo) mustBe Left(GroupServiceError.InvalidStatus)
    }
  }

  "GroupService.update with limits" must {
    "reject an invalid limit" in {
      val groupDAO = mock[GroupDAO]
      newService(groupDAO, mock[UserDAO]).update(GroupUpdateRequest("acme", "x", Group.STATUS_ACTIVE, Some(-5), None), sessionInfo) mustBe
        Left(GroupServiceError.InvalidLimit)
      verify(groupDAO, never).update(any[Group])(any[DBSession])
    }
  }

  "GroupService.getActiveGroup" must {
    "return only active groups" in {
      val groupDAO = mock[GroupDAO]
      when(groupDAO.get(eqTo("active"))(any[DBSession])).thenReturn(Some(group("active")))
      when(groupDAO.get(eqTo("disabled"))(any[DBSession])).thenReturn(Some(group("disabled", status = Group.STATUS_DISABLED)))
      when(groupDAO.get(eqTo("missing"))(any[DBSession])).thenReturn(None)
      val service = newService(groupDAO, mock[UserDAO])

      service.getActiveGroup("active").map(_.group_code) mustBe Some("active")
      service.getActiveGroup("disabled") mustBe None
      service.getActiveGroup("missing") mustBe None
    }
  }
}
