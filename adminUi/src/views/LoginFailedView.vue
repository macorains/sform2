<template>
  <main>
    <HeaderMenu hide-menu/>
    <BContainer>
      <PageHero title="ログインできませんでした"/>

      <BRow class="justify-content-center mb-5">
        <BCol md="6" lg="5">
          <BCard class="text-center">
            <i class="bi bi-exclamation-circle feature-icon text-danger" aria-hidden="true"></i>
            <p class="text-secondary mt-3 mb-4">
              SFormに登録されていないユーザーか、所属グループが利用停止中です。ログインが必要な場合はグループ管理者にお問い合わせください。
            </p>
            <BButton variant="primary" size="lg" class="w-100" @click="onBack">ログイン画面に戻る</BButton>
          </BCard>
        </BCol>
      </BRow>
    </BContainer>
  </main>
</template>

<script setup>
import { useRouter } from 'vue-router'
import HeaderMenu from "@/components/HeaderMenu.vue";
import PageHero from "@/components/PageHero.vue";

const router = useRouter()

const onBack = (event) => {
  event.preventDefault()
  router.push({path: '/login'})
}
</script>

<style scoped>
.feature-icon {
  font-size: 2.5rem;
}
</style>
