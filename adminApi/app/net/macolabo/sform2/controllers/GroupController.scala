package net.macolabo.sform2.controllers

import com.google.inject.Inject
import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.services.Group.{GroupService, GroupServiceError}
import net.macolabo.sform2.domain.services.Group.insert.GroupInsertRequest
import net.macolabo.sform2.domain.services.Group.update.GroupUpdateRequest
import org.pac4j.core.profile.UserProfile
import org.pac4j.play.scala.{Security, SecurityComponents}
import play.api.i18n.I18nSupport
import play.api.libs.json.{JsError, Json, Reads}
import play.api.mvc.{Action, AnyContent, Request, Result}

import scala.concurrent.ExecutionContext

/**
 * グループ管理（/system/group 配下はシステム管理者専用）と、ログイン中のグループの利用状況
 */
class GroupController @Inject()(
  val controllerComponents: SecurityComponents,
  val groupService: GroupService
)(
  implicit
  ex: ExecutionContext
) extends Security[UserProfile]
  with I18nSupport
  with SessionAuthentication {

  // GET /group/usage（ログイン中のグループのユーザー数・フォーム数と上限）
  def usage: Action[AnyContent] = Authenticated { implicit request =>
    groupService.getUsage(SessionInfo(request.session).user_group) match {
      case Some(usage) => Ok(Json.toJson(usage))
      case None => errorResult(GroupServiceError.NotFound)
    }
  }

  // GET /system/group/list
  def getList: Action[AnyContent] = SystemAdminAuthenticated {
    Ok(Json.toJson(groupService.getList))
  }

  // GET /system/group/:group_code
  def get(groupCode: String): Action[AnyContent] = SystemAdminAuthenticated {
    groupService.get(groupCode) match {
      case Some(group) => Ok(Json.toJson(group))
      case None => errorResult(GroupServiceError.NotFound)
    }
  }

  // POST /system/group/new
  def create: Action[AnyContent] = SystemAdminAuthenticated { implicit request =>
    withJsonBody[GroupInsertRequest] { (value, sessionInfo) =>
      groupService.insert(value, sessionInfo).fold(errorResult, res => Ok(Json.toJson(res)))
    }
  }

  // POST /system/group
  def save: Action[AnyContent] = SystemAdminAuthenticated { implicit request =>
    withJsonBody[GroupUpdateRequest] { (value, sessionInfo) =>
      groupService.update(value, sessionInfo).fold(errorResult, res => Ok(Json.toJson(res)))
    }
  }

  // SystemAdminAuthenticated を通っているのでセッションは有効
  private def withJsonBody[T: Reads](f: (T, SessionInfo) => Result)(implicit request: Request[AnyContent]): Result =
    request.body.asJson match {
      case Some(jsBody) =>
        jsBody.validate[T].fold(
          errors => BadRequest(JsError.toJson(errors)),
          value => f(value, SessionInfo(request.session))
        )
      case None => BadRequest("Missing JSON")
    }

  private def errorResult(error: GroupServiceError): Result = {
    val body = Json.obj("message" -> error.code)
    error match {
      case GroupServiceError.NotFound => NotFound(body)
      case GroupServiceError.AlreadyExists | GroupServiceError.EmailAlreadyExists => Conflict(body)
      case _ => BadRequest(body)
    }
  }
}
