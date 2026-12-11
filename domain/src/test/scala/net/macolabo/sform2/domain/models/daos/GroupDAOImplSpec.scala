package net.macolabo.sform2.domain.models.daos

import net.macolabo.sform2.domain.models.entity.group.Group
import net.macolabo.sform2.domain.models.entity.user.User
import net.macolabo.sform2.domain.models.helper.SformTestHelper
import org.scalatest.flatspec.FixtureAnyFlatSpec
import scalikejdbc._
import scalikejdbc.scalatest.AutoRollback

import java.time.ZonedDateTime
import java.util.UUID

class GroupDAOImplSpec extends FixtureAnyFlatSpec with SformTestHelper with AutoRollback {
  behavior of "GroupDAO"

  private val dao = new GroupDAOImpl()
  private val now = ZonedDateTime.now().withNano(0)
  private def group(code: String) = Group(code, s"$code name", Group.STATUS_ACTIVE, is_system = false, None, None, "creator", "creator", now, now)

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

  it should "update only name, status, limits and modifier" in { implicit session =>
    dao.create(group("DaoSpec-Upd").copy(max_users = Some(3)))
    dao.get("DaoSpec-Upd").flatMap(_.max_users) mustBe Some(3)
    val updated = group("DaoSpec-Upd").copy(
      group_name = "changed", status = Group.STATUS_DISABLED, is_system = true, modified_user = "modifier", created_user = "other",
      max_users = None, max_forms = Some(7)
    )
    dao.update(updated) mustBe 1
    val found = dao.get("DaoSpec-Upd").get
    found.group_name mustBe "changed"
    found.status mustBe Group.STATUS_DISABLED
    found.modified_user mustBe "modifier"
    found.is_system mustBe false
    found.created_user mustBe "creator"
    found.max_users mustBe None
    found.max_forms mustBe Some(7)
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
    dao.countUsers("DAOSPEC-LIST") mustBe 2
    dao.countUsers("daospec-none") mustBe 0
  }

  it should "lock a group row and count forms per group" in { implicit session =>
    dao.create(group("DaoSpec-Form"))
    dao.getForUpdate("daospec-form").map(_.group_code) mustBe Some("DaoSpec-Form")
    SQL("""INSERT INTO d_form (hashed_id, form_index, name, title, status, cancel_url, complete_url, user_group)
      VALUES (?, 1, 'f', 'f', 1, '', '', 'daospec-form')""")
      .bind(UUID.randomUUID().toString.take(30)).update().apply()
    dao.countForms("DaoSpec-Form") mustBe 1
    dao.countFormsByGroup().get("daospec-form") mustBe Some(1)
  }

  // must を FlatSpec でも使うため
  implicit class MustOps[T](actual: T) {
    def mustBe(expected: T): Unit = assert(actual == expected)
  }
}
