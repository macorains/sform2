package net.macolabo.sform.api.security

import com.nimbusds.jwt.JWTParser
import org.pac4j.core.context.CallContext
import org.pac4j.core.credentials.{Credentials, TokenCredentials}
import org.pac4j.core.profile.UserProfile
import org.pac4j.jwt.credentials.authenticator.JwtAuthenticator

import java.util.Optional
import scala.util.Try

/**
 * 有効期限（exp クレーム）付きの JWT だけを受け付ける JwtAuthenticator。
 * 期限切れは JwtAuthenticator が拒否するが、exp の無い JWT はそのまま通してしまうため、
 * 有効期限を付ける前に発行された（ずっと使える）JWT もここで拒否する。
 */
class ExpiringJwtAuthenticator extends JwtAuthenticator {

  override def validate(ctx: CallContext, cred: Credentials): Optional[Credentials] = {
    val result = super.validate(ctx, cred)
    cred match {
      case t: TokenCredentials if t.getUserProfile != null && !ExpiringJwtAuthenticator.hasExpiration(t.getToken) =>
        getLogger.warn("The JWT has no expiration time: no profile is built")
        t.setUserProfile(null)
        Optional.empty()
      case _ => result
    }
  }

  override def validateToken(token: String): UserProfile =
    Option(super.validateToken(token)).filter(_ => ExpiringJwtAuthenticator.hasExpiration(token)).orNull
}

object ExpiringJwtAuthenticator {
  /** 署名の検証は済んでいる前提で、exp クレームがあるかだけを見る */
  def hasExpiration(token: String): Boolean =
    Try(Option(JWTParser.parse(token).getJWTClaimsSet.getExpirationTime).isDefined).getOrElse(false)
}
