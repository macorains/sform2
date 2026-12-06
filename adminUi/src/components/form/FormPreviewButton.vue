<template>
  <BButton size="sm" variant="outline-primary" @click="openPreview">
    <i class="bi bi-eye me-1" aria-hidden="true"></i>プレビュー
  </BButton>
  <BModal v-model="visible" size="lg" :title="`${screenLabel}のプレビュー`" ok-only ok-title="閉じる">
    <p class="small text-muted mb-2">
      保存前の内容で表示しています。<template v-if="screen === 'confirm'">入力値は仮のものです。</template>
      文字の大きさや色などの見た目は、フォームを埋め込むサイトのデザインによって変わります。
    </p>
    <div v-if="html === null" class="form-preview-loading">
      <div class="spinner-border spinner-border-sm text-secondary me-2" role="status" aria-hidden="true"></div>
      読み込み中…
    </div>
    <!--
      文言は HTML としてそのまま出力されるため、sandbox（スクリプト無効・別オリジン扱い）の iframe に閉じ込める。
      HTML が届いてから iframe を毎回作り直す（表示中の iframe の srcdoc を後から差し替えない）。
    -->
    <iframe
        v-else
        :key="frameKey"
        class="form-preview-frame"
        sandbox=""
        :srcdoc="srcdoc"
        :title="`${screenLabel}のプレビュー`"
    ></iframe>
  </BModal>
</template>

<script setup>
import { computed, inject, ref } from "vue"
import { BButton, BModal } from 'bootstrap-vue-3'
import { useHttpRequest, toMessage } from "@/composables/useHttpRequest.js"

const props = defineProps({
  // 編集中のフォーム（FormDetailView の form をそのまま渡す）
  form: { type: Object, required: true },
  // input / confirm / complete
  screen: { type: String, required: true }
})

const screenLabels = { input: '入力画面', confirm: '確認画面', complete: '完了画面' }
const screenLabel = computed(() => screenLabels[props.screen] ?? props.screen)

const { requestPost } = useHttpRequest()
const showError = inject("showError", null)
const visible = ref(false)
// null: 読み込み中
const html = ref(null)
const frameKey = ref(0)
// 連続で押されたときに、古いリクエストの応答で上書きしないための番号
let requestSeq = 0

// 実際のサイトのテーマ CSS は再現できないため、ブラウザ標準に近い最低限のスタイルだけ当てる
const previewStyle = `
  body { font-family: sans-serif; margin: 16px; color: #212529; }
  .sform-header { margin-bottom: 16px; }
  .sform-col, .sform-col-disptext, .sform-col-display-text { margin-bottom: 12px; }
  .sform-col-name { font-weight: bold; margin-bottom: 4px; }
  .sform-col-form-text, textarea { width: 100%; max-width: 480px; box-sizing: border-box; }
  .sform-col-input-error { color: #dc3545; font-size: 0.875em; }
  .sform_button_div { margin-top: 16px; display: flex; gap: 8px; }
`

const srcdoc = computed(() =>
  `<!doctype html><html><head><meta charset="utf-8"><style>${previewStyle}</style></head><body>${html.value ?? ''}</body></html>`
)

const openPreview = () => {
  const seq = ++requestSeq
  html.value = null
  visible.value = true
  requestPost(
    '/form/preview',
    { ...props.form, screen: props.screen },
    response => {
      if (seq !== requestSeq) return
      html.value = response.data?.html ?? ''
      frameKey.value++
    },
    error => {
      if (seq !== requestSeq) return
      visible.value = false
      if (showError) showError(toMessage(error))
      else console.error(error)
    }
  )
}
</script>

<style>
.form-preview-frame {
  width: 100%;
  height: 60vh;
  border: 1px solid #dee2e6;
  border-radius: 0.25rem;
}
.form-preview-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 60vh;
  color: #6c757d;
}
</style>
