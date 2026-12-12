package net.macolabo.sform.api.controllers

import org.pac4j.core.profile.CommonProfile
import org.pac4j.jwt.config.signature.SecretSignatureConfiguration
import net.macolabo.sform.api.security.ExpiringJwtAuthenticator
import org.pac4j.jwt.profile.JwtGenerator
import org.scalatestplus.play.PlaySpec
import play.api.Configuration

import java.time.Instant
import scala.concurrent.duration.DurationInt

class SignInControllerJwtExpirationSpec extends PlaySpec {

  private val secret = "12345678901234567890123456789012"

  private def profile: CommonProfile = {
    val p = new CommonProfile()
    p.setId("receiver")
    p.addAttribute("user_group", "hoge")
    p
  }

  /** SecurityModule.provideHeaderClient と同じ方法で検証する */
  private def validate(token: String) = {
    val authenticator = new ExpiringJwtAuthenticator()
    authenticator.addSignatureConfiguration(new SecretSignatureConfiguration(secret))
    Option(authenticator.validateToken(token))
  }

  "generateToken" must {
    "有効期限内の JWT は検証に通り、グループを取り出せる" in {
      val token = SignInController.generateToken(secret, profile, 5.minutes, Instant.now())
      val restored = validate(token)
      restored must not be empty
      FormController.userGroupOf(restored.toList) mustBe Some("hoge")
    }

    "有効期限を過ぎた JWT は拒否される" in {
      val token = SignInController.generateToken(secret, profile, 5.minutes, Instant.now().minusSeconds(6 * 60))
      validate(token) mustBe empty
    }

    "有効期限の無い JWT（期限を付ける前に発行されたもの）は拒否される" in {
      val token = new JwtGenerator(new SecretSignatureConfiguration(secret)).generate(profile)
      validate(token) mustBe empty
    }
  }

  "jwtExpiration" must {
    "sform.jwt.expiration の値を使う" in {
      SignInController.jwtExpiration(Configuration("sform.jwt.expiration" -> "90 seconds")) mustBe 90.seconds
    }

    "未設定・0 以下・無期限なら既定値（5 分）にする" in {
      SignInController.jwtExpiration(Configuration.empty) mustBe 5.minutes
      SignInController.jwtExpiration(Configuration("sform.jwt.expiration" -> "0 seconds")) mustBe 5.minutes
      SignInController.jwtExpiration(Configuration("sform.jwt.expiration" -> "-1 minutes")) mustBe 5.minutes
      SignInController.jwtExpiration(Configuration("sform.jwt.expiration" -> "infinite")) mustBe 5.minutes
    }
  }
}
