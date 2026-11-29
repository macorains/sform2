package net.macolabo.sform2.controllers

import com.google.inject.Inject
import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.services.Group.{GroupService, GroupServiceError}
import net.macolabo.sform2.domain.services.Group.quota.GroupQuotaExceeded
import net.macolabo.sform2.domain.services.User.{UserSaveRequest, UserService}
import org.pac4j.core.profile.UserProfile
import org.pac4j.play.scala.{Security, SecurityComponents}
import play.api.i18n.I18nSupport
import play.api.libs.json.{JsError, Json}
import play.api.mvc.{Action, AnyContent, Result}

import scala.concurrent.{ExecutionContext, Future}

/**
 * 任意のグループのユーザー管理（システム管理者専用）
 *
 * グループ管理者が全員いなくなったグループの復旧などに使う。
 * 対象グループは URL の group_code で指定し、停止中のグループも操作できる。
 * チェック内容（メールアドレスの全体一意・上限数・他グループのユーザーの付け替え防止）は
 * グループ管理者用の UserController と同じ UserService を通す。
 */
class SystemUserController @Inject()(
  val controllerComponents: SecurityComponents,
  userService: UserService,
  val groupService: GroupService
)(
  implicit
  ex: ExecutionContext
) extends Security[UserProfile]
  with I18nSupport
  with SessionAuthentication {

  // GET /system/group/:group_code/user
  def getList(groupCode: String): Action[AnyContent] = SystemAdminAuthenticated {
    withGroup(groupCode)(group => Ok(Json.toJson(userService.getList(group))))
  }

  // GET /system/group/:group_code/usage
  def usage(groupCode: String): Action[AnyContent] = SystemAdminAuthenticated {
    groupService.getUsage(groupCode) match {
      case Some(usage) => Ok(Json.toJson(usage))
      case None => notFound
    }
  }

  // POST /system/group/:group_code/user
  def save(groupCode: String): Action[AnyContent] = SystemAdminAuthenticated.async { implicit request =>
    withGroupAsync(groupCode) { group =>
      request.body.asJson match {
        case Some(jsBody) =>
          jsBody.validate[UserSaveRequest].fold(
            errors => Future.successful(BadRequest(JsError.toJson(errors))),
            value => userService.checkSaveRequest(value, group) match {
              case Some("NOT_FOUND") => Future.successful(NotFound(Json.obj("message" -> "NOT_FOUND")))
              case Some(code) => Future.successful(BadRequest(Json.obj("message" -> code)))
              case None => userService.save(value, group, SessionInfo(request.session).user_id).map {
                case Right(_) => Ok
                case Left(code) => saveErrorResult(code)
              }
            }
          )
        case None => Future.successful(BadRequest("Missing JSON"))
      }
    }
  }

  // DELETE /system/group/:group_code/user/:user_id
  def delete(groupCode: String, userId: String): Action[AnyContent] = SystemAdminAuthenticated { implicit request =>
    withGroup(groupCode) { group =>
      userService.delete(userId, group, SessionInfo(request.session).user_id) match {
        case Some(code) => BadRequest(Json.obj("message" -> code))
        case None => Ok
      }
    }
  }

  private def notFound: Result = NotFound(Json.obj("message" -> GroupServiceError.NotFound.code))

  // URL の group_code は大文字小文字を区別せずに一致するので、登録済みの表記（m_group.group_code）に揃えて使う
  private def withGroup(groupCode: String)(f: String => Result): Result =
    groupService.get(groupCode).map(g => f(g.group_code)).getOrElse(notFound)

  private def withGroupAsync(groupCode: String)(f: String => Future[Result]): Future[Result] =
    groupService.get(groupCode).map(g => f(g.group_code)).getOrElse(Future.successful(notFound))

  // 上限超過は 409、それ以外（最後の管理者の降格など）は 400
  private def saveErrorResult(code: String): Result =
    if (code == GroupQuotaExceeded.Users.code) Conflict(Json.obj("message" -> code))
    else BadRequest(Json.obj("message" -> code))
}
