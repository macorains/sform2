package net.macolabo.sform2.domain.services.FormPostData.list

import com.google.inject.Inject
import net.macolabo.sform2.domain.models.daos.{FormColDAO, FormColSelectDAO, FormDAO, PostdataDAO}
import net.macolabo.sform2.domain.models.entity.Postdata
import net.macolabo.sform2.domain.models.entity.form.FormCol
import net.macolabo.sform2.domain.utils.forms.{FormColType_Checkbox, FormColType_Combo, FormColType_DisplayText, FormColType_Radio}
import play.api.libs.json.{JsArray, JsNull, JsObject, JsString, JsValue, Json}
import scalikejdbc.{DB, DBSession}

import java.time.format.DateTimeFormatter

/**
 * 管理画面の送信データ一覧
 */
class FormPostDataListService @Inject()(
  formDAO: FormDAO,
  formColDAO: FormColDAO,
  formColSelectDAO: FormColSelectDAO,
  postdataDAO: PostdataDAO
) {
  import FormPostDataListService._

  /**
   * @param userGroup ログイン中のユーザーのグループ
   * @return フォームが無い（別グループを含む）場合は None
   */
  def list(userGroup: String, request: FormPostDataListRequest): Option[FormPostDataListResponse] = {
    val perPage = if (request.per_page < 1) DefaultPerPage else request.per_page.min(MaxPerPage)
    // offset（(page - 1) * perPage）が Int を超えないようにする
    val page = request.page.max(1).min(Int.MaxValue / perPage)

    DB.readOnly(implicit session => {
      formDAO.findByHashedId(userGroup, request.hashed_form_id).map(form => {
        val formCols = formColDAO.getList(form.id).sortBy(_.col_index)
        val inputCols = formCols.filterNot(c => NonInputColTypes.contains(c.col_type))
        val currentCols = inputCols.map(c => FormPostDataCol(c.col_id, c.name, deleted = false))
        // 選択肢のある項目は、確認画面と同じく送信された値（select_value）を選択肢名で表示する
        val selectNames = selectNameMaps(form.id, inputCols)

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
          postdata.map(p => toRow(p, colIds, selectNames)),
          total,
          page,
          perPage
        )
      })
    })
  }

  /** 選択肢のある項目ごとの select_value → select_name */
  private def selectNameMaps(formId: BigInt, cols: List[FormCol])(implicit session: DBSession): Map[String, Map[String, String]] =
    cols.filter(c => SelectColTypes.contains(c.col_type)).map(c =>
      c.col_id -> formColSelectDAO.getList(formId, c.id).map(s => s.select_value -> s.select_name).toMap
    ).toMap

  private def toRow(postdata: Postdata, colIds: Set[String], selectNames: Map[String, Map[String, String]]): FormPostDataRow = {
    val values = postdata.postdata match {
      case obj: JsObject =>
        obj.fields.collect { case (k, v) if colIds.contains(k) =>
          toText(v).map(text => k -> selectNames.get(k).map(names => toSelectNames(text, names)).getOrElse(text))
        }.flatten.toMap
      case _ => Map.empty[String, String]
    }
    FormPostDataRow(postdata.postdata_id, Option(postdata.created).map(_.format(CreatedFormat)), values)
  }
}

object FormPostDataListService {
  val DefaultPerPage = 50
  val MaxPerPage = 200

  /** 入力値を持たない項目種別 */
  private val NonInputColTypes = Set(FormColType_DisplayText.col_type)

  /** 送信値が選択肢の値（複数はカンマ区切り）になる項目種別 */
  private val SelectColTypes = Set(FormColType_Combo.col_type, FormColType_Checkbox.col_type, FormColType_Radio.col_type)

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

  /** カンマ区切りの選択肢の値を選択肢名にする。削除された選択肢の値はそのまま残す */
  private def toSelectNames(text: String, names: Map[String, String]): String =
    if (text.isEmpty) text
    else text.split(",", -1).map(v => names.getOrElse(v, v)).mkString(",")
}
