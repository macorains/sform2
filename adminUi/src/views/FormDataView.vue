<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import HeaderMenu from '../components/HeaderMenu.vue'
import { useHttpRequest, toMessage } from '@/composables/useHttpRequest.js'

// フォームから送信されたデータの一覧。
// ページ番号と「削除済みの項目も表示」は URL の query に持たせ、リロードやブラウザの戻るでも同じ表示にする。
const PER_PAGE = 50

const route = useRoute()
const router = useRouter()
const { requestGet, loading } = useHttpRequest()

const formName = ref('')
const cols = ref([])
const rows = ref([])
const total = ref(0)
const loaded = ref(false)
const errorMessage = ref('')

const formId = computed(() => route.params.form_id)
const page = computed(() => {
  const p = parseInt(route.query.page, 10)
  return Number.isInteger(p) && p > 0 ? p : 1
})
const includeDeleted = computed(() => route.query.include_deleted === 'true')

// 項目ID は利用者が付けた任意の文字列なので、BTable の field key には使わず列番号で引く
const fields = computed(() => [
  { key: 'created', label: '送信日時', tdClass: 'text-nowrap' },
  ...cols.value.map((col, i) => ({
    key: 'c' + i,
    label: col.deleted ? `${col.name}（削除済み）` : col.name,
    thClass: col.deleted ? 'text-secondary' : '',
    tdClass: 'form-data-value'
  }))
])
const items = computed(() => rows.value.map(row => {
  const item = { created: row.created ?? '' }
  // col_id が "constructor" 等でも Object.prototype のメンバーを拾わないよう、自身のキーだけを見る
  cols.value.forEach((col, i) => {
    item['c' + i] = Object.prototype.hasOwnProperty.call(row.values, col.col_id) ? row.values[col.col_id] : ''
  })
  return item
}))

// ページを素早く切り替えたときに、先に出したリクエストの応答で上書きしないよう最新のものだけ反映する
let latestRequest = 0

function load() {
  const requestNo = ++latestRequest
  errorMessage.value = ''
  const query = new URLSearchParams({
    page: String(page.value),
    per_page: String(PER_PAGE),
    include_deleted: String(includeDeleted.value)
  })
  requestGet(
    `/formpost/${encodeURIComponent(formId.value)}?${query}`,
    response => {
      if (requestNo !== latestRequest) return
      formName.value = response.data.form_name
      cols.value = response.data.cols
      rows.value = response.data.rows
      total.value = response.data.total
      loaded.value = true
    },
    error => {
      if (requestNo !== latestRequest) return
      formName.value = ''
      cols.value = []
      rows.value = []
      total.value = 0
      loaded.value = true
      errorMessage.value = toMessage(error)
    }
  )
}

function changeQuery(changes) {
  router.push({ query: { ...route.query, ...changes } })
}

const currentPage = computed({
  get: () => page.value,
  set: (p) => changeQuery({ page: String(p) })
})
const showDeleted = computed({
  get: () => includeDeleted.value,
  // 列が変わるので 1 ページ目に戻す
  set: (v) => changeQuery({ include_deleted: v ? 'true' : undefined, page: undefined })
})

// 別の画面へ遷移するときも、アンマウントより先に route の変更でこの watch が走るので、この画面のときだけ読み込む
watch([formId, page, includeDeleted], () => {
  if (route.name === 'form_data') load()
}, { immediate: true })
</script>

<template>
  <main>
    <HeaderMenu/>
    <BBreadcrumb>
      <BBreadcrumbItem :to="{ name: 'form' }">フォーム</BBreadcrumbItem>
      <BBreadcrumbItem :to="{ name: 'form_detail', params: { form_id: formId } }">{{ formName || formId }}</BBreadcrumbItem>
      <BBreadcrumbItem active>送信データ</BBreadcrumbItem>
    </BBreadcrumb>
    <div class="container-fluid px-4">
      <div class="d-flex flex-wrap align-items-center gap-3 mb-3">
        <h1 class="h3 mb-0">送信データ<span v-if="formName" class="ms-2 text-secondary fs-5">{{ formName }}</span></h1>
        <span v-if="loaded && !errorMessage" class="text-secondary small">全 {{ total }} 件</span>
        <BFormCheckbox v-model="showDeleted" switch class="ms-md-auto">削除済みの項目も表示</BFormCheckbox>
        <BButton variant="outline-secondary" size="sm" :to="{ name: 'form' }">
          <i class="bi bi-arrow-left"></i>
          一覧に戻る
        </BButton>
      </div>

      <div v-if="errorMessage" class="alert alert-danger" role="alert">{{ errorMessage }}</div>
      <template v-else-if="loaded">
        <p v-if="total === 0" class="text-secondary">送信データはありません。</p>
        <template v-else>
          <BTable
            striped
            small
            responsive
            :items="items"
            :fields="fields"
            :busy="loading"
            class="form-data-table"
          />
          <BPagination
            v-if="total > PER_PAGE"
            v-model="currentPage"
            :total-rows="total"
            :per-page="PER_PAGE"
            class="mt-2"
          />
        </template>
      </template>
    </div>
  </main>
</template>

<style scoped>
.form-data-table :deep(.form-data-value) {
  white-space: pre-wrap;
  word-break: break-word;
  min-width: 8rem;
  max-width: 24rem;
}
</style>
