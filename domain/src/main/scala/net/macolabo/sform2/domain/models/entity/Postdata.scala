package net.macolabo.sform2.domain.models.entity

import play.api.libs.json.{JsNull, JsValue, Json}
import scalikejdbc._

import java.time.ZonedDateTime

case class Postdata(
                     postdata_id: Int,
                     form_hashed_id: String,
                     postdata: JsValue,
                     user_group: String,
                     created_user: String,
                     created: ZonedDateTime,
                     modified_user: String,
                     modified: ZonedDateTime
                   )

object Postdata extends SQLSyntaxSupport[Postdata] {
  override val tableName = "d_postdata"
  def apply(rs: WrappedResultSet): Postdata = {
    Postdata(
      rs.int("postdata_id"),
      rs.string("form_hashed_id"),
      // postdata カラムは NULL 可なので、NULL は JsNull にする（Json.parse(null) は例外になる）
      rs.stringOpt("postdata").map(Json.parse).getOrElse(JsNull),
      rs.string("user_group"),
      rs.string("created_user"),
      rs.dateTime("created"),
      rs.string("modified_user"),
      rs.dateTime("modified")
    )
  }
}
