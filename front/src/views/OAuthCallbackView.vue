<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AuthLayout from '@/components/AuthLayout.vue'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { socialLoginError } from '@/utils/codes'

/** 구글·카카오 로그인이 끝나고 돌아오는 곳 (A9-1). 서버가 주소의 # 뒤에 token 또는 error 를 붙여 준다. */
const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()
const error = ref('')

onMounted(async () => {
  const params = new URLSearchParams(window.location.hash.slice(1))
  // 토큰이 주소창과 방문 기록에 남지 않게 바로 지운다
  window.history.replaceState(window.history.state, '', window.location.pathname)

  const token = params.get('token')
  if (!token) {
    error.value = socialLoginError(params.get('error'))
    return
  }
  try {
    const me = await auth.loginWithToken(token)
    if (me.needsProfile) {
      router.replace({ name: 'signup-complete' })
    } else if (me.needsTravelProfile) {
      toast.ok('여행 성향을 입력하면 맞는 동행을 추천받을 수 있어요')
      router.replace({ name: 'mypage', query: { setup: '1' } })
    } else {
      router.replace({ name: 'home' })
    }
  } catch (e) {
    auth.clear()
    error.value = e.message
  }
})
</script>

<template>
  <AuthLayout>
    <template v-if="error">
      <h1 class="mm-title mb-3">로그인하지 못했어요</h1>
      <p class="text-secondary" role="alert">{{ error }}</p>
      <RouterLink to="/login" class="btn btn-coral w-100">로그인 화면으로</RouterLink>
    </template>
    <p v-else class="text-secondary" role="status" aria-busy="true">로그인하는 중이에요…</p>
  </AuthLayout>
</template>
