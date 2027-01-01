package net.macolabo.sform2.domain.services.Form

import org.apache.pekko.actor.ActorRef
import com.google.inject.Inject
import net.macolabo.sform2.domain.models.daos.{FormColDAO, FormColSelectDAO, FormColValidationDAO, FormDAO, PostdataDAO}
import net.macolabo.sform2.domain.models.entity.form.{Form, FormCol}
import net.macolabo.sform2.domain.services.Form.render.{FormHtmlRenderer, RenderCol, RenderSelect}
import net.macolabo.sform2.domain.utils.forms.{FormColType_Checkbox, FormColType_Combo, FormColType_Radio}
import net.macolabo.sform2.domain.services.Form.load.FormLoadRequest
import net.macolabo.sform2.domain.services.Form.post.FormPostRequest
import net.macolabo.sform2.domain.services.Form.validate.FormValidateResultResponse
import net.macolabo.sform2.domain.services.Transfer.TransferReceiver.NewTaskRequest
import play.api.cache.SyncCacheApi
import play.api.libs.json.JsValue
import scalikejdbc.DB

import javax.inject.Named

class FormExecuteService @Inject()(
  cache:  SyncCacheApi,
  formDAO: FormDAO,
  formColDAO: FormColDAO,
  formColSelectDAO: FormColSelectDAO,
  formColValidationDAO: FormColValidationDAO,
  postdataDAO: PostdataDAO,
  @Named("actor_transfer_receiver") transferReceiver: ActorRef
)
{
  /**
   * load：以下のようなHTMLを生成して返す
   * <div class="sform-form-wrapper">
   *   <div class="sform-header">
   *     ヘッダー文字列
   *   </div>
   *   <div class="sform-col">
   *
   *     <!-- 通常の入力要素を出力の場合-->
   *     <div class="sform-col-name">項目名</div>
   *     <div class="sform-col-input">
   *       <input type="text" name="hoge">
   *       <div class="sform-col-input-error" id="sform-col-error-hoge">エラーメッセージ</div>
   *     </div>
   *
   *     <!-- 表示テキストを出力の場合 -->
   *     <div class="sform-col-display-text">表示文字列</div>
   *
   *     <!-- hidden項目を出力の場合 -->
   *     <div class="sform-col-hidden">
   *       <input type="hidden" value="hogehoge">
   *     </div>
   *
   *   </div>
   *   <div class="sform-footer">
   *     ボタンとか
   *   </div>
   * </div>
   *
   * フォームはレシーバの JWT のグループに属するものだけを扱い、それ以外は見つからない（None）扱いにする（validate / confirm / complete も同じ）。
   *
   * @param load_request リクエスト
   * @param host ホスト
   * @param userGroup レシーバの JWT のグループ
   */
  def load(load_request: JsValue, host: String, userGroup: String): Option[String] = {
    DB.localTx(implicit session => {
      load_request.validate[FormLoadRequest].map(request => {
        formDAO.findByHashedId(userGroup, request.hashed_form_id).map(formdata => {
          // form.getForm(request.hashed_form_id).map(formdata => {
          createInputForm(formdata, FormExecuteService.validCacheId(request.cache_id), Map.empty[String, String])
        })
      }).getOrElse(None)
    })
  }

  /**
   * バリデート
   * @param post_request リクエスト
   * @param host ホスト名
   * @param userGroup レシーバの JWT のグループ
   */
  def validate(post_request: JsValue, host: String, userGroup: String): Option[FormValidateResultResponse] = {
    DB.localTx(implicit session => {
      post_request.validate[FormPostRequest].map(request => {
        formDAO.findByHashedId(userGroup, request.hashed_form_id).map(formdata => {
          val validateResult = formColDAO.getList(formdata.id).flatMap(formCol => validateCols(formCol, request.postdata)).filter(c => c._2.nonEmpty).toMap
          val cache_id = setValidateCache(request, validateResult)
          FormValidateResultResponse(cache_id, validateResult)
        })
      }).getOrElse(None)
    })
  }

  /**
   * 確認画面HTML取得
   *
   * 表示するのはリクエストの postdata ではなく、validate でキャッシュした（入力チェック済みで complete が保存する）送信データ。
   * キャッシュが無い（validate を経ていない、別フォームのキャッシュ ID、保存済みで消えた等）場合は確認画面を出さず、空の入力画面を返す。
   */
  def confirm(post_request: JsValue, host: String, userGroup: String): Option[String] = {
    DB.localTx(implicit session => {
      post_request.validate[FormPostRequest].map(request => {
        formDAO.findByHashedId(userGroup, request.hashed_form_id).map(formdata => {
          val cacheId = FormExecuteService.validCacheId(request.cache_id)
          cachedPostRequest(cacheId, request.hashed_form_id).flatMap(_.postdata) match {
            case Some(postdata) => createConfirmForm(formdata, postdata, cacheId)
            case None => createInputForm(formdata, None, Map.empty[String, String])
          }
        })
      }).getOrElse(None)
    })
  }

  /**
   * フォームデータ送信＆完了画面HTML取得
   */
  def complete(post_request: JsValue, host: String, userGroup: String): Option[String] = {
    DB.localTx(implicit session => {
      post_request.validate[FormPostRequest].map(request => {
        formDAO.findByHashedId(userGroup, request.hashed_form_id).map(formdata => {
          FormExecuteService.validCacheId(request.cache_id).flatMap(cid => {
            cachedPostRequest(Some(cid), request.hashed_form_id).flatMap(formPostRequest => {
              formPostRequest.postdata.map(postdata => {
                // データ保存
                val postdataId = postdataDAO.save(request.hashed_form_id, formdata.user_group, postdata.toString())
                // 同じキャッシュIDで再送されても二重に保存しないよう、保存したら消す
                cache.remove(cid)
                // Transfer実行
                // TODO 修正必要
                // transferReceiver ! NewTaskRequest(postdata, postdataId, request.hashed_form_id)
                // 完了画面の出力
                createCompleteForm(formdata)
              })
            })
          })
        })
      }).getOrElse(None).flatten
    })
  }

  def setValidateCache(request: FormPostRequest, validateResult: Map[String,String]): Option[String] = {
    if(validateResult.isEmpty) {
      val id = java.util.UUID.randomUUID.toString
      cache.set(id, request)
      Some(id)
    } else None
  }

  /**
   * 各フォーム項目のバリデート実行
   * @param formColData フォーム項目データ
   * @param postdata 送信データ
   * @return フォーム項目IDとエラーメッセージのMap
   */
  def validateCols(formColData: FormCol, postdata: Option[JsValue]) :Map[String,String] = {
    DB.localTx(implicit session => {
      val errorMessage = postdata.flatMap(post => {
        val postValue = post \ formColData.col_id
        formColValidationDAO.get(formColData.user_group, formColData.form_id, formColData.id).map(validation => {
          val postValueString = postValue.validate[String].getOrElse("")
          val postvalueStringLength = postValueString.length
          val postvalueInt = optToInt(postValueString)
          List(
            if (validation.required && (!postValue.isDefined || postValue.isEmpty || postValueString.isBlank)) s"${formColData.name}は入力必須項目です" else "",
            lengthCheck(formColData.name, validation.min_length, validation.max_length, postvalueStringLength),
            rangeCheck(formColData.name, validation.min_value, validation.max_value, postvalueInt)
         ).filter(msg => msg.nonEmpty).mkString("<br>")
        })
      }).getOrElse("")
      Map(formColData.col_id -> errorMessage)
    })
  }

  /**
   * 数値範囲チェック
   */
  def rangeCheck(colName: String, minValue: Option[Int], maxValue: Option[Int], postValue: Option[Int]): String = {
    postValue.map(pv => {
      (minValue, maxValue) match {
        case (Some(x), Some(y)) => if(pv > y || pv < x) s"${colName}は${x}以上${y}以下でなければなりません" else ""
        case (Some(x), None) => if(pv < x) s"${colName}は${x}以上でなければなりません" else ""
        case (None, Some(y)) => if(pv > y) s"${colName}は${y}以下でなければなりません" else ""
        case _ => ""
      }
    }).getOrElse(if(minValue.nonEmpty || maxValue.nonEmpty) s"${colName}は数値でなければなりません" else "")

  }

  /**
   * 文字長範囲チェック
   */
  def lengthCheck(colName: String, minLength: Option[Int], maxLength: Option[Int], postValueLength: Int): String = {
    (minLength, maxLength) match {
      case (Some(x), Some(y)) => if(postValueLength > y || postValueLength < x) s"${colName}は${x}文字以上${y}文字以下でなければなりません" else ""
      case (Some(x), None) => if(postValueLength < x) s"${colName}は${x}文字以上でなければなりません" else ""
      case (None, Some(y)) => if(postValueLength > y) s"${colName}は${y}文字以下でなければなりません" else ""
      case _ => ""
    }
  }

  /**
   * 入力フォーム作成
   */
  def createInputForm(formdata: Form, cache_id: Option[String], validate_result: Map[String,String]): String = {
    val form_post_request = cachedPostRequest(cache_id, formdata.hashed_id)
    val cols = loadRenderCols(formdata.id)
    val postedValues = form_post_request.flatMap(_.postdata).map(postdata => toPostedValues(cols, postdata)).getOrElse(Map.empty[String, String])
    FormHtmlRenderer.inputForm(formdata.input_header, cols, postedValues, validate_result)
  }

  /**
   * バリデート済みとしてキャッシュした送信データを取得する。
   * 別のフォームでバリデートしたデータを使わせない（入力チェックの回避になる）よう、フォームが一致するものだけ返す。
   */
  private def cachedPostRequest(cacheId: Option[String], hashedFormId: String): Option[FormPostRequest] =
    cacheId.flatMap(cid => cache.get[FormPostRequest](cid)).filter(_.hashed_form_id == hashedFormId)

  /**
   * 確認画面作成
   */
  def createConfirmForm(formData: Form, postData: JsValue, cacheId: Option[String]): String = {
    val cols = loadRenderCols(formData.id)
    FormHtmlRenderer.confirmForm(formData.confirm_header, cols, Some(toPostedValues(cols, postData)), cacheId)
  }

  /**
   * 完了画面作成
   */
  def createCompleteForm(formdata: Form): String =
    FormHtmlRenderer.completeForm(formdata.complete_text, formdata.complete_url)

  /**
   * HTML 生成用のフォーム項目（選択肢付き）を DB から取得する
   */
  private def loadRenderCols(form_id: BigInt): List[RenderCol] = {
    DB.localTx(implicit session => {
      formColDAO.getList(form_id).map(formCol => {
        val selects =
          if (FormExecuteService.SELECT_COL_TYPES.contains(formCol.col_type))
            formColSelectDAO.getList(form_id, formCol.id).map(s => RenderSelect(s.select_name, s.select_value, s.is_default))
          else Nil
        RenderCol(formCol.name, formCol.col_id, formCol.col_type, formCol.default_value, selects)
      })
    })
  }

  private def toPostedValues(cols: Seq[RenderCol], postdata: JsValue): Map[String, String] =
    cols.flatMap(col => getPostedValue(col.col_id, postdata).map(col.col_id -> _)).toMap

  def getPostedValue(col_id: String, postdata: JsValue): Option[String] =  (postdata \ col_id).asOpt[String]

  def createErrorForm(): String = {
    s"""
       |<div class="sform-form-wrapper">
       |  <div class="sform-header">
       |    登録時にエラーが発生しました。繰り返しエラーが発生する場合は管理者にお問い合わせください。
       |  </div>
       |  <div class="sform-body">
       |  </div>
       |</div>""".stripMargin
  }

  def optToInt(s:String): Option[Int] = {
    try{
      Some(s.toInt)
    } catch {
      case e: NumberFormatException => None
    }
  }
}

object FormExecuteService {
  /** 選択肢を持つ項目種別 */
  private val SELECT_COL_TYPES: Set[Int] = Set(FormColType_Combo, FormColType_Checkbox, FormColType_Radio).map(_.col_type)

  private val CACHE_ID_PATTERN = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$".r

  /**
   * キャッシュIDは setValidateCache が発行する UUID のみ受け付ける。
   * レシーバから任意の文字列が渡されうるので、それ以外は無いものとして扱う。
   */
  def validCacheId(cacheId: Option[String]): Option[String] =
    cacheId.filter(id => CACHE_ID_PATTERN.matches(id))
}
