<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import AuthLayout from '@/components/AuthLayout.vue'
import { passwordApi } from '@/api/account'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { PASSWORD_HINT, checkNewPassword } from '@/utils/password'

/**
 * 메일 링크로 들어와 새 비밀번호를 정한다 (A15).
 * 토큰은 주소의 # 뒤에 있어서 서버 로그나 Referer 에 남지 않는다. 읽은 뒤 주소에서 지운다.
 */
const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

const token = ref('')
const form = reactive({ password: '', again: '', error: '', sending: false })
const invalid = ref(false)

onMounted(() => {
  const m = /(?:^#|&)token=([^&]+)/.exec(window.location.hash)
  token.value = m ? decodeURIComponent(m[1]) : ''
  if (!token.value) invalid.value = true
  else history.replaceState(history.state, '', window.location.pathname)
})

async function submit() {
  form.error = checkNewPassword(form.password, form.again)
  if (form.error) return
  form.sending = true
  try {
    await passwordApi.reset(token.value, form.password)
    // 다른 계정으로 로그인해 있었다면 헷갈리지 않게 로그아웃한다
    if (auth.isLogin) auth.clear()
    toast.ok('새 비밀번호로 바꿨어요. 다시 로그인해 주세요')
    router.replace({ name: 'login' })
  } catch (e) {
    if (e.code === 'RESET_TOKEN_INVALID') invalid.value = true
    else form.error = e.message
  } finally {
    form.sending = false
  }
}
</script>

<template>
  <AuthLayout>
    <h1 class="mm-title mb-2">새 비밀번호 정하기</h1>

    <template v-if="invalid">
      <p class="text-secondary my-4" role="alert">링크가 만료됐거나 이미 쓴 링크예요. 비밀번호 찾기에서 링크를 다시 받아 주세요.</p>
      <RouterLink to="/password/find" class="btn btn-coral">링크 다시 받기</RouterLink>
    </template>

    <form v-else novalidate @submit.prevent="submit">
      <p class="text-secondary small mb-4">새로 쓸 비밀번호를 넣어 주세요.</p>
      <div class="mb-3">
        <label class="form-label" for="reset-password">새 비밀번호</label>
        <input id="reset-password" v-model="form.password" type="password" class="form-control" autocomplete="new-password" aria-describedby="reset-password-msg" />
        <div id="reset-password-msg" class="form-text">{{ PASSWORD_HINT }}</div>
      </div>
      <div class="mb-3">
        <label class="form-label" for="reset-again">새 비밀번호 확인</label>
        <input id="reset-again" v-model="form.again" type="password" class="form-control" autocomplete="new-password" />
      </div>
      <p v-if="form.error" class="text-danger small" role="alert">{{ form.error }}</p>
      <button type="submit" class="btn btn-coral w-100" :disabled="form.sending">비밀번호 바꾸기</button>
    </form>
  </AuthLayout>
</template>
