<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import NavBar from '@/components/NavBar.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import ToastHost from '@/components/ToastHost.vue'
import ChatBuddy from '@/components/chat/ChatBuddy.vue'
import { setSessionExpiredHandler } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()
const route = useRoute()
// 화면을 꽉 채우는 지도·일정 편집, 로그인·가입 화면에는 푸터와 캐리어 챗봇을 붙이지 않는다
const NO_FOOTER = new Set(['mates-map', 'plan-new', 'plan-edit', 'travel-map', 'login', 'join', 'password-find',
  'password-reset', 'oauth-callback', 'signup-complete'])
const showFooter = computed(() => route.name && !NO_FOOTER.has(route.name))
// 모집글 상세는 좁은 화면에서 아래에 요청 버튼이 고정돼 있어 캐리어가 가린다. 거기서는 뺀다
const showBuddy = computed(() => showFooter.value && route.name !== 'mate-detail')

// 토큰이 만료됐거나 계정 상태가 바뀌어 401 이 오면 로그인 화면으로 보낸다
setSessionExpiredHandler((code) => {
  if (!auth.isLogin) return
  auth.clear()
  if (code === 'ACCOUNT_SUSPENDED') {
    toast.error('정지된 계정이라 로그아웃됐어요')
    router.push({ name: 'login' })
    return
  }
  toast.error('로그인이 만료됐어요. 다시 로그인해 주세요')
  router.push({ name: 'login', query: { next: router.currentRoute.value.fullPath } })
})
</script>

<template>
  <NavBar />
  <main class="mm-main">
    <RouterView />
  </main>
  <SiteFooter v-if="showFooter" />
  <ChatBuddy v-if="showBuddy" />
  <ToastHost />
</template>

<style scoped>
.mm-main { padding-top: var(--mm-nav-h); min-height: 100%; }
</style>
