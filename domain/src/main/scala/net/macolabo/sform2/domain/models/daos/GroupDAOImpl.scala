package net.macolabo.sform2.domain.models.daos

import net.macolabo.sform2.domain.models.entity.form.Form
import net.macolabo.sform2.domain.models.entity.group.Group
import net.macolabo.sform2.domain.models.entity.user.User
import scalikejdbc._

class GroupDAOImpl extends GroupDAO {

  private def selectColumns(g: QuerySQLSyntaxProvider[SQLSyntaxSupport[Group], Group]): SelectSQLBuilder[Group] =
    select[Group](
      g.group_code,
      g.group_name,
      g.status,
      g.is_system,
      g.max_users,
      g.max_forms,
      g.created_user,
      g.modified_user,
      g.created,
      g.modified
    )

  def get(groupCode: String)(implicit session: DBSession = AutoSession): Option[Group] = {
    val g = Group.syntax("g")
    withSQL(
      selectColumns(g)
        .from(Group as g)
        .where
        .eq(g.group_code, groupCode)
    ).map(rs => Group(rs)).single().apply()
  }

  def getForUpdate(groupCode: String)(implicit session: DBSession): Option[Group] = {
    val g = Group.syntax("g")
    withSQL(
      selectColumns(g)
        .from(Group as g)
        .where
        .eq(g.group_code, groupCode)
        .forUpdate
    ).map(rs => Group(rs)).single().apply()
  }

  def getList()(implicit session: DBSession = AutoSession): List[Group] = {
    val g = Group.syntax("g")
    withSQL(
      selectColumns(g)
        .from(Group as g)
        .orderBy(g.group_code)
    ).map(rs => Group(rs)).list().apply()
  }

  def create(group: Group)(implicit session: DBSession = AutoSession): Int = {
    withSQL {
      val c = Group.column
      insert.into(Group).namedValues(
        c.group_code -> group.group_code,
        c.group_name -> group.group_name,
        c.status -> group.status,
        c.is_system -> group.is_system,
        c.max_users -> group.max_users,
        c.max_forms -> group.max_forms,
        c.created_user -> group.created_user,
        c.modified_user -> group.modified_user,
        c.created -> group.created,
        c.modified -> group.modified
      )
    }.update().apply()
  }

  def update(group: Group)(implicit session: DBSession = AutoSession): Int = {
    withSQL {
      val c = Group.column
      QueryDSL.update(Group).set(
        c.group_name -> group.group_name,
        c.status -> group.status,
        c.max_users -> group.max_users,
        c.max_forms -> group.max_forms,
        c.modified_user -> group.modified_user,
        c.modified -> group.modified
      )
        .where
        .eq(c.group_code, group.group_code)
    }.update().apply()
  }

  def countUsersByGroup()(implicit session: DBSession = AutoSession): Map[String, Int] = {
    val u = User.syntax("u")
    withSQL(
      select(u.user_group, sqls.count)
        .from(User as u)
        .groupBy(u.user_group)
    ).map(rs => (rs.stringOpt(1).getOrElse("").toLowerCase, rs.int(2))).list().apply()
      .groupMapReduce(_._1)(_._2)(_ + _)
  }

  def countUsers(groupCode: String)(implicit session: DBSession = AutoSession): Int = {
    val u = User.syntax("u")
    withSQL(
      select(sqls.count).from(User as u).where.eq(u.user_group, groupCode)
    ).map(_.int(1)).single().apply().getOrElse(0)
  }

  def countForms(groupCode: String)(implicit session: DBSession = AutoSession): Int = {
    val f = Form.syntax("f")
    withSQL(
      select(sqls.count).from(Form as f).where.eq(f.user_group, groupCode)
    ).map(_.int(1)).single().apply().getOrElse(0)
  }

  def countFormsByGroup()(implicit session: DBSession = AutoSession): Map[String, Int] = {
    val f = Form.syntax("f")
    withSQL(
      select(f.user_group, sqls.count)
        .from(Form as f)
        .groupBy(f.user_group)
    ).map(rs => (rs.stringOpt(1).getOrElse("").toLowerCase, rs.int(2))).list().apply()
      .groupMapReduce(_._1)(_._2)(_ + _)
  }
}
