<script setup>
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
</script>

<template>
  <div class="mm-page">
    <section class="hero">
      <img src="/logo.webp" alt="" class="hero-img" />
      <div>
        <h1 class="mm-title mb-3">너랑 갈 다음 여행을 지도 위에</h1>
        <p class="lead-text">여행 속도와 관심사가 맞는 동행을 찾고, 같은 일정을 함께 걸어요.</p>
        <div v-if="auth.isLogin" class="d-flex flex-wrap gap-2">
          <RouterLink to="/match" class="btn btn-coral">동행 찾기</RouterLink>
          <RouterLink to="/companions" class="btn mm-btn-quiet">동행 관리</RouterLink>
          <RouterLink to="/mypage" class="btn mm-btn-quiet">여행 성향 고치기</RouterLink>
        </div>
        <div v-else class="d-flex flex-wrap gap-2">
          <RouterLink to="/join" class="btn btn-coral">회원가입</RouterLink>
          <RouterLink to="/login" class="btn mm-btn-quiet">로그인</RouterLink>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.hero { display: grid; gap: var(--mm-sp-5); align-items: center; padding-block: var(--mm-sp-5); }
.hero-img { width: 100%; max-width: 420px; height: auto; border-radius: var(--mm-r-md); background: var(--mm-paper); justify-self: center; }
.lead-text { font-size: var(--mm-fs-lg); color: var(--mm-muted); margin-bottom: var(--mm-sp-5); }
@media (min-width: 768px) {
  .hero { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); }
}
</style>
