<script setup>
import { computed, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import EntryLayout from '@/components/EntryLayout.vue'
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

// 이메일 인증 (A18, A19). step: '' 보내기 전, 'sent' 인증번호 입력 중, 'done' 인증함
const verify = reactive({ step: '', code: '', error: '', busy: false, expiresAt: 0, resendAt: 0 })
// 남은 시간을 보여 주려고 인증번호를 기다리는 동안만 1초마다 갱신한다
const now = ref(Date.now())
let ticker = null
function startTicker() {
  now.value = Date.now()
  if (!ticker) ticker = setInterval(() => (now.value = Date.now()), 1000)
}
function stopTicker() {
  clearInterval(ticker)
  ticker = null
}
onUnmounted(stopTicker)

const secondsLeft = (until) => Math.max(0, Math.ceil((until - now.value) / 1000))
const codeTimeLeft = computed(() => {
  const left = secondsLeft(verify.expiresAt)
  return `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`
})
const resendWait = computed(() => secondsLeft(verify.resendAt))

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

function resetVerify() {
  Object.assign(verify, { step: '', code: '', error: '', busy: false, expiresAt: 0, resendAt: 0 })
  stopTicker()
}
/** 이메일을 고치면 중복 확인과 인증을 처음부터 다시 한다. */
function onEmailInput() {
  checked.email = ''
  if (verify.step) resetVerify()
}

async function sendCode() {
  if (verify.busy || !validateEmail()) return
  verify.busy = true
  verify.error = ''
  try {
    const res = await authApi.sendEmailCode(form.email.trim())
    verify.step = 'sent'
    verify.code = ''
    verify.expiresAt = Date.now() + res.expiresInSeconds * 1000
    verify.resendAt = Date.now() + res.resendAfterSeconds * 1000
    startTicker()
    toast.ok('인증 메일을 보냈어요')
  } catch (e) {
    if (e.code === 'EMAIL_SEND_TOO_OFTEN') {
      // 방금 보낸 메일이 있다. 그 번호를 넣을 수 있게 입력칸을 열어 둔다
      verify.resendAt = Date.now() + (e.data.retryAfterSeconds || 60) * 1000
      if (!verify.step) {
        verify.step = 'sent'
        verify.expiresAt = 0
      }
      verify.error = e.message
      startTicker()
    } else if (verify.step === 'sent') verify.error = e.message
    else errors.email = e.message
  } finally {
    verify.busy = false
  }
}

async function confirmCode() {
  if (verify.busy) return
  if (!/^\d{6}$/.test(verify.code)) {
    verify.error = '인증번호는 숫자 6자리예요'
    return
  }
  verify.busy = true
  verify.error = ''
  try {
    await authApi.verifyEmail(form.email.trim(), verify.code)
    verify.step = 'done'
    errors.email = ''
    stopTicker()
  } catch (e) {
    verify.error = e.message
  } finally {
    verify.busy = false
  }
}

async function submit() {
  errors.form = ''
  const ok = [validateEmail(), validatePassword(), validatePasswordAgain(), validateNickname()].every(Boolean)
  if (ok && verify.step !== 'done') errors.email = '이메일 인증을 해 주세요'
  const missing = AGREEMENTS.filter((a) => a.required && !agreed[a.code])
  errors.agreements = missing.length ? '필수 항목에 동의해 주세요' : ''
  if (!ok || verify.step !== 'done' || missing.length) return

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
    else if (e.code === 'EMAIL_NOT_VERIFIED') {
      // 인증한 지 오래됐거나 서버가 다시 떴다
      resetVerify()
      errors.email = '이메일 인증이 만료됐어요. 다시 인증해 주세요'
    }
    else if (e.code === 'NICKNAME_DUPLICATED') errors.nickname = e.message
    else errors.form = e.message
  } finally {
    sending.value = false
  }
}
const visible = ref({})
</script>

