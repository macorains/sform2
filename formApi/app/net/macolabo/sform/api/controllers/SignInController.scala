package net.macolabo.sform.api.controllers

import org.pac4j.core.profile.UserProfile
import org.pac4j.jwt.config.signature.SecretSignatureConfiguration
import org.pac4j.jwt.profile.JwtGenerator
import org.pac4j.play.scala.{Security, SecurityComponents}
import play.api.i18n.I18nSupport
import play.api.libs.json.Json
import play.api.mvc.{Action, AnyContent, Request}
import play.api.{Configuration, Environment}

import javax.inject._
import java.time.Instant
import java.util.Date
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.{Duration, DurationInt, FiniteDuration}
import scala.jdk.CollectionConverters.CollectionHasAsScala

/**
  * The `Sign In` controller.
  * @param env Environment
  * @param controllerComponents             The Play controller components.
  * @param configuration          The Play configuration.
  */
class SignInController @Inject() (
                                   env: Environment,
                                   val controllerComponents: SecurityComponents,
                                   configuration: Configuration
                                 )(
                                   implicit
                                   ex: ExecutionContext
                                 ) extends Security[UserProfile]
  with I18nSupport
  with Pac4jUtil
{

  // フォームで認証→JWT発行の流れでの認証処理
  // ApiTokenDAOを通じてd_apitokenの内容を参照している
  def auth: Action[AnyContent] = Secure("DirectFormClient") { implicit request: Request[AnyContent] =>
    val profiles = getProfiles(controllerComponents)(request)
    profiles.asScala.toList.headOption.map(profile => {
      configuration.getOptional[String]("sform.jwt.secret").filter(_.nonEmpty).map(jwtSecret => {
        val token = SignInController.generateToken(jwtSecret, profile, SignInController.jwtExpiration(configuration), Instant.now())
        Ok(Json.toJson(token)).withHeaders("X-Auth-Token" -> token)
      }).getOrElse(InternalServerError("sfrom.jwt.secret not found."))
    }).getOrElse(Forbidden(""))

//    val token = if(profiles.asScala.nonEmpty) {
//      val profile = profiles.get(0)
//      configuration.getOptional[String]("sform.jwt.secret").map(jwtSecret => {
//        val generator = new JwtGenerator(new SecretSignatureConfiguration(jwtSecret))
//        Some(generator.generate(profile))
//      }).getOrElse(InternalServerError("sfrom.jwt.secret not found."))
//    } else None
//    Ok(Json.toJson(token)).withHeaders("X-Auth-Token" -> token.getOrElse(""))
  }
}

object SignInController {
  /** sform.jwt.expiration が無い場合の JWT の有効期間。プラグインは API を呼ぶたびに /signin するので短くてよい */
  val DefaultJwtExpiration: FiniteDuration = 5.minutes

  /** JWT の有効期間（sform.jwt.expiration）。0 以下や無期限の指定は使わず既定値にする */
  def jwtExpiration(configuration: Configuration): FiniteDuration =
    configuration.getOptional[Duration]("sform.jwt.expiration")
      .collect { case d: FiniteDuration if d > Duration.Zero => d }
      .getOrElse(DefaultJwtExpiration)

  /** now から expiration だけ有効な（exp クレーム付きの）JWT を発行する */
  def generateToken(jwtSecret: String, profile: UserProfile, expiration: FiniteDuration, now: Instant): String = {
    val generator = new JwtGenerator(new SecretSignatureConfiguration(jwtSecret))
    generator.setExpirationTime(Date.from(now.plusMillis(expiration.toMillis)))
    generator.generate(profile)
  }
}
