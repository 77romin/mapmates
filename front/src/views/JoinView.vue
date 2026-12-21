<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import AuthLayout from '@/components/AuthLayout.vue'
import SocialButtons from '@/components/SocialButtons.vue'
import { authApi, memberApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { AGREEMENTS } from '@/utils/codes'

const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()

// 서버 검증 규칙과 같은 식 (JoinRequest)
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const PASSWORD = /^(?=.*[A-Za-z])(?=.*\d)(?=.*[^A-Za-z\d\s])\S{8,20}$/
const NICKNAME = /^[가-힣A-Za-z0-9]{2,12}$/

const form = reactive({ email: '', password: '', passwordAgain: '', nickname: '' })
const agreed = reactive(Object.fromEntries(AGREEMENTS.map((a) => [a.code, false])))
const errors = reactive({ email: '', password: '', passwordAgain: '', nickname: '', agreements: '', form: '' })
// 중복 확인 결과: '' 확인 전, 'ok' 쓸 수 있음
const checked = reactive({ email: '', nickname: '' })
const sending = ref(false)

const allAgreed = computed({
  get: () => AGREEMENTS.every((a) => agreed[a.code]),
  set: (value) => AGREEMENTS.forEach((a) => (agreed[a.code] = value)),
})

function validateEmail() {
  errors.email = EMAIL.test(form.email.trim()) ? '' : '이메일 형식이 올바르지 않아요'
  return !errors.email
}
function validatePassword() {
  errors.password = PASSWORD.test(form.password) ? '' : '8~20자, 영문·숫자·특수문자를 모두 넣어 주세요'
  return !errors.password
}
function validatePasswordAgain() {
  errors.passwordAgain = form.password === form.passwordAgain ? '' : '비밀번호가 서로 달라요'
  return !errors.passwordAgain
}
function validateNickname() {
  errors.nickname = NICKNAME.test(form.nickname) ? '' : '2~12자, 한글·영문·숫자로 써 주세요'
  return !errors.nickname
}

/** 입력칸을 벗어날 때 형식을 보고, 맞으면 서버에 중복을 묻는다. */
async function checkEmail() {
  checked.email = ''
  if (!form.email || !validateEmail()) return
  try {
    const { available } = await authApi.checkEmail(form.email.trim())
    if (available) checked.email = 'ok'
    else errors.email = '이미 가입한 이메일이에요'
  } catch {
    // 중복 확인이 안 되면 가입 요청에서 다시 걸러진다
  }
}
async function checkNickname() {
  checked.nickname = ''
  if (!form.nickname || !validateNickname()) return
  try {
    const { available } = await memberApi.checkNickname(form.nickname)
    if (available) checked.nickname = 'ok'
    else errors.nickname = '이미 쓰고 있는 닉네임이에요'
  } catch {
    // 위와 같다
  }
}

async function submit() {
  errors.form = ''
  const ok = [validateEmail(), validatePassword(), validatePasswordAgain(), validateNickname()].every(Boolean)
  const missing = AGREEMENTS.filter((a) => a.required && !agreed[a.code])
  errors.agreements = missing.length ? '필수 항목에 동의해 주세요' : ''
  if (!ok || missing.length) return

  sending.value = true
  try {
    await authApi.join({
      email: form.email.trim(),
      password: form.password,
      nickname: form.nickname,
      agreements: AGREEMENTS.map((a) => ({ code: a.code, agreed: agreed[a.code] })),
    })
    await auth.login(form.email.trim(), form.password)
    toast.ok('가입했어요. 여행 성향을 알려 주세요')
    router.push({ name: 'mypage', query: { setup: '1' } })
  } catch (e) {
    if (e.code === 'EMAIL_DUPLICATED') errors.email = e.message
    else if (e.code === 'NICKNAME_DUPLICATED') errors.nickname = e.message
    else errors.form = e.message
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <h1 class="mm-title mb-4">회원가입</h1>
    <form novalidate @submit.prevent="submit">
      <div class="mb-3">
        <label class="form-label" for="join-email">이메일</label>
        <input id="join-email" v-model="form.email" type="email" class="form-control" :class="{ 'is-invalid': errors.email }"
          autocomplete="email" aria-describedby="join-email-msg" @blur="checkEmail" @input="checked.email = ''" />
        <div id="join-email-msg" class="small mt-1" :class="errors.email ? 'text-danger' : 'text-ok'">
          {{ errors.email || (checked.email === 'ok' ? '쓸 수 있는 이메일이에요' : '') }}
        </div>
      </div>
      <div class="mb-3">
        <label class="form-label" for="join-password">비밀번호</label>
        <input id="join-password" v-model="form.password" type="password" class="form-control" :class="{ 'is-invalid': errors.password }"
          autocomplete="new-password" aria-describedby="join-password-msg" @blur="form.password && validatePassword()" />
        <div id="join-password-msg" class="small mt-1" :class="errors.password ? 'text-danger' : 'text-secondary'">
          {{ errors.password || '8~20자, 영문·숫자·특수문자를 모두 넣어 주세요' }}
        </div>
      </div>
      <div class="mb-3">
        <label class="form-label" for="join-password-again">비밀번호 확인</label>
        <input id="join-password-again" v-model="form.passwordAgain" type="password" class="form-control" :class="{ 'is-invalid': errors.passwordAgain }"
          autocomplete="new-password" aria-describedby="join-password-again-msg" @blur="form.passwordAgain && validatePasswordAgain()" />
        <div id="join-password-again-msg" class="small mt-1 text-danger">{{ errors.passwordAgain }}</div>
      </div>
      <div class="mb-4">
        <label class="form-label" for="join-nickname">닉네임</label>
        <input id="join-nickname" v-model="form.nickname" type="text" class="form-control" :class="{ 'is-invalid': errors.nickname }"
          maxlength="12" autocomplete="nickname" aria-describedby="join-nickname-msg" @blur="checkNickname" @input="checked.nickname = ''" />
        <div id="join-nickname-msg" class="small mt-1" :class="errors.nickname ? 'text-danger' : checked.nickname === 'ok' ? 'text-ok' : 'text-secondary'">
          {{ errors.nickname || (checked.nickname === 'ok' ? '쓸 수 있는 닉네임이에요' : '2~12자, 한글·영문·숫자') }}
        </div>
      </div>

      <fieldset class="agree mb-3">
        <legend class="visually-hidden">약관 동의</legend>
        <div class="form-check agree-all">
          <input id="agree-all" v-model="allAgreed" class="form-check-input" type="checkbox" />
          <label class="form-check-label fw-bold" for="agree-all">모두 동의</label>
        </div>
        <div v-for="a in AGREEMENTS" :key="a.code" class="form-check">
          <input :id="`agree-${a.code}`" v-model="agreed[a.code]" class="form-check-input" type="checkbox" />
          <label class="form-check-label" :for="`agree-${a.code}`">
            {{ a.label }} <span class="text-secondary">({{ a.required ? '필수' : '선택' }})</span>
          </label>
        </div>
        <p v-if="errors.agreements" class="text-danger small mt-2 mb-0" role="alert">{{ errors.agreements }}</p>
      </fieldset>

      <p v-if="errors.form" class="text-danger small" role="alert">{{ errors.form }}</p>
      <button type="submit" class="btn btn-coral w-100" :disabled="sending">가입하기</button>
    </form>
    <SocialButtons />
    <p class="mt-4 mb-0 text-secondary small">이미 회원이라면 <RouterLink to="/login">로그인</RouterLink></p>
  </AuthLayout>
</template>

<style scoped>
.text-ok { color: var(--mm-success-dark); }
.agree { border: 1px solid var(--mm-line); border-radius: var(--mm-r-md); padding: var(--mm-sp-4); display: grid; gap: var(--mm-sp-2); }
.agree-all { padding-bottom: var(--mm-sp-2); border-bottom: 1px solid var(--mm-line); }
</style>
