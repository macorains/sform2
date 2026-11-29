package net.macolabo.sform2.controllers

import net.macolabo.sform2.domain.services.Group.GroupService
import net.macolabo.sform2.domain.services.Group.quota.GroupQuotaExceeded
import javax.inject._
import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.services.User.{UserSaveRequest, UserService}
import org.webjars.play.WebJarsUtil
import play.api.i18n.I18nSupport
import play.api.libs.json._
import play.api.mvc._
import org.pac4j.core.profile.UserProfile
import org.pac4j.play.scala.{Security, SecurityComponents}

import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success, Try}

class UserController @Inject() (
  val controllerComponents: SecurityComponents,
  userService: UserService,
  val groupService: GroupService
)(
  implicit
  webJarsUtil: WebJarsUtil,
  ex: ExecutionContext
) extends Security[UserProfile]
  with I18nSupport
  with Pac4jUtil
  with SessionAuthentication
{

  // GET /user
  def getList: Action[AnyContent] = GroupAdminAuthenticated { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        val res = userService.getList(sessionInfo.user_group)
        Ok(Json.toJson(res))
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }
  }

  // ユーザーの保存
  // POST /user
  def save: Action[AnyContent] = GroupAdminAuthenticated.async { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        request.body.asJson match {
          case Some(jsBody) =>
            jsBody.validate[UserSaveRequest].fold(
              errors => Future.successful(BadRequest(JsError.toJson(errors))),
              value => {
                userService.checkSaveRequest(value, sessionInfo.user_group) match {
                  case Some("NOT_FOUND") => Future.successful(NotFound(Json.obj("message" -> "NOT_FOUND")))
                  case Some(code) => Future.successful(BadRequest(Json.obj("message" -> code)))
                  case None => userService.save(value, sessionInfo.user_group, sessionInfo.user_id).map {
                    case Right(_) => Ok
                    case Left(code) => saveErrorResult(code)
                  }
                }
              }
            )
          case None => Future.successful(BadRequest("Missing JSON"))
        }
      case Failure(e) =>
        Future.successful(Unauthorized(s"Session invalid. ${e.getMessage}"))
    }
  }

  // ユーザーの削除
  // DELETE /user
  def delete(userId: String): Action[AnyContent] = GroupAdminAuthenticated { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        userService.delete(userId, sessionInfo.user_group, sessionInfo.user_id) match {
          case Some(code) => BadRequest(Json.obj("message" -> code))
          case None => Ok
        }
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }
  }

  // 上限超過は 409、それ以外（最後の管理者の降格など）は 400
  private def saveErrorResult(code: String): Result =
    if (code == GroupQuotaExceeded.Users.code) Conflict(Json.obj("message" -> code))
    else BadRequest(Json.obj("message" -> code))
}
