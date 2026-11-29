<template>
  <div v-if="loading" class="loading-overlay">
    <BSpinner label="Processing..." variant="light" />
  </div>
  <div class="container">
    <BTable striped hover :items="userList" :fields="fields">
      <template #cell(actions)="row">
        <BButton variant="primary" size="sm" @click="userEdit(row.item)" class="me-1">
          <i class="bi bi-pencil"></i>
          編集
        </BButton>
        <BButton variant="danger" size="sm" @click="userDelete(row.item)"
                 :disabled="row.item.id === currentUserId" :title="row.item.id === currentUserId ? '自分自身は削除できません' : ''">
          <i class="bi bi-trash"></i>
          削除
        </BButton>
      </template>
    </BTable>
    <BRow>
      <BCol class="text-end">
        <div v-if="userUsageText" class="mt-4 small" :class="userLimitReached ? 'text-danger' : 'text-secondary'">
          ユーザー数: {{ userUsageText }}
          <span v-if="userLimitReached">（上限に達しているため追加できません）</span>
        </div>
        <BButton
            class="mt-2 right-aligned"
            :disabled="userLimitReached"
            @click="add"
        >
          <i class="bi bi-file-earmark-plus"></i>
          ユーザーの追加
        </BButton>
      </BCol>
    </BRow>
  </div>
  <BModal v-model="editModalVisible" size="lg" title="ユーザー編集" @ok="save" @hidden="close" :ok-disabled="isOkDisabled" scrollable>
    <UserConfigEdit ref="userEditRef" @load="reload" @checkExists="checkExists" :email-check-result="emailCheckResult" :api-base="apiBase" />
  </BModal>
</template>
<script setup>

import {BButton, BModal, BSpinner, BTable} from "bootstrap-vue-3";
import {computed, getCurrentInstance, inject, onMounted, ref} from "vue";
import { useHttpRequest } from "@/composables/useHttpRequest.js"
import UserConfigEdit from "@/components/admin/UserConfigEdit.vue";
import { useGroupUsage } from "@/composables/useGroupUsage.js"
import { useAuthStore } from "@/stores/auth"


// apiBase / usageUrl: システム管理者が他グループのユーザーを管理する場合に
// /system/group/<group_code>/user と /system/group/<group_code>/usage を指定する
const props = defineProps({
  apiBase: { type: String, default: '/user' },
  usageUrl: { type: String, default: '/group/usage' }
})
const emit = defineEmits(['loaded'])

// 自分自身の行は削除ボタンを無効にする（adminApi 側でも拒否する）
const auth = useAuthStore()
const currentUserId = computed(() => auth.user?.user_id)

const instance = getCurrentInstance()
const { requestGet, requestDelete, loading } = useHttpRequest()
const { loadUsage, userLimitReached, userUsageText } = useGroupUsage(() => props.usageUrl)

const editModalVisible = ref(false)
const userEditRef = ref(null)
const emailCheckResult = ref(false)

const fields = ref([
  { key: 'full_name', sortable: true, label: '名前'},
  { key: 'username', sortable: true, label: 'メールアドレス'},
  { key: 'role', sortable: true, label: '役割'},
  { key: 'actions', label: '操作' },
])

const userList = ref([])
const showConfirm = inject("showConfirm")

onMounted(() => {
  load()
})

const load = () => {
  requestGet(
      props.apiBase,
      response => {
        userList.value = response.data.user_list.map(d => convert(d))
        emit('loaded', userList.value)
      }
  )
  loadUsage()
}

const checkExists = (data) => {
  emailCheckResult.value = userList.value.some((user) => user.email === data.email && user.id !== data.user_id)
}

const convert = (source) => {
  source.full_name = source.full_name || (source.last_name + ' ' + source.first_name)
  return source
}

// グループ最後の管理者が自分自身を編集する場合はロールを変更させない（adminApi 側でも拒否する）
const isLastAdminSelf = (data) =>
  data.id === currentUserId.value && data.role === 'admin' &&
  !userList.value.some(u => u.id !== data.id && u.role === 'admin')

const userEdit = (data) => {
  userEditRef.value.loadUser(data, { roleLocked: isLastAdminSelf(data) })
  editModalVisible.value = true
}

const userDelete = (data) => {
  showConfirm('ユーザー: ' + data.username + 'を削除します。よろしいですか？', (result) =>{
    if(result) {
      requestDelete(
          props.apiBase + '/' + data.id,
          _ => {
            load()
          }
      )
    } else {
      // なにもしない
    }
  })
}

const isOkDisabled = computed(() => !userEditRef.value?.okButtonEnabled())

const save = () => {
  userEditRef.value.saveUser()
}

const close = () => {
  userEditRef.value.clearModal()
  load()
}

const reload = () => {
  load()
}

const add = () => {
  const data = {
    first_name: '',
    last_name: '',
    full_name: '',
    email: '',
    role: 'operator',
    avatar_url: ''
  }
  userEditRef.value.loadUser(data)
  editModalVisible.value = true
}
</script>
