package net.macolabo.sform2.domain.services.FormPostData.list

import com.google.inject.Inject
import net.macolabo.sform2.domain.models.daos.{FormColDAO, FormDAO, PostdataDAO}
import net.macolabo.sform2.domain.models.entity.Postdata
import play.api.libs.json.{JsArray, JsNull, JsObject, JsString, JsValue, Json}
import scalikejdbc.DB

import java.time.format.DateTimeFormatter

/**
 * 管理画面の送信データ一覧
 */
class FormPostDataListService @Inject()(
  formDAO: FormDAO,
  formColDAO: FormColDAO,
  postdataDAO: PostdataDAO
) {
  import FormPostDataListService._

  /**
   * @param userGroup ログイン中のユーザーのグループ
   * @return フォームが無い（別グループを含む）場合は None
   */
  def list(userGroup: String, request: FormPostDataListRequest): Option[FormPostDataListResponse] = {
    val page = request.page.max(1)
    val perPage = if (request.per_page < 1) DefaultPerPage else request.per_page.min(MaxPerPage)

    DB.readOnly(implicit session => {
      formDAO.findByHashedId(userGroup, request.hashed_form_id).map(form => {
        val formCols = formColDAO.getList(form.id).sortBy(_.col_index)
        val currentCols = formCols
          .filterNot(c => NonInputColTypes.contains(c.col_type))
          .map(c => FormPostDataCol(c.col_id, c.name, deleted = false))

        val total = postdataDAO.countByForm(userGroup, request.hashed_form_id)
        val postdata = postdataDAO.listByForm(userGroup, request.hashed_form_id, perPage, (page - 1) * perPage)

        // 削除済みの項目は、そのページの送信データに出てくるものだけを出現順に並べる
        val deletedCols =
          if (request.include_deleted) {
            val knownIds = formCols.map(_.col_id).toSet
            postdata.flatMap(p => keysOf(p.postdata)).distinct
              .filterNot(knownIds.contains)
              .map(id => FormPostDataCol(id, id, deleted = true))
          } else List.empty

        val cols = currentCols ++ deletedCols
        val colIds = cols.map(_.col_id).toSet

        FormPostDataListResponse(
          form.name,
          cols,
          postdata.map(p => toRow(p, colIds)),
          total,
          page,
          perPage
        )
      })
    })
  }

  private def toRow(postdata: Postdata, colIds: Set[String]): FormPostDataRow = {
    val values = postdata.postdata match {
      case obj: JsObject =>
        obj.fields.collect { case (k, v) if colIds.contains(k) => toText(v).map(k -> _) }.flatten.toMap
      case _ => Map.empty[String, String]
    }
    FormPostDataRow(postdata.postdata_id, Option(postdata.created).map(_.format(CreatedFormat)), values)
  }
}

object FormPostDataListService {
  val DefaultPerPage = 50
  val MaxPerPage = 200

  /** 入力値を持たない項目種別（7: 表示テキスト） */
  private val NonInputColTypes = Set(7)

  private val CreatedFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

  private def keysOf(json: JsValue): Seq[String] = json match {
    case obj: JsObject => obj.fields.map(_._1).toSeq
    case _ => Seq.empty
  }

  /** 送信データの値を表示用の文字列にする。null は値なし */
  private def toText(value: JsValue): Option[String] = value match {
    case JsNull => None
    case JsString(s) => Some(s)
    case JsArray(items) => Some(items.flatMap(toText).mkString(","))
    case obj: JsObject => Some(Json.stringify(obj))
    case other => Some(other.toString)
  }
}
