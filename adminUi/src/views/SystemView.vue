<template>
  <HeaderMenu/>
  <div class="container">
    <h1 class="mt-5 mb-5">
      システム管理
    </h1>
    <BCard no-body>
      <BTabs card class="custom-tabs">
        <BTab active>
          <template #title>
            <i class="bi bi-building" aria-hidden="true"></i>
            グループ
          </template>
          <GroupConfig />
        </BTab>
      </BTabs>
    </BCard>
  </div>
</template>

<script setup>
import HeaderMenu from '../components/HeaderMenu.vue'
import GroupConfig from '../components/system/GroupConfig.vue'
</script>
