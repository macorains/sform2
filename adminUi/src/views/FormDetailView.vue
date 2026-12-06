<template>
  <main>
    <HeaderMenu/>
    <BBreadcrumb>
      <BBreadcrumbItem href="/form">フォーム</BBreadcrumbItem>
      <BBreadcrumbItem active>{{ form.name }}</BBreadcrumbItem>
    </BBreadcrumb>
    <BCard no-body>
      <!-- ColumnList / TransferTaskList は ref 経由で load() するため lazy にしないこと -->
      <BTabs card class="form-detail-tabs" v-model="activeTabIndex">
        <BTab>
          <template #title>
            <i class="bi bi-gear me-1" aria-hidden="true"></i>メイン
            <i v-if="tabInvalid.main" class="bi bi-exclamation-circle-fill text-danger ms-1" title="入力エラーがあります"></i>
          </template>
          <BFormGroup
              id="formStatusGroup"
              label-for="formStatus"
              label="ステータス"
              label-cols="3"
          >
            <BFormRadioGroup
                id="formStatus"
                v-model.number="form.status"
                type="number"
                name="status"
                :options="formStatusOptions"
            />
          </BFormGroup>
          <BFormGroup
              id="formNameGroup"
              label-for="formName"
              label="フォーム名"
              label-cols="3"
          >
            <BFormInput
                id="formName"
                v-model="form.name"
                type="text"
                :state="formDataNameState"
                required
            />
            <BFormInvalidFeedback>入力してください。</BFormInvalidFeedback>
          </BFormGroup>
          <BFormGroup
              id="formTitleGroup"
              label-for="formTitle"
              label="画面に表示するフォームのタイトル"
              label-cols="3"
          >
            <BFormInput
                id="formTitle"
                v-model="form.title"
                type="text"
                :state="formDataTitleState"
                required
            />
            <BFormInvalidFeedback>入力してください。</BFormInvalidFeedback>
          </BFormGroup>
          <BFormGroup
              id="formStopTextGroup"
              label-for="formStopText"
              label="フォーム休止時に表示する文言"
              label-cols="3"
          >
            <BFormTextarea
                id="formStopText"
                v-model="form.close_text"
                :rows="3"
                :max-rows="10"
                :state="formDataCloseTextState"
                required
            />
            <BFormInvalidFeedback>入力してください。</BFormInvalidFeedback>
          </BFormGroup>
        </BTab>

        <BTab>
          <template #title>
            <i class="bi bi-list-ul me-1" aria-hidden="true"></i>フォーム項目
          </template>
          <ColumnList ref="columnListRef" @update-column="updateColumn"/>
        </BTab>

        <BTab>
          <template #title>
            <i class="bi bi-pencil-square me-1" aria-hidden="true"></i>入力画面
            <i v-if="tabInvalid.input" class="bi bi-exclamation-circle-fill text-danger ms-1" title="入力エラーがあります"></i>
          </template>
          <div class="d-flex justify-content-end mb-3">
            <FormPreviewButton :form="form" screen="input"/>
          </div>
          <BFormGroup
              id="formInputHeaderGroup"
              label-for="formInputHeader"
              label="入力画面上部の文言"
              label-cols="3"
          >
            <BFormTextarea
                id="formInputHeader"
                v-model="form.input_header"
                :rows="3"
                :max-rows="10"
                :state="formDataInputHeaderState"
                required
            />
            <BFormInvalidFeedback>入力してください。</BFormInvalidFeedback>
          </BFormGroup>
          <BFormGroup
              id="urlAfterCancelGroup"
              label-for="urlAfterCancel"
              label="キャンセル時に開くページのURL"
              label-cols="3"
          >
            <BFormInput
                id="urlAfterCancel"
                v-model="form.cancel_url"
                type="text"
                :state="formDataCancelUrlState"
                required
            />
            <BFormInvalidFeedback>{{ cancelUrlError }}</BFormInvalidFeedback>
          </BFormGroup>
        </BTab>

        <BTab>
          <template #title>
            <i class="bi bi-check2-square me-1" aria-hidden="true"></i>確認画面
            <i v-if="tabInvalid.confirm" class="bi bi-exclamation-circle-fill text-danger ms-1" title="入力エラーがあります"></i>
          </template>
          <div class="d-flex justify-content-end mb-3">
            <FormPreviewButton :form="form" screen="confirm"/>
          </div>
          <BFormGroup
              id="formConfirmHeaderGroup"
              label-for="formConfirmHeader"
              label="確認画面上部の文言"
              label-cols="3"
          >
            <BFormTextarea
                id="formConfirmHeader"
                v-model="form.confirm_header"
                :rows="3"
                :max-rows="10"
                :state="formDataConfirmHeaderState"
                required
            />
            <BFormInvalidFeedback>入力してください。</BFormInvalidFeedback>
          </BFormGroup>
        </BTab>

        <BTab>
          <template #title>
            <i class="bi bi-flag me-1" aria-hidden="true"></i>完了画面
            <i v-if="tabInvalid.complete" class="bi bi-exclamation-circle-fill text-danger ms-1" title="入力エラーがあります"></i>
          </template>
          <div class="d-flex justify-content-end mb-3">
            <FormPreviewButton :form="form" screen="complete"/>
          </div>
          <BFormGroup
              id="formCompleteTextGroup"
              label-for="formCompleteText"
              label="完了画面に表示する文言"
              label-cols="3"
          >
            <BFormTextarea
                id="formCompleteText"
                v-model="form.complete_text"
                :rows="3"
                :max-rows="10"
                :state="formDataCompleteTextState"
                required
            />
            <BFormInvalidFeedback>入力してください。</BFormInvalidFeedback>
          </BFormGroup>
          <BFormGroup
              id="urlAfterCompleteGroup"
              label-for="urlAfterComplete"
              label="完了後に開くページのURL"
              label-cols="3"
          >
            <BFormInput
                id="urlAfterComplete"
                v-model="form.complete_url"
                type="text"
                :state="formDataCompleteUrlState"
                required
            />
            <BFormInvalidFeedback>{{ completeUrlError }}</BFormInvalidFeedback>
          </BFormGroup>
        </BTab>

        <BTab>
          <template #title>
            <i class="bi bi-send me-1" aria-hidden="true"></i>転送タスク
          </template>
          <TransferTaskList ref="transferTaskListRef" @update-transfer-tasks="updateTransferTasks"/>
        </BTab>
      </BTabs>
    </BCard>

    <BButton
        class="mt-3"
        block
        @click="cancel"
    >
      <i class="bi bi-ban me-1"></i>キャンセル
    </BButton>
    <BButton
        class="mt-3 ms-3"
        block
        @click="saveForm"
        :disabled="okButtonDisabled"
    >
      <i class="bi bi-cloud-arrow-down me-1"></i>保存
    </BButton>
  </main>
