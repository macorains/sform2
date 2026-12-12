package net.macolabo.sform.api.modules

import org.scalatestplus.play.PlaySpec
import play.api.Configuration

class SecurityModuleJwtSecretSpec extends PlaySpec {

  "jwtVerificationSecret" must {
    "署名と同じ sform.jwt.secret を使う" in {
      val secret = "abcdefghijabcdefghijabcdefghij12"
      SecurityModule.jwtVerificationSecret(Configuration("sform.jwt.secret" -> secret)) mustBe secret
    }

    "未設定・空なら固定値ではなく推測できない値にする" in {
      val a = SecurityModule.jwtVerificationSecret(Configuration.empty)
      val b = SecurityModule.jwtVerificationSecret(Configuration("sform.jwt.secret" -> ""))
      a must not be b
      a must not be "12345678901234567890123456789012"
      a.length must be >= 32
    }
  }
}
