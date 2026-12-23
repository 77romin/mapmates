<script setup>
import { ref } from 'vue'
import EntryLayout from '@/components/EntryLayout.vue'
import { passwordApi } from '@/api/account'

/** 비밀번호 찾기 (S15-1, A14). 가입한 이메일인지 아닌지는 알려 주지 않는다. */
const email = ref('')
const error = ref('')
const sending = ref(false)
const sentTo = ref('')

async function submit() {
  if (sending.value) return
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
  <EntryLayout :recovery-title="sentTo ? '메일함을 확인해 주세요' : '비밀번호 찾기'">
    <template v-if="sentTo">
      <div role="status">
        <p class="intro">입력한 주소로 가입한 계정이 있다면 비밀번호 재설정 안내를 보냈어요.</p>
        <div class="address"><i class="bi bi-envelope-check" aria-hidden="true"></i><strong>{{ sentTo }}</strong></div>
        <p class="tips">재설정 링크는 <b>30분 안에 한 번만</b> 쓸 수 있어요. 구글이나 카카오로 가입했다면 해당 로그인 방법을 안내해 드려요.</p>
      </div>
      <p class="tips">메일이 없다면 스팸함을 확인하고 1분 뒤에 다시 요청해 주세요.</p>
      <button type="button" class="btn mm-btn-quiet w-100" @click="sentTo = ''">이메일 다시 입력하기</button>
    </template>
    <form v-else novalidate @submit.prevent="submit">
      <p class="intro">가입한 이메일로 비밀번호 재설정 링크를 보내 드려요.</p>
      <div class="mb-3">
        <label class="form-label" for="find-email">이메일</label>
        <input id="find-email" v-model="email" type="email" class="form-control" autocomplete="email"
          placeholder="name@example.com" :readonly="sending" :class="{ 'is-invalid': error }"
          :aria-invalid="!!error" :aria-describedby="error ? 'find-error' : undefined" @input="error = ''" />
      </div>
      <p v-if="error" id="find-error" class="text-danger small" role="alert">{{ error }}</p>
      <button type="submit" class="btn btn-coral w-100" :disabled="sending">{{ sending ? '보내는 중…' : '재설정 링크 보내기' }}</button>
      <p class="note"><i class="bi bi-clock" aria-hidden="true"></i> 링크는 발송 후 30분 동안 한 번만 사용할 수 있어요.</p>
    </form>
  </EntryLayout>
</template>

<style scoped>
.address { background: #f1f6fa; border-radius: 14px; display: flex; gap: 12px; align-items: center; padding: 16px; overflow-wrap: anywhere; }
.address i { color: #147e82; font-size: 23px; }
.tips, .note { font-size: 14px; color: #526178; line-height: 1.65; word-break: keep-all; margin: 18px 0; }
.note { display: flex; gap: 8px; font-size: 13px; }
</style>
