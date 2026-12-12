package net.macolabo.sform.api.security

import com.nimbusds.jwt.JWT
import org.pac4j.core.context.CallContext
import org.pac4j.core.credentials.TokenCredentials
import org.pac4j.jwt.credentials.authenticator.JwtAuthenticator

/**
 * 有効期限（exp クレーム）付きの JWT だけを受け付ける JwtAuthenticator。
 * 期限切れは JwtAuthenticator が拒否する（プロファイルを作らない）が、exp の無い JWT はそのまま通してしまうため、
 * 有効期限を付ける前に発行された（ずっと使える）JWT も同じようにプロファイルを作らずに拒否する。
 * createJwtProfile は署名の検証（暗号化されていれば復号）が済んだ JWT で呼ばれるので、ここで exp を見る。
 */
class ExpiringJwtAuthenticator extends JwtAuthenticator {

  override protected def createJwtProfile(ctx: CallContext, credentials: TokenCredentials, jwt: JWT): Unit = {
    if (Option(jwt.getJWTClaimsSet.getExpirationTime).isEmpty) {
      logger.warn("The JWT has no expiration time: no profile is built")
    } else {
      super.createJwtProfile(ctx, credentials, jwt)
    }
  }
}
