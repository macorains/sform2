package net.macolabo.sform2.domain.services.Group

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.daos.{GroupDAO, UserDAO}
import net.macolabo.sform2.domain.models.entity.group.Group
import net.macolabo.sform2.domain.models.entity.user.User
import net.macolabo.sform2.domain.services.Group.get.GroupGetResponse
import net.macolabo.sform2.domain.services.Group.insert.{GroupInsertAdminUserRequest, GroupInsertRequest, GroupInsertResponse}
import net.macolabo.sform2.domain.services.Group.list.{GroupListResponse, GroupResponse}
import net.macolabo.sform2.domain.services.Group.update.{GroupUpdateRequest, GroupUpdateResponse}
import org.apache.shiro.authc.credential.DefaultPasswordService
import org.pac4j.core.credentials.password.ShiroPasswordEncoder
import scalikejdbc._

import java.sql.SQLIntegrityConstraintViolationException
import java.time.ZonedDateTime
import java.util.UUID
import javax.inject.Inject

class GroupServiceImpl @Inject()(
  groupDAO: GroupDAO,
  userDAO: UserDAO
) extends GroupService {
  import GroupServiceImpl._

  def getList: GroupListResponse = {
    DB.readOnly(implicit session => {
      val userCounts = groupDAO.countUsersByGroup()
      GroupListResponse(groupDAO.getList().map(g => GroupResponse(
        g.group_code,
        g.group_name,
        g.status,
        g.is_system,
        userCounts.getOrElse(g.group_code.toLowerCase, 0)
      )))
    })
  }

  def get(groupCode: String): Option[GroupGetResponse] = {
    groupDAO.get(groupCode).map(g => GroupGetResponse(g.group_code, g.group_name, g.status, g.is_system))
  }

  def insert(request: GroupInsertRequest, sessionInfo: SessionInfo): Either[GroupServiceError, GroupInsertResponse] = {
    for {
      _ <- validateGroupCode(request.group_code)
      _ <- validateGroupName(request.group_name)
      _ <- validateStatus(request.status)
      _ <- validateAdminUser(request.admin_user)
      result <- insertGroupAndAdmin(request, sessionInfo)
    } yield result
  }

  private def insertGroupAndAdmin(request: GroupInsertRequest, sessionInfo: SessionInfo): Either[GroupServiceError, GroupInsertResponse] = {
    val now = ZonedDateTime.now()
    val email = request.admin_user.email.trim
    try {
      DB.localTx(implicit session => {
        if (groupDAO.get(request.group_code).nonEmpty) {
          Left(GroupServiceError.AlreadyExists)
        } else if (userDAO.isEmailTaken(email, None)) {
          Left(GroupServiceError.EmailAlreadyExists)
        } else {
          groupDAO.create(Group(
            request.group_code,
            request.group_name.trim,
            request.status,
            is_system = false,
            sessionInfo.user_id,
            sessionInfo.user_id,
            now,
            now
          ))
          userDAO.create(User(
            id = UUID.randomUUID(),
            username = email,
            // OIDC でログインするためパスワードは使わない（UserServiceImpl と同様にランダム値を入れる）
            password = Some(new ShiroPasswordEncoder(new DefaultPasswordService).encode(UUID.randomUUID().toString)),
            user_group = Some(request.group_code),
            role = Some(ROLE_ADMIN),
            first_name = Some(request.admin_user.first_name.trim),
            last_name = Some(request.admin_user.last_name.trim),
            full_name = None,
            email = Some(email),
            avatar_url = None,
            activated = false,
            deletable = true,
            created = now,
            modified = now
          ))
          Right(GroupInsertResponse(request.group_code))
        }
      })
    } catch {
      // 同時作成で主キーが重複した場合
      case _: SQLIntegrityConstraintViolationException => Left(GroupServiceError.AlreadyExists)
    }
  }

  def update(request: GroupUpdateRequest, sessionInfo: SessionInfo): Either[GroupServiceError, GroupUpdateResponse] = {
    for {
      _ <- validateGroupName(request.group_name)
      _ <- validateStatus(request.status)
      result <- DB.localTx(implicit session => {
        groupDAO.get(request.group_code) match {
          case None => Left(GroupServiceError.NotFound)
          case Some(g) if g.is_system && request.status != Group.STATUS_ACTIVE =>
            Left(GroupServiceError.CannotDisableSystemGroup)
          case Some(g) =>
            groupDAO.update(g.copy(
              group_name = request.group_name.trim,
              status = request.status,
              modified_user = sessionInfo.user_id,
              modified = ZonedDateTime.now()
            ))
            Right(GroupUpdateResponse(g.group_code))
        }
      })
    } yield result
  }

  def getActiveGroup(groupCode: String): Option[Group] = {
    groupDAO.get(groupCode).filter(_.isActive)
  }
}

object GroupServiceImpl {
  val ROLE_ADMIN = "admin"

  // 他テーブルの user_group が varchar(30) のため 30 文字まで。WP プラグインの設定値にもなるため記号は - と _ のみ
  private val GroupCodePattern = "^[A-Za-z0-9_-]{1,30}$".r
  private val MaxGroupNameLength = 255
  // m_userinfo の first_name / last_name が varchar(30)
  private val MaxPersonNameLength = 30
  private val MaxEmailLength = 255

  private[Group] def validateGroupCode(code: String): Either[GroupServiceError, Unit] =
    if (GroupCodePattern.matches(code)) Right(()) else Left(GroupServiceError.InvalidGroupCode)

  private[Group] def validateGroupName(name: String): Either[GroupServiceError, Unit] =
    if (name.trim.nonEmpty && name.trim.length <= MaxGroupNameLength) Right(()) else Left(GroupServiceError.InvalidGroupName)

  private[Group] def validateStatus(status: Int): Either[GroupServiceError, Unit] =
    if (status == Group.STATUS_ACTIVE || status == Group.STATUS_DISABLED) Right(()) else Left(GroupServiceError.InvalidStatus)

  private[Group] def validateAdminUser(user: GroupInsertAdminUserRequest): Either[GroupServiceError, Unit] = {
    val email = user.email.trim
    val validEmail = email.nonEmpty && email.length <= MaxEmailLength && email.matches("^[^@\\s]+@[^@\\s]+$")
    def validName(n: String) = n.trim.nonEmpty && n.trim.length <= MaxPersonNameLength
    if (validEmail && validName(user.last_name) && validName(user.first_name)) Right(()) else Left(GroupServiceError.InvalidAdminUser)
  }
}
