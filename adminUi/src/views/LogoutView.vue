<template>
  <main>
    <HeaderMenu hide-menu/>
    <BContainer>
      <PageHero title="ログアウトしますか?"/>

      <BRow class="justify-content-center mb-5">
        <BCol md="6" lg="5">
          <BCard class="text-center">
            <i class="bi bi-box-arrow-right feature-icon text-primary" aria-hidden="true"></i>
            <p class="text-secondary mt-3 mb-4">ログアウトすると、再度Googleアカウントでのログインが必要になります。</p>
            <div class="d-flex justify-content-center gap-2">
              <BButton variant="primary" size="lg" class="px-5" @click="onLogout">はい</BButton>
              <BButton variant="secondary" size="lg" class="px-5" @click="onCancel">いいえ</BButton>
            </div>
          </BCard>
        </BCol>
      </BRow>
    </BContainer>
  </main>
</template>

<script setup>
import HeaderMenu from "@/components/HeaderMenu.vue";
import PageHero from "@/components/PageHero.vue";
import { useRouter } from "vue-router";
import { useAuthStore } from "@/stores/auth";

const router = useRouter()
const auth = useAuthStore()

const onLogout = (event) => {
  event.preventDefault()
  auth.clear()
  location.href = import.meta.env.VITE_APP_API_URL + '/logout'
}
const onCancel = (event) => {
  event.preventDefault()
  router.push({path: '/form'})
}
</script>

<style scoped>
.feature-icon {
  font-size: 2.5rem;
}
</style>
