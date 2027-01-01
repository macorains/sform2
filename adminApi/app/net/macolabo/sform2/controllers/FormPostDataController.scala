package net.macolabo.sform2.controllers

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.services.FormPostData.list.{FormPostDataListRequest, FormPostDataListService}
import net.macolabo.sform2.domain.services.Group.GroupService

import javax.inject.Inject
import org.webjars.play.WebJarsUtil
import play.api.i18n.I18nSupport
import play.api.libs.json.Json
import play.api.mvc.{Action, AnyContent}
import org.pac4j.core.profile.UserProfile
import org.pac4j.play.scala.{Security, SecurityComponents}

import scala.concurrent.ExecutionContext
import scala.util.{Failure, Success, Try}

/**
 * フォームから送信されたデータの閲覧
 */
class FormPostDataController @Inject() (
  val controllerComponents: SecurityComponents,
  formPostDataListService: FormPostDataListService,
  val groupService: GroupService
)(
  implicit
  webJarsUtil: WebJarsUtil,
  ex: ExecutionContext
) extends Security[UserProfile]
  with I18nSupport
  with SessionAuthentication
{

  /**
   * 送信データ一覧（新しい順）
   * GET /formpost/:hashed_form_id?page=1&per_page=50&include_deleted=false
   * @return 別グループ・存在しないフォームは 404
   */
  def getList(hashed_form_id: String, page: Int, per_page: Int, include_deleted: Boolean): Action[AnyContent] = Authenticated { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        formPostDataListService.list(
          sessionInfo.user_group,
          FormPostDataListRequest(hashed_form_id, page, per_page, include_deleted)
        ) match {
          case Some(res) => Ok(Json.toJson(res))
          case None => NotFound(Json.obj("message" -> "NOT_FOUND"))
        }
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }
  }
}
