<script setup>
import { ref } from 'vue'
import AuthLayout from '@/components/AuthLayout.vue'
import { passwordApi } from '@/api/account'

/** 비밀번호 찾기 (S15-1, A14). 가입한 이메일인지 아닌지는 알려 주지 않는다. */
const email = ref('')
const error = ref('')
const sending = ref(false)
const sentTo = ref('')

async function submit() {
  const value = email.value.trim()
  if (!/^\S+@\S+\.\S+$/.test(value)) {
    error.value = '이메일 형식을 확인해 주세요'
    return
  }
  sending.value = true
  error.value = ''
  try {
    await passwordApi.requestReset(value)
    sentTo.value = value
  } catch (e) {
    error.value = e.message
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <h1 class="mm-title mb-2">비밀번호 찾기</h1>

    <template v-if="sentTo">
      <div class="notice my-4" role="status">
        <i class="bi bi-envelope-check" aria-hidden="true"></i>
        <span><strong>{{ sentTo }}</strong>(으)로 가입한 계정이 있으면 비밀번호를 새로 정하는 링크를 보냈어요. 링크는 30분 동안 한 번만 쓸 수 있어요.</span>
      </div>
      <p class="small text-secondary">메일이 오지 않으면 스팸함을 확인하고, 1분 뒤에 다시 보내 주세요. 구글·카카오로 가입했다면 그 방법으로 로그인하라는 안내가 가요.</p>
      <div class="d-flex gap-2">
        <button type="button" class="btn mm-btn-quiet" @click="sentTo = ''">다시 보내기</button>
        <RouterLink to="/login" class="btn btn-coral">로그인으로</RouterLink>
      </div>
    </template>

    <form v-else novalidate @submit.prevent="submit">
      <p class="text-secondary small mb-4">가입한 이메일을 넣으면 비밀번호를 새로 정하는 링크를 보내 드려요.</p>
      <div class="mb-3">
        <label class="form-label" for="find-email">이메일</label>
        <input id="find-email" v-model="email" type="email" class="form-control" autocomplete="email" :class="{ 'is-invalid': error }" />
      </div>
      <p v-if="error" class="text-danger small" role="alert">{{ error }}</p>
      <button type="submit" class="btn btn-coral w-100" :disabled="sending">링크 보내기</button>
      <p class="mt-4 mb-0 text-secondary small">비밀번호가 생각났다면 <RouterLink to="/login">로그인</RouterLink></p>
    </form>
  </AuthLayout>
</template>

<style scoped>
.notice { background: var(--mm-coral-tint); color: var(--mm-coral-darker); border-radius: var(--mm-r-md); padding: var(--mm-sp-3) var(--mm-sp-4); font-size: var(--mm-fs-sm); display: flex; gap: var(--mm-sp-2); }
</style>