<template>
  <EntryLayout join>
    <form novalidate @submit.prevent="submit">
      <div class="mb-3">
        <label class="form-label" for="join-email">이메일</label>
        <div class="d-flex gap-2">
          <input id="join-email" v-model="form.email" type="email" placeholder="name@example.com" class="form-control" :class="{ 'is-invalid': errors.email }"
            autocomplete="email" aria-describedby="join-email-msg" :readonly="verify.step === 'done'"
            @blur="verify.step !== 'done' && checkEmail()" @input="onEmailInput" />
          <button v-if="verify.step === 'done'" type="button" class="btn btn-light flex-shrink-0" @click="resetVerify">변경</button>
          <button v-else type="button" class="btn btn-outline-coral flex-shrink-0"
            :disabled="verify.busy || (verify.step === 'sent' && resendWait > 0)" @click="sendCode">
            {{ verify.step === 'sent' ? (resendWait > 0 ? `다시 보내기 ${resendWait}초` : '다시 보내기') : '인증 메일 받기' }}
          </button>
        </div>
        <div id="join-email-msg" class="small mt-1" :class="errors.email ? 'text-danger' : 'text-ok'" aria-live="polite">
          {{ errors.email || (verify.step === 'done' ? '이메일을 인증했어요' : checked.email === 'ok' ? '쓸 수 있는 이메일이에요' : '') }}
        </div>
      </div>
      <div v-if="verify.step === 'sent'" class="mb-3">
        <label class="form-label" for="join-email-code">인증번호</label>
        <div class="d-flex gap-2">
          <input id="join-email-code" v-model.trim="verify.code" type="text" class="form-control" :class="{ 'is-invalid': verify.error }"
            inputmode="numeric" maxlength="6" autocomplete="one-time-code" aria-describedby="join-email-code-msg"
            @keydown.enter.prevent="confirmCode" />
          <button type="button" class="btn btn-outline-coral flex-shrink-0" :disabled="verify.busy" @click="confirmCode">확인</button>
        </div>
        <div id="join-email-code-msg" class="small mt-1" :class="verify.error ? 'text-danger' : 'text-secondary'" aria-live="polite">
          {{ verify.error || (verify.expiresAt
            ? (secondsLeft(verify.expiresAt) > 0 ? `메일로 보낸 숫자 6자리를 입력해 주세요 (남은 시간 ${codeTimeLeft})` : '인증번호가 만료됐어요. 다시 받아 주세요')
            : '메일로 보낸 숫자 6자리를 입력해 주세요') }}
        </div>
      </div>
      <div class="mb-3">
        <label class="form-label" for="join-password">비밀번호</label>
        <div class="secret">
          <input id="join-password" v-model="form.password" :type="visible['join-password'] ? 'text' : 'password'" placeholder="비밀번호를 입력해 주세요" class="form-control" :class="{ 'is-invalid': errors.password }"
          autocomplete="new-password" aria-describedby="join-password-msg" @blur="form.password && validatePassword()" />
          <button type="button" aria-label="비밀번호 표시" :aria-pressed="!!visible['join-password']" @click="visible['join-password'] = !visible['join-password']">
            <i class="bi" :class="visible['join-password'] ? 'bi-eye-slash' : 'bi-eye'" aria-hidden="true"></i>
          </button>
        </div>
        <div id="join-password-msg" class="small mt-1" :class="errors.password ? 'text-danger' : 'text-secondary'">
          {{ errors.password || '8~20자, 영문·숫자·특수문자를 모두 넣어 주세요' }}
        </div>
      </div>
      <div class="mb-3">
        <label class="form-label" for="join-password-again">비밀번호 확인</label>
        <div class="secret">
          <input id="join-password-again" v-model="form.passwordAgain" :type="visible['join-password-again'] ? 'text' : 'password'" placeholder="비밀번호를 다시 입력해 주세요" class="form-control" :class="{ 'is-invalid': errors.passwordAgain }"
          autocomplete="new-password" aria-describedby="join-password-again-msg" @blur="form.passwordAgain && validatePasswordAgain()" />
          <button type="button" aria-label="비밀번호 확인란 표시" :aria-pressed="!!visible['join-password-again']" @click="visible['join-password-again'] = !visible['join-password-again']">
            <i class="bi" :class="visible['join-password-again'] ? 'bi-eye-slash' : 'bi-eye'" aria-hidden="true"></i>
          </button>
        </div>
        <div id="join-password-again-msg" class="small mt-1 text-danger">{{ errors.passwordAgain }}</div>
      </div>
      <div class="mb-4">
        <label class="form-label" for="join-nickname">닉네임</label>
        <input id="join-nickname" placeholder="여행에서 사용할 닉네임" v-model="form.nickname" type="text" class="form-control" :class="{ 'is-invalid': errors.nickname }"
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
      <button type="submit" class="btn btn-coral w-100" :disabled="sending">{{ sending ? '가입 중…' : '가입하기' }}</button>
    </form>
    <SocialButtons />
  </EntryLayout>
</template>

<style scoped>
.text-ok { color: var(--mm-success-dark); }
.agree { background: #f5f8fb; font-size: 14px; border-radius: var(--mm-r-md); padding: var(--mm-sp-4); display: grid; gap: var(--mm-sp-2); }
.agree-all { padding-bottom: var(--mm-sp-2); border-bottom: 1px solid var(--mm-line); }
</style>