</template>

<style>
.form-detail-tabs .nav-link.active {
  background-color: #007bff !important;
  color: white;
}
</style>

<script setup>
import {onBeforeMount, ref, computed, reactive, watch} from "vue"
import {useRoute, useRouter} from "vue-router"
import {
  BButton, BCard, BTabs, BTab, BFormGroup, BFormRadioGroup, BFormInput, BFormTextarea
} from 'bootstrap-vue-3'
import { useHttpRequest } from "@/composables/useHttpRequest.js"
import HeaderMenu from "@/components/HeaderMenu.vue"
import ColumnList from "@/components/form/ColumnList.vue"
import TransferTaskList from "@/components/form/TransferTaskList.vue"
import FormPreviewButton from "@/components/form/FormPreviewButton.vue"

const { requestGet, requestPost } = useHttpRequest()
const router = useRouter()
const route = useRoute()
const form = reactive({})
const formStatusOptions = [
  { text: '無効', value:0 },
  { text: '有効', value:1 },
  { text: '休止', value:2 }
]
const columnListRef = ref(null)
const transferTaskListRef = ref(null)

// タブ（URL の hash と同期し、リロード時も同じタブを開く）
const tabKeys = ['main', 'columns', 'input', 'confirm', 'complete', 'transfer']
const initialTabIndex = tabKeys.indexOf(route.hash.replace(/^#/, ''))
const activeTabIndex = ref(initialTabIndex >= 0 ? initialTabIndex : 0)
watch(activeTabIndex, index => {
  const hash = '#' + tabKeys[index]
  if (tabKeys[index] && route.hash !== hash) {
    router.replace({ hash })
  }
})

// ライフサイクルフック
onBeforeMount(async () => {
  requestGet(
      '/form/' + route.params.form_id,
      response => {
        const data = response.data
        Object.assign(form, {
          id: data.id,
          hashed_id: data.hashed_id,
          form_index: data.form_index,
          status: data.status,
          name: data.name,
          title: data.title,
          cancel_url: data.cancel_url,
          complete_url: data.complete_url,
          input_header: data.input_header,
          confirm_header: data.confirm_header,
          complete_text: data.complete_text,
          close_text: data.close_text,
          form_transfer_tasks: data.form_transfer_tasks ?? [],
          form_cols: data.form_cols ?? []
        })

        columnListRef.value.load(response.data.form_cols)
        transferTaskListRef.value.load(response.data)
      }
  )
})

// バリデーション
const isFilled = value => value?.trim() !== ''
const urlError = url => {
  if (url === '') return '入力してください。'
  if (!URL.canParse(url)) return 'URL形式で入力してください。'
  return ''
}

const formDataNameState = computed(() => isFilled(form.name))
const formDataTitleState = computed(() => isFilled(form.title))
const formDataInputHeaderState = computed(() => isFilled(form.input_header))
const formDataConfirmHeaderState = computed(() => isFilled(form.confirm_header))
const formDataCompleteTextState = computed(() => isFilled(form.complete_text))
const formDataCloseTextState = computed(() => isFilled(form.close_text))
const cancelUrlError = computed(() => urlError(form.cancel_url))
const completeUrlError = computed(() => urlError(form.complete_url))
const formDataCancelUrlState = computed(() => cancelUrlError.value === '')
const formDataCompleteUrlState = computed(() => completeUrlError.value === '')

// 非表示のタブにあるエラーにも気付けるよう、タブ名にマークを出す
const tabInvalid = computed(() => ({
  main: !(formDataNameState.value && formDataTitleState.value && formDataCloseTextState.value),
  input: !(formDataInputHeaderState.value && formDataCancelUrlState.value),
  confirm: !formDataConfirmHeaderState.value,
  complete: !(formDataCompleteTextState.value && formDataCompleteUrlState.value)
}))

const okButtonDisabled = computed(() => Object.values(tabInvalid.value).some(v => v))

const saveForm = () =>  {
  requestPost('/form', form, () => {
    router.push('/form')
  })
}

const cancel = () => {
  router.push('/form')
}

const updateColumn = (columnList) => {
  if (columnList) {
    form.form_cols = columnList
  }
}

const updateTransferTasks = (transferTasks) => {
  if (transferTasks) {
    form.form_transfer_tasks = transferTasks
  }
}
</script>
