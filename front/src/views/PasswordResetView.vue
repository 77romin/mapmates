<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import EntryLayout from '@/components/EntryLayout.vue'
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
const visible = reactive({ password: false, again: false })
const invalid = ref(false)

onMounted(() => {
  const m = /(?:^#|&)token=([^&]+)/.exec(window.location.hash)
  try {
    token.value = m ? decodeURIComponent(m[1]) : ''
  } catch {
    invalid.value = true
  }
  if (!token.value) invalid.value = true
  if (m) history.replaceState(history.state, '', window.location.pathname)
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
  <EntryLayout :recovery-title="invalid ? '링크를 사용할 수 없어요' : '새 비밀번호 설정'">

    <template v-if="invalid">
      <p class="intro" role="alert">링크가 만료됐거나 이미 쓴 링크예요. 비밀번호 찾기에서 링크를 다시 받아 주세요.</p>
      <RouterLink to="/password/find" class="btn btn-coral w-100">링크 다시 받기</RouterLink>
    </template>

    <form v-else novalidate @submit.prevent="submit">
      <p class="intro">새 비밀번호를 설정한 뒤 다시 로그인해 주세요.</p>
      <div class="mb-3">
        <label class="form-label" for="reset-password">새 비밀번호</label>
        <div class="secret">
          <input id="reset-password" v-model="form.password" :type="visible.password ? 'text' : 'password'" placeholder="새 비밀번호를 입력해 주세요" class="form-control" autocomplete="new-password" aria-describedby="reset-password-msg" />
          <button type="button" aria-label="새 비밀번호 표시" :aria-pressed="visible.password" @click="visible.password = !visible.password">
            <i class="bi" :class="visible.password ? 'bi-eye-slash' : 'bi-eye'" aria-hidden="true"></i>
          </button>
        </div>
        <div id="reset-password-msg" class="form-text">{{ PASSWORD_HINT }}</div>
      </div>
      <div class="mb-3">
        <label class="form-label" for="reset-again">새 비밀번호 확인</label>
        <div class="secret">
          <input id="reset-again" v-model="form.again" :type="visible.again ? 'text' : 'password'" placeholder="한 번 더 입력해 주세요" class="form-control" autocomplete="new-password" />
          <button type="button" aria-label="확인란 비밀번호 표시" :aria-pressed="visible.again" @click="visible.again = !visible.again">
            <i class="bi" :class="visible.again ? 'bi-eye-slash' : 'bi-eye'" aria-hidden="true"></i>
          </button>
        </div>
      </div>
      <p v-if="form.error" class="text-danger small" role="alert">{{ form.error }}</p>
      <button type="submit" class="btn btn-coral w-100" :disabled="form.sending">{{ form.sending ? '변경 중…' : '비밀번호 변경하기' }}</button>
    </form>
  </EntryLayout>
</template>
