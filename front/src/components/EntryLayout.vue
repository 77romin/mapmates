<script setup>
import { useAuthStore } from '@/stores/auth'

defineProps({ join: Boolean, recoveryTitle: String })

// 재설정 링크는 로그인한 채로도 열 수 있다. 그때 /login 으로 보내면 홈으로 튕기므로 처음부터 홈으로 안내한다.
const auth = useAuthStore()
</script>

<template>
  <div class="entry">
    <aside class="scene">
      <p>{{ join ? '첫 동행을' : '다음 여행도' }}<br />{{ join ? '찾아볼까요?' : '함께 떠나요.' }}
        <svg viewBox="0 0 210 16" aria-hidden="true"><path d="M3 13Q83 -2 207 7Q100 5 48 14" fill="#ff795c" stroke="#ff795c" stroke-width="3" stroke-linecap="round"/></svg>
      </p>
      <span><i class="bi bi-geo-alt-fill" aria-hidden="true"></i> 부산 광안리</span>
    </aside>
    <div class="fields">
      <template v-if="recoveryTitle">
        <RouterLink class="back" :to="auth.isLogin ? '/' : '/login'"><i class="bi bi-arrow-left" aria-hidden="true"></i> {{ auth.isLogin ? '홈으로 돌아가기' : '로그인으로 돌아가기' }}</RouterLink>
        <h1>{{ recoveryTitle }}</h1>
      </template>
      <h1 v-else>{{ join ? '회원가입' : '로그인' }}</h1>
      <p v-if="!recoveryTitle" class="switch">
        {{ join ? '이미 계정이 있나요?' : '아직 회원이 아닌가요?' }}
        <RouterLink :to="join ? '/login' : '/join'">{{ join ? '로그인' : '회원가입' }}</RouterLink>
      </p>
      <slot />
    </div>
  </div>
</template>

<style scoped>
.entry { max-width: 1260px; margin: auto; padding: 28px 32px; display: grid; grid-template-columns: 51% 1fr; color: var(--mm-ink); align-items: center; }
.scene { position: sticky; align-self: start; top: calc(var(--mm-nav-h) + 28px); height: calc(100dvh - var(--mm-nav-h) - 56px); min-height: 440px; max-height: 860px; border-radius: 28px; color: white; padding: clamp(36px,4vw,64px); display: flex; flex-direction: column; justify-content: space-between; align-items: flex-start; background: linear-gradient(145deg,#021b37a8,transparent 59%),linear-gradient(transparent 68%,#011326a6),#10293e url('/gwangalli-dusk.webp') 72% center / cover; }
.scene p { position: relative; margin: 0; font-size: clamp(44px,4.4vw,66px); line-height: 1.12; font-weight: 850; letter-spacing: -.05em; }
.scene svg { position: absolute; right: 0; width: 75%; top: 100%; }
.scene span { font-weight: 600; font-size: 14px; }
.scene i { color: #ff947c; }
.fields { width: min(414px,85%); margin: 20px auto; padding-left: 12px; }
h1 { font-weight: 800; font-size: 36px; letter-spacing: -.045em; margin: 0 0 9px; }
.back { display: inline-flex; gap: 8px; align-items: center; margin-bottom: 28px; color: #526178; text-decoration: none; font-weight: 600; font-size: 14px; }
.back:hover { color: var(--mm-coral-dark); }
.fields :deep(.intro) { color: #526178; font-size: 16px; line-height: 1.65; margin: 12px 0 28px; word-break: keep-all; }
.switch { font-size: 15px; color: var(--mm-muted); margin-bottom: 30px; }
.switch a { margin-left: 5px; color: var(--mm-coral-dark); text-decoration: none; font-weight: 700; }
.switch a:hover { text-decoration: underline; }
.fields :deep(.form-label) { font-size: 15px; font-weight: 650; margin-bottom: 7px; }
.fields :deep(.form-control) { height: 49px; border-radius: 13px; padding-left: 15px; min-width: 0; }
.fields :deep(.form-control:not(.is-invalid):not(:focus)) { border-color: #dbe1e9; background: #f7f9fb; }
.fields :deep(.form-control::placeholder) { color: #727c8c; font-size: 14px; }
.fields :deep(.btn) { border-radius: 13px; font-weight: 650; min-height: 48px; }
.fields :deep(.btn-coral) { margin-top: 5px; font-size: 17px; }
.fields :deep(.btn-outline-coral) { font-size: 14px; padding: 8px 12px; }
.fields :deep(.small) { font-size: 13px; }
.fields :deep(.social) { gap: 10px; margin-top: 22px; }
.fields :deep(.google i) { color: #3367d6; }
.fields :deep(.secret) { position: relative; }
.fields :deep(.secret input) { padding-right: 46px; background-image: none; }
.fields :deep(.secret button) { position: absolute; top: 0; right: 0; height: 100%; width: 46px; border: 0; background: transparent; color: #536175; font-size: 18px; }
@media(max-width: 850px) {
  .entry { display: block; padding: 14px 18px 40px; max-width: 530px; }
  .scene { position: relative; top: auto; height: 150px; min-height: 0; padding: 24px; border-radius: 20px; background-position: 70% 56%; }
  .scene p { font-size: 32px; }
  .scene span { align-self: flex-end; font-size: 12px; }
  .fields { margin: 26px auto 0; width: 100%; padding: 0; }
  h1 { font-size: 29px; }
  .switch { margin-bottom: 22px; font-size: 14px; }
}
</style>
