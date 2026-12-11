package net.macolabo.sform2.domain.services.Form

import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.PlaySpec

class FormExecuteServiceCacheIdSpec extends PlaySpec with Matchers {

  "validCacheId" must {
    "setValidateCache が発行する UUID はそのまま受け付ける" in {
      val id = java.util.UUID.randomUUID.toString
      FormExecuteService.validCacheId(Some(id)) mustBe Some(id)
    }

    "UUID 以外の文字列は無いものとして扱う" in {
      FormExecuteService.validCacheId(Some("\"><img src=x onerror=alert(1)>")) mustBe None
      FormExecuteService.validCacheId(Some("")) mustBe None
      FormExecuteService.validCacheId(Some(java.util.UUID.randomUUID.toString + "x")) mustBe None
      FormExecuteService.validCacheId(None) mustBe None
    }
  }
}
