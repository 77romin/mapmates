<script setup>
import { authApi } from '@/api'

/** 구글·카카오 로그인 버튼. 서버 주소로 화면을 통째로 옮기고, 끝나면 /oauth/callback 으로 돌아온다 (A9). */
const PROVIDERS = [
  { code: 'google', label: '구글로 계속하기', icon: 'bi-google', cls: 'google' },
  { code: 'kakao', label: '카카오로 계속하기', icon: 'bi-chat-fill', cls: 'kakao' },
]
</script>

<template>
  <div class="social">
    <div class="or" role="separator"><span>또는</span></div>
    <a v-for="p in PROVIDERS" :key="p.code" class="btn w-100" :class="p.cls" :href="authApi.socialLoginUrl(p.code)">
      <i :class="['bi', p.icon, 'me-2']" aria-hidden="true"></i>{{ p.label }}
    </a>
  </div>
</template>

<style scoped>
.social { display: grid; gap: var(--mm-sp-2); margin-top: var(--mm-sp-5); }
.or { display: flex; align-items: center; gap: var(--mm-sp-3); color: var(--mm-muted); font-size: var(--mm-fs-sm); margin-bottom: var(--mm-sp-2); }
.or::before, .or::after { content: ''; flex: 1; border-top: 1px solid var(--mm-line); }
.btn { font-weight: 600; }
.google { background: #fff; color: var(--mm-text); border-color: var(--mm-line-strong); }
.google:hover { background: var(--mm-surface); border-color: var(--mm-ink); }
/* 카카오 로그인 버튼 지침의 색 */
.kakao { background: #fee500; color: #191919; border-color: #fee500; }
.kakao:hover { background: #f2da00; border-color: #f2da00; }
</style>
