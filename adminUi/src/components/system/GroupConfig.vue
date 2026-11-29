<template>
  <div v-if="loading" class="loading-overlay">
    <BSpinner label="Processing..." variant="light" />
  </div>
  <div class="container">
    <BTable striped hover :items="groupList" :fields="fields">
      <template #cell(group_code)="row">
        {{ row.item.group_code }}
        <BBadge v-if="row.item.is_system" variant="info" class="ms-1">システム</BBadge>
      </template>
      <template #cell(status)="row">
        <BBadge :variant="row.item.status === GROUP_STATUS_ACTIVE ? 'success' : 'secondary'">
          {{ statusText(row.item.status) }}
        </BBadge>
      </template>
      <template #cell(user_count)="row">
        <span :class="{ 'text-danger fw-bold': limitReached(row.item.user_count, row.item.max_users) }">
          {{ usageText(row.item.user_count, row.item.max_users) }}
        </span>
      </template>
      <template #cell(form_count)="row">
        <span :class="{ 'text-danger fw-bold': limitReached(row.item.form_count, row.item.max_forms) }">
          {{ usageText(row.item.form_count, row.item.max_forms) }}
        </span>
      </template>
      <template #cell(actions)="row">
        <BButton variant="primary" size="sm" class="me-1" @click="edit(row.item)">
          <i class="bi bi-pencil"></i>
          編集
        </BButton>
        <BButton variant="outline-primary" size="sm" @click="manageUsers(row.item)">
          <i class="bi bi-people"></i>
          ユーザー
        </BButton>
      </template>
    </BTable>
    <BRow>
      <BCol class="text-end">
        <BButton class="mt-4 right-aligned" @click="add">
          <i class="bi bi-file-earmark-plus"></i>
          グループの追加
        </BButton>
      </BCol>
    </BRow>
  </div>
  <BModal
      v-model="editModalVisible"
      size="lg"
      :title="isNew ? 'グループ追加' : 'グループ編集'"
      @ok="onOk"
      :ok-disabled="isOkDisabled"
      scrollable
  >
    <GroupConfigEdit ref="groupEditRef" @saved="onSaved" />
  </BModal>
</template>
<script setup>
import { BBadge, BButton, BModal, BSpinner, BTable } from "bootstrap-vue-3"
import { computed, onMounted, ref } from "vue"
import { useRouter } from "vue-router"
import { useHttpRequest } from "@/composables/useHttpRequest.js"
import GroupConfigEdit from "@/components/system/GroupConfigEdit.vue"
import { GROUP_STATUS_ACTIVE, groupStatusOptions, usageText } from "@/components/system/groupMessages.js"

const { requestGet, loading } = useHttpRequest()
const router = useRouter()

const editModalVisible = ref(false)
const groupEditRef = ref(null)
const isNew = ref(false)
const groupList = ref([])

const fields = ref([
  { key: 'group_code', sortable: true, label: 'グループコード' },
  { key: 'group_name', sortable: true, label: 'グループ名' },
  { key: 'status', sortable: true, label: 'ステータス' },
  { key: 'user_count', sortable: true, label: 'ユーザー数 / 上限' },
  { key: 'form_count', sortable: true, label: 'フォーム数 / 上限' },
  { key: 'actions', label: '操作' },
])

const limitReached = (count, max) => max !== null && max !== undefined && count >= max

const statusText = (status) => groupStatusOptions.find(o => o.value === status)?.text ?? status

onMounted(() => {
  load()
})

const load = () => {
  requestGet('/system/group/list', response => {
    groupList.value = response.data.groups
  })
}

const manageUsers = (data) => {
  router.push({ name: 'system_group_user', params: { group_code: data.group_code } })
}

const edit = (data) => {
  isNew.value = false
  groupEditRef.value.loadGroup(data)
  editModalVisible.value = true
}

const add = () => {
  isNew.value = true
  groupEditRef.value.newGroup()
  editModalVisible.value = true
}

const isOkDisabled = computed(() => !groupEditRef.value?.okButtonEnabled())

// 保存に失敗した場合は入力内容を残すため、保存完了までモーダルを閉じない
const onOk = (event) => {
  event.preventDefault()
  groupEditRef.value.saveGroup()
}

const onSaved = () => {
  editModalVisible.value = false
  load()
}
</script>
