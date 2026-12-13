package net.macolabo.sform2.domain.services.Form.render

import net.macolabo.sform2.domain.utils.forms.{FormColType_Checkbox, FormColType_Combo, FormColType_DisplayText, FormColType_Hidden, FormColType_Radio, FormColType_Text, FormColType_TextArea}

/**
 * HTML 生成に必要なフォーム項目の情報
 *
 * @param name 項目名
 * @param col_id 項目ID
 * @param col_type 項目種別
 * @param default_value デフォルト値（hidden の値 / 表示テキストの本文）
 * @param selects 選択肢（表示順に並べておくこと）
 */
case class RenderCol(
  name: String,
  col_id: String,
  col_type: Int,
  default_value: Option[String],
  selects: Seq[RenderSelect]
)

/**
 * HTML 生成に必要な選択肢の情報
 */
case class RenderSelect(
  select_name: String,
  select_value: String,
  is_default: Boolean
)

/**
 * レシーバに返すフォーム画面（入力・確認・完了）の HTML を生成する。
 * DB にはアクセスしない。formApi（FormExecuteService）と adminApi のプレビューで共用するので、
 * 出力を変えると実際のフォーム画面も変わる点に注意。
 */
object FormHtmlRenderer {

  /**
   * 入力画面
   *
   * @param header 画面上部の文言（HTML）
   * @param cols フォーム項目（表示順）
   * @param postedValues 項目ID → 入力済みの値（戻る・エラー時の再表示用）
   * @param validateResult 項目ID → エラーメッセージ
   */
  def inputForm(header: Option[String], cols: Seq[RenderCol], postedValues: Map[String, String], validateResult: Map[String, String]): String = {
    val form_cols = cols.map(col => inputCol(col, postedValues.getOrElse(col.col_id, ""), validateResult)).mkString
    s"""
       |<div class="sform-form-wrapper">
       |  <div class="sform-header">
       |    ${header.getOrElse("")}
       |  </div>
       |  <div class="sform-body">$form_cols
       |  </div>
       |  <div class="sform_button_div">
       |    <button type="button" id="sform_button_cancel">キャンセル</button>
       |    <button type="button" id="sform_button_confirm">次へ</button>
       |  </div>
       |</div>""".stripMargin
  }

  /**
   * 確認画面
   *
   * @param header 画面上部の文言（HTML）
   * @param cols フォーム項目（表示順）
   * @param postedValues 項目ID → 入力された値。None の場合は項目を出力しない
   * @param cacheId バリデート結果のキャッシュID
   */
  def confirmForm(header: Option[String], cols: Seq[RenderCol], postedValues: Option[Map[String, String]], cacheId: Option[String]): String = {
    val formCols = postedValues.map(values => cols.map(col => confirmCol(col, values.getOrElse(col.col_id, ""))).mkString).getOrElse("")
    s"""
       |<div class="sform-form-wrapper">
       |  <div class="sform-header">
       |    ${header.getOrElse("")}
       |  </div>
       |  <div class="sform-body">$formCols
       |  </div>
       |  <div class="sform_button_div">
       |    <button type="button" id="sform_button_back">戻る</button>
       |    <button type="button" id="sform_button_submit">送信</button>
       |    <input type="hidden" id="sform_cache_id" value="${esc(cacheId.getOrElse(""))}">
       |  </div>
       |</div>""".stripMargin
  }

  /**
   * 完了画面
   *
   * @param text 表示する文言（HTML）
   * @param completeUrl 完了ボタン押下後に開くURL
   */
  def completeForm(text: Option[String], completeUrl: String): String = {
    s"""
       |<div class="sform-form-wrapper">
       |  <div class="sform-header">
       |    ${text.getOrElse("")}
       |  </div>
       |  <div class="sform_button_div">
       |    <button type="button" id="sform_button_finish">完了</button>
       |    <input type="hidden" id="complete_url" value="$completeUrl">
       |  </div>
       |</div>""".stripMargin
  }

  private def inputCol(formCol: RenderCol, posted_value: String, validate_result: Map[String, String]): String = {
    formCol.col_type match {
      case t if t == FormColType_Text.col_type =>
        s"""
           |    <div class="sform-col">
           |      <div class="sform-col-name">${formCol.name}</div>
           |        <div class="sform-col-input">
           |          <input class="sform-col-form-text" type="text" id="${formCol.col_id}" name="${formCol.col_id}" value="${esc(posted_value)}">
           |          <div class="sform-col-input-error">
           |            ${validate_result.getOrElse(formCol.col_id, "")}
           |          </div>
           |       </div>
           |    </div>""".stripMargin
      case t if t == FormColType_Combo.col_type =>
        val options = comboOptions(formCol, posted_value)
        s"""
           |    <div class="sform-col">
           |      <div class="sform-col-name">${formCol.name}</div>
           |        <div class="sform-col-input">
           |          <select class="sform-col-form-text" name="${formCol.col_id}" id="${formCol.col_id}">
           |            $options
           |          </select>
           |          <div class="sform-col-input-error">
           |            ${validate_result.getOrElse(formCol.col_id, "")}
           |          </div>
           |       </div>
           |    </div>""".stripMargin
      case t if t == FormColType_Checkbox.col_type =>
        val options = checkboxOptions(formCol, posted_value)
        s"""
           |    <div class="sform-col">
           |      <div class="sform-col-name">${formCol.name}</div>
           |        <div class="sform-col-input">
           |          <div class="sform-col-form-checkbox" id="${formCol.col_id}">
           |            $options
           |          </div>
           |          <div class="sform-col-input-error">
           |            ${validate_result.getOrElse(formCol.col_id, "")}
           |          </div>
           |       </div>
           |    </div>""".stripMargin
      case t if t == FormColType_Radio.col_type =>
        val options = radioOptions(formCol, posted_value)
        s"""
           |    <div class="sform-col">
           |      <div class="sform-col-name">${formCol.name}</div>
           |        <div class="sform-col-input">
           |          <div class="sform-col-form-radio" id="${formCol.col_id}">
           |            $options
           |          </div>
           |          <div class="sform-col-input-error">
           |            ${validate_result.getOrElse(formCol.col_id, "")}
           |          </div>
           |       </div>
           |    </div>""".stripMargin
      case t if t == FormColType_TextArea.col_type =>
        s"""
           |    <div class="sform-col">
           |      <div class="sform-col-name">${formCol.name}</div>
           |        <div class="sform-col-input">
           |          <textarea class="sform-col-form-text" name="${formCol.col_id}" id="${formCol.col_id}">${esc(posted_value)}</textarea>
           |          <div class="sform-col-input-error">
           |            ${validate_result.getOrElse(formCol.col_id, "")}
           |          </div>
           |       </div>
           |    </div>""".stripMargin
      case t if t == FormColType_Hidden.col_type =>
        s"""
           |    <div class="sform-col-hidden">
           |      <input type="hidden" id="${formCol.col_id}" name="${formCol.col_id}" value="${formCol.default_value.getOrElse("")}">
           |    </div>""".stripMargin
      case t if t == FormColType_DisplayText.col_type =>
        s"""
           |    <div class="sform-col-display-text">
           |      ${formCol.default_value.getOrElse("")}
           |    </div>""".stripMargin
    }
  }

