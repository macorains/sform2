package net.macolabo.sform.api.controllers

import org.pac4j.core.profile.{CommonProfile, UserProfile}
import org.pac4j.jwt.config.signature.SecretSignatureConfiguration
import org.pac4j.jwt.credentials.authenticator.JwtAuthenticator
import org.pac4j.jwt.profile.JwtGenerator
import org.scalatestplus.play.PlaySpec

class FormControllerUserGroupSpec extends PlaySpec {

  private val secret = "12345678901234567890123456789012"

  private def profileWith(userGroup: Option[AnyRef]): CommonProfile = {
    val profile = new CommonProfile()
    profile.setId("receiver")
    userGroup.foreach(g => profile.addAttribute("user_group", g))
    profile
  }

  "userGroupOf" must {
    "SignInController と同じ方法で発行した JWT からグループを取り出せる" in {
      val token = new JwtGenerator(new SecretSignatureConfiguration(secret)).generate(profileWith(Some("hoge")))
      val authenticator = new JwtAuthenticator()
      authenticator.addSignatureConfiguration(new SecretSignatureConfiguration(secret))
      val restored: UserProfile = authenticator.validateToken(token)

      FormController.userGroupOf(List(restored)) mustBe Some("hoge")
    }

    "グループが無い・空のプロファイルは None" in {
      FormController.userGroupOf(List(profileWith(None))) mustBe None
      FormController.userGroupOf(List(profileWith(Some("  ")))) mustBe None
      FormController.userGroupOf(Nil) mustBe None
    }
  }
}
