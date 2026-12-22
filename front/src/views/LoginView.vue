<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AuthLayout from '@/components/AuthLayout.vue'
import SocialButtons from '@/components/SocialButtons.vue'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()
const route = useRoute()

const email = ref('')
const password = ref('')
const error = ref('')
const sending = ref(false)

/** 로그인 뒤 돌아갈 곳. 이 사이트 안의 경로만 받는다. */
function nextPath() {
  const next = route.query.next
  return typeof next === 'string' && next.startsWith('/') && !next.startsWith('//') ? next : '/'
}

async function submit() {
  if (!email.value.trim() || !password.value) {
    error.value = '이메일과 비밀번호를 입력해 주세요'
    return
  }
  sending.value = true
  error.value = ''
  try {
    const res = await auth.login(email.value.trim(), password.value)
    // 가려던 곳이 따로 있으면 그곳이 먼저다
    if (res.needsTravelProfile && !route.query.next) {
      toast.ok('여행 성향을 입력하면 맞는 동행을 추천받을 수 있어요')
      router.push({ name: 'mypage', query: { setup: '1' } })
    } else {
      router.push(nextPath())
    }
  } catch (e) {
    error.value = e.message
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <h1 class="mm-title mb-4">로그인</h1>
    <form novalidate @submit.prevent="submit">
      <div class="mb-3">
        <label class="form-label" for="login-email">이메일</label>
        <input id="login-email" v-model="email" type="email" class="form-control" autocomplete="email" />
      </div>
      <div class="mb-3">
        <label class="form-label" for="login-password">비밀번호</label>
        <input id="login-password" v-model="password" type="password" class="form-control" autocomplete="current-password" />
      </div>
      <p v-if="error" class="text-danger small" role="alert">{{ error }}</p>
      <button type="submit" class="btn btn-coral w-100" :disabled="sending">로그인</button>
      <p class="text-end small mt-2 mb-0"><RouterLink to="/password/find" class="text-secondary">비밀번호를 잊었나요?</RouterLink></p>
    </form>
    <SocialButtons />
    <p class="mt-4 mb-0 text-secondary small">아직 회원이 아니라면 <RouterLink to="/join">회원가입</RouterLink></p>
  </AuthLayout>
</template>
