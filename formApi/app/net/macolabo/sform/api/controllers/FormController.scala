package net.macolabo.sform.api.controllers

import java.net.InetAddress

import javax.inject.Inject
import net.macolabo.sform2.domain.models.daos.GroupDAO
import net.macolabo.sform2.domain.services.Form.FormExecuteService
import org.pac4j.core.profile.UserProfile
import org.pac4j.play.scala.{Security, SecurityComponents}
import org.webjars.play.WebJarsUtil
import play.api.i18n.I18nSupport
import play.api.libs.json.Json
import play.api.mvc.{Action, AnyContent, Result}
import scala.concurrent.ExecutionContext

class FormController @Inject()(
                                val controllerComponents: SecurityComponents,
                                formExecuteService: FormExecuteService,
                                groupDAO: GroupDAO,
                              )(
                                implicit
                                webJarsUtil: WebJarsUtil,
                                ex: ExecutionContext
                              ) extends Security[UserProfile]
  with I18nSupport
{
  val hostname :String = InetAddress.getLocalHost.getHostName

  /**
    * フォーム呼び出し
    * @return
    */
  def load: Action[AnyContent] = Secure("HeaderClient") { implicit request =>
    withUserGroup(request.profiles) { userGroup =>
      request.body.asJson match {
        case Some(f) =>
          formExecuteService.load(f, request.host, userGroup).map(response => {
            Ok(Json.toJson(response))
          }).getOrElse(NotFound)
        case None => BadRequest
      }
    }
  }

  /**
    * フォームバリデート
    * FormId
    * FormData
    * @return
    */
  def validateForm: Action[AnyContent] = Secure("HeaderClient") { implicit request =>
    withUserGroup(request.profiles) { userGroup =>
      request.body.asJson match {
        case Some(f) =>
          formExecuteService.validate(f, request.host, userGroup).map(response => {
            Ok(Json.toJson(response))
          }).getOrElse(NotFound)
        case None => BadRequest
      }
    }
  }

  /**
    * フォーム確認画面HTML取得
    * @return
    */
  def confirmForm: Action[AnyContent] = Secure("HeaderClient") { implicit request =>
    withUserGroup(request.profiles) { userGroup =>
      request.body.asJson match {
        case Some(f) =>
          formExecuteService.confirm(f, request.host, userGroup).map(response => {
            Ok(Json.toJson(response))
          }).getOrElse(NotFound)
        case None => BadRequest
      }
    }
  }

  /**
    * フォーム登録
    * @return
    */
  def saveForm: Action[AnyContent] = Secure("HeaderClient") { implicit request =>
    withUserGroup(request.profiles) { userGroup =>
      request.body.asJson match {
        case Some(f) =>
          formExecuteService.complete(f, request.host, userGroup).map(response => {
            Ok(Json.toJson(response))
          }).getOrElse(NotFound)
        case None => BadRequest
      }
    }
  }

  /**
    * JWT のグループ（SignInController が発行時に入れた user_group）を取り出して block に渡す。
    * フォームはこのグループに属するものだけを扱うので、取り出せない JWT は拒否する。
    * 停止したグループは /signin だけでなく発行済みの JWT でも使えないよう、リクエストごとに m_group を確認する。
    */
  private def withUserGroup(profiles: List[UserProfile])(block: String => Result): Result =
    FormController.activeUserGroupOf(profiles, isActiveGroup).map(block).getOrElse(Forbidden)

  private def isActiveGroup(groupCode: String): Boolean = groupDAO.get(groupCode).exists(_.isActive)

  /**
    * js取得
    * @param path ajax呼び出し元
    * @return
    */
  def getjs(path: String): Action[AnyContent] = Secure("HeaderClient") { implicit request =>
    withUserGroup(request.profiles) { _ =>
      Ok(net.macolabo.sform.api.views.js.forminput.render(path)).as("text/javascript")
    }
  }
}

object FormController {
  /** JWT のプロファイルからグループを取り出す。無い・空の場合は None */
  def userGroupOf(profiles: List[UserProfile]): Option[String] =
    profiles.headOption
      .flatMap(p => Option(p.getAttribute("user_group")))
      .map(_.toString.trim)
      .filter(_.nonEmpty)

  /** JWT のプロファイルからグループを取り出し、有効（停止していない）なときだけ返す */
  def activeUserGroupOf(profiles: List[UserProfile], isActive: String => Boolean): Option[String] =
    userGroupOf(profiles).filter(isActive)
}
