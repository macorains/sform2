package net.macolabo.sform2.controllers

import net.macolabo.sform2.domain.services.Group.GroupService
import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.services.Form.sendtestmail.FormSendTestMailRequest
import net.macolabo.sform2.domain.services.Form.update.FormUpdateRequest
import net.macolabo.sform2.domain.services.Form.preview.{FormPreviewRequest, FormPreviewService}

import javax.inject._
import net.macolabo.sform2.domain.services.Form.FormService
import org.webjars.play.WebJarsUtil
import play.api.i18n.I18nSupport
import play.api.libs.json.Json._
import play.api.mvc._
import org.pac4j.core.profile.UserProfile
import org.pac4j.play.scala.{Security, SecurityComponents}
import play.api.libs.json.{JsError, Json}

import scala.jdk.CollectionConverters._
import scala.concurrent.ExecutionContext
import scala.util.{Failure, Success, Try}

class FormController @Inject() (
  val controllerComponents: SecurityComponents,
  formService: FormService,
  formPreviewService: FormPreviewService,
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

  /**
   * フォームデータ取得
   * @return フォームデータ
   */
  def get(hashed_form_id: String): Action[AnyContent] = Authenticated  { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        val res = formService.getForm(hashed_form_id, sessionInfo)
        Ok(toJson(res))
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }
  }

  /**
   * フォーム一覧取得
   * GET /form/list
   * @return フォームデータのリスト
   */
  def getList: Action[AnyContent] = Authenticated { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        val res = formService.getList(sessionInfo)
        Ok(toJson(res))
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }

  }

  /**
   * フォーム更新
   * @return
   */
  def save(): Action[AnyContent] = Authenticated  { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        request.body.asJson match {
          case Some(jsBody) =>
            jsBody.validate[FormUpdateRequest].fold(
              errors => BadRequest(JsError.toJson(errors)),
              value => {
                formService.update(value, sessionInfo).fold(
                  exceeded => Conflict(Json.obj("message" -> exceeded.code)),
                  result => Ok(toJson(result))
                )
              }
            )
          case None => BadRequest("Missing JSON")
        }
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }
  }

  /**
   * フォーム作成
   * @return
   */
  def create(): Action[AnyContent] = Authenticated  { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        request.body.asJson match {
          case Some(jsBody) =>
            jsBody.validate[FormUpdateRequest].fold(
              errors => BadRequest(JsError.toJson(errors)),
              value => {
                formService.insert(value, sessionInfo).fold(
                  exceeded => Conflict(Json.obj("message" -> exceeded.code)),
                  result => Ok(toJson(result))
                )
              }
            )
          case None => BadRequest("Missing JSON")
        }
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }
  }

  /**
   * フォーム削除
   * DELETE /form/<form_id>
   * @param hashed_form_id フォームハッシュID
   * @return
   */
  def delete(hashed_form_id: String): Action[AnyContent] = Authenticated  { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(sessionInfo) =>
        val result = formService.deleteForm(hashed_form_id, sessionInfo)
        Ok(toJson(result))
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }
  }

  /**
   * メール送信テスト
   * POST /form/test/mail
   * @return
   */
  def sendTestMail(): Action[AnyContent] = Authenticated { implicit request =>
    Try(SessionInfo(request.session)) match {
      case Success(_) =>
        request.body.asJson match {
          case Some(jsBody) =>
            jsBody.validate[FormSendTestMailRequest].fold(
              errors => BadRequest(JsError.toJson(errors)),
              value => Ok(toJson(formService.sendTestMail(value)))
            )
          case None => BadRequest("Missing JSON")
        }
      case Failure(e) =>
        Unauthorized(s"Session invalid. ${e.getMessage}")
    }
  }

  /**
   * フォーム画面プレビュー
   * POST /form/preview
   * 編集中（未保存）のフォームから、入力・確認・完了画面の HTML を生成する
   * @return {"html": "..."}
   */
  def preview(): Action[AnyContent] = Authenticated { implicit request =>
    request.body.asJson match {
      case Some(jsBody) =>
        jsBody.validate[FormPreviewRequest].fold(
          errors => BadRequest(JsError.toJson(errors)),
          value => formPreviewService.preview(value) match {
            case Some(result) => Ok(toJson(result))
            case None => BadRequest(Json.obj("message" -> "INVALID_SCREEN"))
          }
        )
      case None => BadRequest("Missing JSON")
    }
  }
}
