package net.macolabo.sform2.domain.models.daos

import net.macolabo.sform2.domain.models.entity.Postdata
import net.macolabo.sform2.domain.models.entity.form.Form
import net.macolabo.sform2.domain.models.entity.transfer.TransferDetailLog
import scalikejdbc._

import java.time.ZonedDateTime

class PostdataDAOImpl extends PostdataDAO {
  def getPostdataByFormHashedId(form_hashed_id: String, transfer_type_id: Int)(implicit session: DBSession): List[Postdata] = {
    withSQL {
      val pd = Postdata.syntax("pd")
      val tdl = TransferDetailLog.syntax("tdl")
      select(
        pd.postdata_id,
        pd.form_hashed_id,
        pd.postdata,
        pd.user_group,
        pd.created_user,
        pd.created,
        pd.modified_user,
        pd.modified
      )
        .from(Postdata as pd)
        .leftJoin(TransferDetailLog as tdl)
        .on(pd.postdata_id, tdl.postdata_id)
        .where
        .eq(pd.form_hashed_id, form_hashed_id)
        .and
        .eq(tdl.transfer_type_id, transfer_type_id)
    }.map(rs => Postdata(rs)).list().apply()
  }

  def getPostdata(form_hashed_id: String)(implicit session: DBSession): List[Postdata] = {
    withSQL {
      val pd = Postdata.syntax("pd")
      select(
        pd.postdata_id,
        pd.form_hashed_id,
        pd.postdata,
        pd.user_group,
        pd.created_user,
        pd.created,
        pd.modified_user,
        pd.modified
      )
        .from(Postdata as pd)
        .where
        .eq(pd.form_hashed_id, form_hashed_id)
    }.map(rs => Postdata(rs)).list().apply()
  }

  def listByForm(userGroup: String, hashedFormId: String, limit: Int, offset: Int)(implicit session: DBSession): List[Postdata] = {
    withSQL {
      val pd = Postdata.syntax("pd")
      val f = Form.syntax("f")
      select(
        pd.postdata_id,
        pd.form_hashed_id,
        pd.postdata,
        pd.user_group,
        pd.created_user,
        pd.created,
        pd.modified_user,
        pd.modified
      )
        .from(Postdata as pd)
        .innerJoin(Form as f)
        .on(pd.form_hashed_id, f.hashed_id)
        .where
        .eq(f.hashed_id, hashedFormId)
        .and
        .eq(f.user_group, userGroup)
        .orderBy(pd.created.desc, pd.postdata_id.desc)
        .limit(limit)
        .offset(offset)
    }.map(rs => Postdata(rs)).list().apply()
  }

  def countByForm(userGroup: String, hashedFormId: String)(implicit session: DBSession): Int = {
    withSQL {
      val pd = Postdata.syntax("pd")
      val f = Form.syntax("f")
      select(sqls.count)
        .from(Postdata as pd)
        .innerJoin(Form as f)
        .on(pd.form_hashed_id, f.hashed_id)
        .where
        .eq(f.hashed_id, hashedFormId)
        .and
        .eq(f.user_group, userGroup)
    }.map(_.int(1)).single().apply().getOrElse(0)
  }

  /**
   * フォーム送信データ保存
   * @param form_id フォームハッシュID
   * @param user_group フォームのユーザーグループ
   * @param postdata Ajaxからの送信データをJSON文字列にしたもの
   * @return
   */
  def save(form_id: String, user_group: String, postdata: String)(implicit session: DBSession): Long = {
    val now = ZonedDateTime.now()
    withSQL {
      val p = Postdata.column
      insertInto(Postdata).namedValues(
        p.form_hashed_id -> form_id,
        p.postdata -> postdata,
        p.user_group -> user_group,
        p.created -> now,
        p.modified -> now
      )
    }.updateAndReturnGeneratedKey().apply()
  }

}
