package net.macolabo.sform2.domain.services.Group.quota

import net.macolabo.sform2.domain.models.daos.GroupDAO
import net.macolabo.sform2.domain.models.entity.group.Group
import scalikejdbc._

import javax.inject.Inject

class GroupQuotaServiceImpl @Inject()(groupDAO: GroupDAO) extends GroupQuotaService {

  def withinUserQuota[T](groupCode: String)(block: DBSession => T): Either[GroupQuotaExceeded, T] =
    withinQuota(groupCode, _.max_users, groupDAO.countUsers(_)(_), GroupQuotaExceeded.Users)(block)

  def withinFormQuota[T](groupCode: String)(block: DBSession => T): Either[GroupQuotaExceeded, T] =
    withinQuota(groupCode, _.max_forms, groupDAO.countForms(_)(_), GroupQuotaExceeded.Forms)(block)

  def withGroupLock[T](groupCode: String)(block: DBSession => T): T = {
    DB.localTx(implicit session => {
      groupDAO.getForUpdate(groupCode)
      block(session)
    })
  }

  private def withinQuota[T](
    groupCode: String,
    limitOf: Group => Option[Int],
    count: (String, DBSession) => Int,
    exceeded: GroupQuotaExceeded
  )(block: DBSession => T): Either[GroupQuotaExceeded, T] = {
    DB.localTx(implicit session => {
      // 行ロックで同じグループへの作成を直列化する。
      // グループの存在と有効性は認証（SessionAuthentication）で確認済みなので、ここでは上限だけを見る
      val limit = groupDAO.getForUpdate(groupCode).flatMap(limitOf)
      if (limit.exists(count(groupCode, session) >= _)) Left(exceeded)
      else Right(block(session))
    })
  }
}
