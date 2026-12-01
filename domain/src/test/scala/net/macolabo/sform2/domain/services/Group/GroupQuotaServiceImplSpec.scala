package net.macolabo.sform2.domain.services.Group

import net.macolabo.sform2.domain.models.daos.GroupDAO
import net.macolabo.sform2.domain.models.entity.group.Group
import net.macolabo.sform2.domain.models.helper.SformTestHelper
import net.macolabo.sform2.domain.services.Group.quota.{GroupQuotaExceeded, GroupQuotaServiceImpl}
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.MockitoSugar
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.PlaySpec
import scalikejdbc.DBSession

import java.time.ZonedDateTime

// DB.localTx は sform_test への接続を使う（SQL は GroupDAO のモックが返すので実行しない）
class GroupQuotaServiceImplSpec extends PlaySpec with SformTestHelper with MockitoSugar with Matchers {

  private val now = ZonedDateTime.now()
  private def group(maxUsers: Option[Int], maxForms: Option[Int]) =
    Group("Acme", "Acme", Group.STATUS_ACTIVE, is_system = false, maxUsers, maxForms, "u", "u", now, now)

  private def dao(maxUsers: Option[Int], maxForms: Option[Int], users: Int, forms: Int): GroupDAO = {
    val groupDAO = mock[GroupDAO]
    when(groupDAO.getForUpdate(eqTo("acme"))(any[DBSession])).thenReturn(Some(group(maxUsers, maxForms)))
    when(groupDAO.countUsers(eqTo("acme"))(any[DBSession])).thenReturn(users)
    when(groupDAO.countForms(eqTo("acme"))(any[DBSession])).thenReturn(forms)
    groupDAO
  }

  "GroupQuotaService.withinUserQuota" must {
    "run the block when there is no limit" in {
      new GroupQuotaServiceImpl(dao(None, None, 1000, 0)).withinUserQuota("acme")(_ => "created") mustBe Right("created")
    }

    "run the block while below the limit, locking the group row" in {
      val groupDAO = dao(Some(3), None, 2, 0)
      new GroupQuotaServiceImpl(groupDAO).withinUserQuota("acme")(_ => "created") mustBe Right("created")
      verify(groupDAO).getForUpdate(eqTo("acme"))(any[DBSession])
    }

    "not run the block when the limit is reached or already exceeded" in {
      Seq(3, 5).foreach { users =>
        var ran = false
        new GroupQuotaServiceImpl(dao(Some(3), None, users, 0)).withinUserQuota("acme") { _ => ran = true } mustBe
          Left(GroupQuotaExceeded.Users)
        ran mustBe false
      }
    }

    "treat a limit of 0 as no new users allowed" in {
      new GroupQuotaServiceImpl(dao(Some(0), None, 0, 0)).withinUserQuota("acme")(_ => ()) mustBe Left(GroupQuotaExceeded.Users)
    }
  }

  "GroupQuotaService.withinFormQuota" must {
    "use the form limit and count, not the user ones" in {
      val service = new GroupQuotaServiceImpl(dao(Some(1), Some(2), 5, 1))
      service.withinFormQuota("acme")(_ => "created") mustBe Right("created")
      new GroupQuotaServiceImpl(dao(None, Some(2), 0, 2)).withinFormQuota("acme")(_ => ()) mustBe Left(GroupQuotaExceeded.Forms)
    }
  }

  "GroupQuotaService.withGroupLock" must {
    "lock the group row and run the block" in {
      val groupDAO = dao(None, None, 0, 0)
      new GroupQuotaServiceImpl(groupDAO).withGroupLock("acme")(_ => 42) mustBe 42
      verify(groupDAO).getForUpdate(eqTo("acme"))(any[DBSession])
    }
  }
}
