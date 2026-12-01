package net.macolabo.sform2.controllers

import net.macolabo.sform2.domain.models.SessionInfo
import net.macolabo.sform2.domain.models.entity.group.Group
import net.macolabo.sform2.domain.services.Group.GroupService
import play.api.libs.json.Json
import play.api.mvc._

import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success, Try}

/**
 * 管理画面 API 用の認証・認可。
 *
 * ログイン状態は Play のセッション Cookie（HttpOnly / SameSite=Lax）だけで管理する。
 * セッションに user_id / user_group / user_role が揃っていて、かつ所属グループが有効な場合のみ
 * アクションを実行する。
 * - セッション不備: 401（フロントはこれを受けてログイン画面へ遷移する）
 * - グループが停止中・存在しない: 401 + セッション破棄（グループ停止をログイン中のユーザーにも即時反映するため、
 *   リクエストごとに m_group を確認する）
 * - ロール不足: 403
 *
 * Cookie で認証するため CSRF 対策が前提になる。Play の CSRFFilter
 * （bypassCorsTrustedOrigins = false）により、状態を変更するリクエストは
 * カスタムヘッダー（X-Requested-With）付きでなければ拒否される。
 * カスタムヘッダー付きのクロスオリジンリクエストは CORS の allowedOrigins でしか許可されない。
 */
trait SessionAuthentication { self: BaseController =>

  /** グループの有効判定に使う。各コントローラのコンストラクタで注入する */
  def groupService: GroupService

  abstract class SessionActionBuilder(authorized: (SessionInfo, Group) => Boolean)
    extends ActionBuilder[Request, AnyContent] {

    override def parser: BodyParser[AnyContent] = self.controllerComponents.parsers.defaultBodyParser

    override protected def executionContext: ExecutionContext = self.controllerComponents.executionContext

    override def invokeBlock[A](request: Request[A], block: Request[A] => Future[Result]): Future[Result] =
      Try(SessionInfo(request.session)) match {
        case Failure(e) =>
          Future.successful(Results.Unauthorized(s"Session invalid. ${e.getMessage}"))
        case Success(sessionInfo) =>
          groupService.getActiveGroup(sessionInfo.user_group) match {
            case None =>
              Future.successful(Results.Unauthorized("Group is not active.").withNewSession)
            case Some(group) if !authorized(sessionInfo, group) =>
              Future.successful(Results.Forbidden(Json.obj("message" -> "FORBIDDEN")))
            case Some(_) =>
              block(request)
          }
      }
  }

  /** ログイン済みであること */
  object Authenticated extends SessionActionBuilder((_, _) => true)

  /** グループ管理者（role = admin）であること */
  object GroupAdminAuthenticated extends SessionActionBuilder((sessionInfo, _) => sessionInfo.isAdmin)

  /** システム管理者（システム管理グループの role = admin）であること */
  object SystemAdminAuthenticated extends SessionActionBuilder((sessionInfo, group) => sessionInfo.isAdmin && group.is_system)
}
