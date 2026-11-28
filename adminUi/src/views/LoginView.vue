<template>
  <main>
    <HeaderMenu hide-menu/>
    <BContainer>
      <PageHero title="SFormにログイン" lead="Googleアカウントでログインします"/>

      <BRow class="justify-content-center mb-4">
        <BCol md="6" lg="5">
          <BCard class="text-center">
            <i class="bi bi-box-arrow-in-right feature-icon text-primary" aria-hidden="true"></i>
            <p class="text-secondary mt-3 mb-4">
              利用するためには有効なGoogleアカウントを準備した上で、ユーザー情報の事前登録が必要です。
            </p>
            <BButton variant="primary" size="lg" class="w-100" @click="onLogin">Googleでログイン</BButton>
          </BCard>
        </BCol>
      </BRow>

      <p class="text-center mb-5">
        <RouterLink to="/" class="link-secondary">トップへ戻る</RouterLink>
      </p>
    </BContainer>
  </main>
</template>

<script setup>
import HeaderMenu from "@/components/HeaderMenu.vue";
import PageHero from "@/components/PageHero.vue";
import { RouterLink, useRoute } from "vue-router";
import { useAuthStore } from "@/stores/auth";

const route = useRoute()
const auth = useAuthStore()

const onLogin = (event) => {
  event.preventDefault()
  // OIDC 後は固定URLに戻るので、元の遷移先を保存しておく（ルートガードで復帰）
  auth.saveRedirect(typeof route.query.redirect === 'string' ? route.query.redirect : null)
  location.href = import.meta.env.VITE_APP_API_URL + '/oidc'
}
</script>

<style scoped>
.feature-icon {
  font-size: 2.5rem;
}
</style>
