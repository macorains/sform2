<template>
  <div v-if="loading" class="loading-overlay">
    <BSpinner label="Processing..." variant="light" />
  </div>
  <BForm>
    <BFormGroup label="グループコード" label-for="groupCode" label-cols="3"
                :description="isNew ? '作成後は変更できません。WordPress プラグインの設定にも使われます。' : ''">
      <BFormInput
          id="groupCode"
          v-model="groupData.group_code"
          type="text"
          :state="isNew ? groupCodeState : null"
          :disabled="!isNew"
          required
      />
      <BFormInvalidFeedback>
        半角英数字・ハイフン・アンダースコアの30文字以内で入力してください
      </BFormInvalidFeedback>
    </BFormGroup>
    <BFormGroup label="グループ名" label-for="groupName" label-cols="3">
      <BFormInput
          id="groupName"
          v-model="groupData.group_name"
          type="text"
          :state="groupNameState"
          required
      />
      <BFormInvalidFeedback>
        グループ名を255文字以内で入力してください
      </BFormInvalidFeedback>
    </BFormGroup>
    <BFormGroup label="ステータス" label-for="groupStatus" label-cols="3"
                :description="groupData.is_system ? 'システム管理グループは停止できません。' : '停止すると、所属ユーザーは管理画面にログインできず、フォームAPIのトークンも発行されなくなります。'">
      <BFormSelect
          id="groupStatus"
          v-model="groupData.status"
          :options="groupStatusOptions"
          :disabled="groupData.is_system"
      />
    </BFormGroup>

    <template v-if="isNew">
      <h6 class="mt-4 mb-3">グループ管理者</h6>
      <p class="text-secondary small">
        このグループの最初の管理者ユーザーを登録します。以降のユーザー追加はグループ管理者が行います。
      </p>
      <BFormGroup label="姓" label-for="adminLastName" label-cols="3">
        <BFormInput id="adminLastName" v-model="adminUser.last_name" type="text" :state="lastNameState" required />
        <BFormInvalidFeedback>姓を30文字以内で入力してください</BFormInvalidFeedback>
      </BFormGroup>
      <BFormGroup label="名" label-for="adminFirstName" label-cols="3">
        <BFormInput id="adminFirstName" v-model="adminUser.first_name" type="text" :state="firstNameState" required />
        <BFormInvalidFeedback>名を30文字以内で入力してください</BFormInvalidFeedback>
      </BFormGroup>
      <BFormGroup label="メールアドレス" label-for="adminEmail" label-cols="3"
                  description="このアドレスの Google アカウントでログインします。">
        <BFormInput id="adminEmail" v-model="adminUser.email" type="email" :state="emailState" required />
        <BFormInvalidFeedback>メールアドレスを入力してください</BFormInvalidFeedback>
      </BFormGroup>
    </template>
  </BForm>
</template>
<script setup>
import { computed, inject, reactive, ref } from "vue"
import { useHttpRequest } from "@/composables/useHttpRequest.js"
import {
  GROUP_CODE_PATTERN,
  GROUP_STATUS_ACTIVE,
  groupErrorMessage,
  groupStatusOptions
} from "@/components/system/groupMessages.js"

const emit = defineEmits(['saved'])
const { requestPost, loading } = useHttpRequest()
const showError = inject("showError")

const isNew = ref(false)

const groupData = reactive({
  group_code: '',
  group_name: '',
  status: GROUP_STATUS_ACTIVE,
  is_system: false
})

const adminUser = reactive({
  last_name: '',
  first_name: '',
  email: ''
})

const validName = (value, max) => value.trim() !== '' && value.trim().length <= max

const groupCodeState = computed(() => GROUP_CODE_PATTERN.test(groupData.group_code))
const groupNameState = computed(() => validName(groupData.group_name, 255))
const lastNameState = computed(() => validName(adminUser.last_name, 30))
const firstNameState = computed(() => validName(adminUser.first_name, 30))
const emailState = computed(() => /^[^@\s]+@[^@\s]+$/.test(adminUser.email.trim()))

const okButtonEnabled = () => {
  if (loading.value || !groupNameState.value) return false
  if (!isNew.value) return true
  return groupCodeState.value && lastNameState.value && firstNameState.value && emailState.value
}

const newGroup = () => {
  isNew.value = true
  Object.assign(groupData, { group_code: '', group_name: '', status: GROUP_STATUS_ACTIVE, is_system: false })
  Object.assign(adminUser, { last_name: '', first_name: '', email: '' })
}

const loadGroup = (data) => {
  isNew.value = false
  Object.assign(groupData, {
    group_code: data.group_code,
    group_name: data.group_name,
    status: data.status,
    is_system: data.is_system
  })
}

const saveGroup = () => {
  if (!okButtonEnabled()) return
  const onError = error => showError(groupErrorMessage(error))
  if (isNew.value) {
    requestPost('/system/group/new', {
      group_code: groupData.group_code,
      group_name: groupData.group_name,
      status: groupData.status,
      admin_user: {
        last_name: adminUser.last_name,
        first_name: adminUser.first_name,
        email: adminUser.email.trim()
      }
    }, () => emit('saved'), onError)
  } else {
    requestPost('/system/group', {
      group_code: groupData.group_code,
      group_name: groupData.group_name,
      status: groupData.status
    }, () => emit('saved'), onError)
  }
}

defineExpose({
  newGroup,
  loadGroup,
  saveGroup,
  okButtonEnabled
})
</script>
