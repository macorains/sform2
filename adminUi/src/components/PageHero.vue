<template>
  <section class="hero text-center py-5 mb-4">
    <h1 class="display-5 fw-bold">{{ title }}</h1>
    <p v-if="lead" class="lead text-secondary" :class="$slots.default ? 'mb-4' : 'mb-0'">{{ lead }}</p>
    <slot/>
  </section>
</template>

<script setup>
// 各画面上部の見出しエリア（トップページ・ログイン系画面で共通）
defineProps({
  title: { type: String, required: true },
  lead: { type: String, default: '' }
})
</script>

<style scoped>
.hero {
  border-bottom: 1px solid var(--bs-border-color);
}
</style>