  private def confirmCol(formColData: RenderCol, postValue: String): String = {
    formColData.col_type match {
      case t if t == FormColType_Text.col_type =>
        s"""
           |    <div class="sform-col">
           |      <div class="sform-col-name">${formColData.name}</div>
           |      <div class="sform-col-form"><span id="${formColData.col_id}">${esc(postValue)}</span></div>
           |    </div>""".stripMargin
      case t if t == FormColType_Combo.col_type || t == FormColType_Checkbox.col_type || t == FormColType_Radio.col_type =>
        val values = postValue.split(",").flatMap(v => formColData.selects.find(d => d.select_value.equals(v)).map(d => d.select_name)).mkString(",")
        s"""
           |    <div class="sform-col">
           |      <div class="sform-col-name">${formColData.name}</div>
           |      <div class="sform-col-form"><span id="${formColData.col_id}">$values</span></div>
           |    </div>""".stripMargin
      case t if t == FormColType_TextArea.col_type =>
        // 複数行の入力を確認画面でも改行して表示する（エスケープした後に改行だけ <br> にする）
        val lines = postValue.split("\r\n|\r|\n", -1).map(esc).mkString("<br>")
        s"""
           |    <div class="sform-col">
           |      <div class="sform-col-name">${formColData.name}</div>
           |      <div class="sform-col-form"><span id="${formColData.col_id}">$lines</span></div>
           |    </div>""".stripMargin
      case t if t == FormColType_Hidden.col_type =>
        s"""
           |    <div class="sform-col-none">
           |      <div class="sform-col-name-none"></div>
           |      <div class="sform-col-form"></div>
           |    </div>""".stripMargin
      case t if t == FormColType_DisplayText.col_type =>
        s"""
           |    <div class="sform-col-disptext">
           |      <div class="sform-col-name-none"></div>
           |      <div class="sform-col-form">${formColData.default_value.getOrElse("")}</div>
           |    </div>""".stripMargin
    }
  }

  /**
   * 利用者の入力値など、信頼できない文字列を HTML の本文・属性値に埋め込むためにエスケープする。
   * 管理者が設定する文言（ヘッダ・表示テキスト等）は HTML を書ける仕様なので対象外。
   */
  private[Form] def esc(s: String): String = {
    val sb = new StringBuilder(s.length)
    s.foreach {
      case '&' => sb.append("&amp;")
      case '<' => sb.append("&lt;")
      case '>' => sb.append("&gt;")
      case '"' => sb.append("&quot;")
      case '\'' => sb.append("&#39;")
      case c => sb.append(c)
    }
    sb.toString
  }

  private def isSelected(select: RenderSelect, posted_value: String): Boolean = {
    val defaultValue = (posted_value, select.is_default) match {
      case v if v._1.isEmpty && v._2 => select.select_value
      case v if v._1.nonEmpty => v._1
      case _ => ""
    }
    defaultValue.nonEmpty && defaultValue.equals(select.select_value)
  }

  private def comboOptions(formCol: RenderCol, posted_value: String): String = {
    formCol.selects.map(select => {
      val selected = if (isSelected(select, posted_value)) "selected" else ""
      s"""
         |<option value="${select.select_value}" name="${formCol.col_id}" $selected>${select.select_name}</option>
         |""".stripMargin
    }).mkString
  }

  private def checkboxOptions(formCol: RenderCol, posted_value: String): String = {
    formCol.selects.map(select => {
      val selected = if (isSelected(select, posted_value)) "checked" else ""
      s"""
         |<input type="checkbox" name="sel_${formCol.col_id}" value="${select.select_value}" $selected>${select.select_name}
         |""".stripMargin
    }).mkString
  }

  private def radioOptions(formCol: RenderCol, posted_value: String): String = {
    formCol.selects.map(select => {
      val selected = if (isSelected(select, posted_value)) "checked" else ""
      s"""
         |<input type="radio" name="sel_${formCol.col_id}" value="${select.select_value}" $selected>${select.select_name}
         |""".stripMargin
    }).mkString
  }
}
