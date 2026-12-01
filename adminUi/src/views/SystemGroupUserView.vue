<template>
  <HeaderMenu/>
  <div class="container">
    <div class="mt-5 mb-2">
      <RouterLink :to="{ name: 'system' }">
        <i class="bi bi-chevron-left"></i>
        システム管理
      </RouterLink>
    </div>
    <h1 class="mb-4">
      ユーザー管理
      <small class="text-secondary fs-5 ms-2">{{ groupLabel }}</small>
    </h1>
    <BAlert v-if="group && group.status !== GROUP_STATUS_ACTIVE" variant="secondary" :model-value="true">
      このグループは停止中です。所属ユーザーはログインできません。
    </BAlert>
    <BAlert v-if="noAdmin" variant="warning" :model-value="true">
      このグループには管理者ロールのユーザーがいません。グループ内でユーザーを管理できるよう、管理者を登録してください。
    </BAlert>
    <BCard v-if="group">
      <UserConfig :api-base="apiBase" :usage-url="usageUrl" @loaded="onLoaded" />
    </BCard>
  </div>
</template>

<script setup>
import { computed, inject, onMounted, ref } from "vue"
import { useRoute, useRouter } from "vue-router"
import HeaderMenu from '../components/HeaderMenu.vue'
import UserConfig from '../components/admin/UserConfig.vue'
import { useHttpRequest } from "@/composables/useHttpRequest.js"
import { GROUP_STATUS_ACTIVE, groupErrorMessage } from "@/components/system/groupMessages.js"

const route = useRoute()
const router = useRouter()
const showError = inject("showError")
const { requestGet } = useHttpRequest()

const group = ref(null)
const users = ref(null)

const groupCode = computed(() => encodeURIComponent(route.params.group_code))
const apiBase = computed(() => `/system/group/${groupCode.value}/user`)
const usageUrl = computed(() => `/system/group/${groupCode.value}/usage`)
const groupLabel = computed(() => group.value ? `${group.value.group_name}（${group.value.group_code}）` : '')
const noAdmin = computed(() => users.value !== null && !users.value.some(u => u.role === 'admin'))

const onLoaded = (list) => {
  users.value = list
}

onMounted(() => {
  requestGet(`/system/group/${groupCode.value}`, response => {
    group.value = response.data
  }, error => {
    showError(groupErrorMessage(error))
    router.push({ name: 'system' })
  })
})
</script>
