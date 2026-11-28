package net.macolabo.sform2.domain.models.daos

import net.macolabo.sform2.domain.models.entity.group.Group
import net.macolabo.sform2.domain.models.entity.user.User
import net.macolabo.sform2.domain.models.helper.SformTestHelper
import org.scalatest.BeforeAndAfterAll
import org.scalatest.flatspec.FixtureAnyFlatSpec
import scalikejdbc._
import scalikejdbc.scalatest.AutoRollback

import java.nio.file.{Files, Paths}
import java.time.ZonedDateTime
import java.util.UUID

class GroupDAOImplSpec extends FixtureAnyFlatSpec with SformTestHelper with AutoRollback with BeforeAndAfterAll {
  behavior of "GroupDAO"

  // テスト用 DB（sform_test）には adminApi の default evolutions が適用されないため、
  // evolution の DDL をそのまま使って m_group を用意する
  override def beforeAll(): Unit = {
    val evolution = new String(Files.readAllBytes(Paths.get("adminApi/conf/evolutions/default/7.sql")), "UTF-8")
    val ddl = "CREATE TABLE m_group \\([\\s\\S]*?\\)[^;]*;".r.findFirstIn(evolution).get
      .replace("CREATE TABLE m_group", "CREATE TABLE IF NOT EXISTS m_group")
      .stripSuffix(";")
    DB.autoCommit(implicit s => SQL(ddl).execute().apply())
  }

  private val dao = new GroupDAOImpl()
  private val now = ZonedDateTime.now().withNano(0)
  private def group(code: String) = Group(code, s"$code name", Group.STATUS_ACTIVE, is_system = false, "creator", "creator", now, now)

  it should "create and get a group, matching the code case-insensitively" in { implicit session =>
    dao.create(group("DaoSpec-Acme")) mustBe 1
    val found = dao.get("daospec-acme")
    assert(found.map(_.group_code).contains("DaoSpec-Acme"))
    assert(found.map(_.group_name).contains("DaoSpec-Acme name"))
    assert(found.exists(_.isActive))
    assert(found.exists(!_.is_system))
    assert(dao.get("daospec-none").isEmpty)
  }

  it should "reject a code differing only in case" in { implicit session =>
    dao.create(group("DaoSpec-Dup"))
    assertThrows[java.sql.SQLException](dao.create(group("daospec-dup")))
  }

  it should "update only name, status and modifier" in { implicit session =>
    dao.create(group("DaoSpec-Upd"))
    val updated = group("DaoSpec-Upd").copy(
      group_name = "changed", status = Group.STATUS_DISABLED, is_system = true, modified_user = "modifier", created_user = "other"
    )
    dao.update(updated) mustBe 1
    val found = dao.get("DaoSpec-Upd").get
    found.group_name mustBe "changed"
    found.status mustBe Group.STATUS_DISABLED
    found.modified_user mustBe "modifier"
    found.is_system mustBe false
    found.created_user mustBe "creator"
  }

  it should "list groups and count users per group" in { implicit session =>
    dao.create(group("DaoSpec-List"))
    val userDAO = new UserDAOImpl()
    Seq("DaoSpec-List", "daospec-list").foreach { g =>
      userDAO.create(User(UUID.randomUUID(), s"${UUID.randomUUID()}@example.com", Some("x"), Some(g), Some("operator"),
        None, None, None, None, None, activated = false, deletable = true, now, now))
    }
    assert(dao.getList().exists(_.group_code == "DaoSpec-List"))
    dao.countUsersByGroup().get("daospec-list") mustBe Some(2)
  }

  // must を FlatSpec でも使うため
  implicit class MustOps[T](actual: T) {
    def mustBe(expected: T): Unit = assert(actual == expected)
  }
}
