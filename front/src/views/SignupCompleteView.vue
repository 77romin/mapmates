<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import AuthLayout from '@/components/AuthLayout.vue'
import { memberApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { AGREEMENTS, GENDERS } from '@/utils/codes'

/** 소셜 로그인으로 처음 온 회원이 닉네임과 약관을 채우는 화면 (S17-1, A17). */
const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()

const NICKNAME = /^[가-힣A-Za-z0-9]{2,12}$/
const thisYear = new Date().getFullYear()

const form = reactive({ nickname: '', gender: '', birthYear: '' })
const agreed = reactive(Object.fromEntries(AGREEMENTS.map((a) => [a.code, false])))
const errors = reactive({ nickname: '', birthYear: '', agreements: '', form: '' })
const nicknameOk = ref(false)
const sending = ref(false)

const allAgreed = computed({
  get: () => AGREEMENTS.every((a) => agreed[a.code]),
  set: (value) => AGREEMENTS.forEach((a) => (agreed[a.code] = value)),
})

function validateNickname() {
  errors.nickname = NICKNAME.test(form.nickname) ? '' : '2~12자, 한글·영문·숫자로 써 주세요'
  return !errors.nickname
}
function validateBirthYear() {
  const y = form.birthYear
  errors.birthYear = y === '' || (Number.isInteger(y) && y >= 1900 && y <= thisYear) ? '' : '출생연도를 확인해 주세요'
  return !errors.birthYear
}

async function checkNickname() {
  nicknameOk.value = false
  if (!form.nickname || !validateNickname()) return
  try {
    const { available } = await memberApi.checkNickname(form.nickname)
    if (available) nicknameOk.value = true
    else errors.nickname = '이미 쓰고 있는 닉네임이에요'
  } catch {
    // 중복 확인이 안 되면 저장할 때 다시 걸러진다
  }
}

async function submit() {
  errors.form = ''
  const ok = [validateNickname(), validateBirthYear()].every(Boolean)
  const missing = AGREEMENTS.filter((a) => a.required && !agreed[a.code])
  errors.agreements = missing.length ? '필수 항목에 동의해 주세요' : ''
  if (!ok || missing.length) return

  sending.value = true
  try {
    const res = await memberApi.signup({
      nickname: form.nickname,
      gender: form.gender || null,
      birthYear: form.birthYear || null,
      agreements: AGREEMENTS.map((a) => ({ code: a.code, agreed: agreed[a.code] })),
    })
    auth.setMember({ ...auth.member, nickname: res.nickname, needsProfile: false })
    toast.ok('가입했어요. 여행 성향을 알려 주세요')
    router.replace(res.needsTravelProfile ? { name: 'mypage', query: { setup: '1' } } : { name: 'home' })
  } catch (e) {
    if (e.code === 'SIGNUP_ALREADY_DONE') {
      // 다른 창에서 이미 마무리했다
      await auth.refresh()
      router.replace({ name: 'home' })
    } else if (e.code === 'NICKNAME_DUPLICATED') errors.nickname = e.message
    else errors.form = e.message
  } finally {
    sending.value = false
  }
}

async function logout() {
  await auth.logout()
  router.replace({ name: 'login' })
}
</script>

<template>
  <AuthLayout>
    <h1 class="mm-title mb-2">가입 마무리</h1>
    <p class="text-secondary small mb-4">닉네임을 정하고 약관에 동의하면 바로 시작할 수 있어요.</p>
    <form novalidate @submit.prevent="submit">
      <div class="mb-3">
        <label class="form-label" for="signup-nickname">닉네임</label>
        <input id="signup-nickname" v-model="form.nickname" type="text" class="form-control" :class="{ 'is-invalid': errors.nickname }"
          maxlength="12" autocomplete="nickname" aria-describedby="signup-nickname-msg" @blur="checkNickname" @input="nicknameOk = false" />
        <div id="signup-nickname-msg" class="small mt-1" :class="errors.nickname ? 'text-danger' : nicknameOk ? 'text-ok' : 'text-secondary'">
          {{ errors.nickname || (nicknameOk ? '쓸 수 있는 닉네임이에요' : '2~12자, 한글·영문·숫자') }}
        </div>
      </div>
      <div class="row g-3 mb-4">
        <div class="col-6">
          <label class="form-label" for="signup-gender">성별 <span class="text-secondary">(선택)</span></label>
          <select id="signup-gender" v-model="form.gender" class="form-select">
            <option value="">알리지 않음</option>
            <option v-for="g in GENDERS" :key="g.code" :value="g.code">{{ g.label }}</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label" for="signup-birth">출생연도 <span class="text-secondary">(선택)</span></label>
          <input id="signup-birth" v-model.number="form.birthYear" type="number" class="form-control" :class="{ 'is-invalid': errors.birthYear }"
            min="1900" :max="thisYear" placeholder="예: 1998" aria-describedby="signup-birth-msg" />
        </div>
        <div v-if="errors.birthYear" id="signup-birth-msg" class="col-12 small text-danger mt-1">{{ errors.birthYear }}</div>
      </div>

      <fieldset class="agree mb-3">
        <legend class="visually-hidden">약관 동의</legend>
        <div class="form-check agree-all">
          <input id="signup-agree-all" v-model="allAgreed" class="form-check-input" type="checkbox" />
          <label class="form-check-label fw-bold" for="signup-agree-all">모두 동의</label>
        </div>
        <div v-for="a in AGREEMENTS" :key="a.code" class="form-check">
          <input :id="`signup-agree-${a.code}`" v-model="agreed[a.code]" class="form-check-input" type="checkbox" />
          <label class="form-check-label" :for="`signup-agree-${a.code}`">
            {{ a.label }} <span class="text-secondary">({{ a.required ? '필수' : '선택' }})</span>
          </label>
        </div>
        <p v-if="errors.agreements" class="text-danger small mt-2 mb-0" role="alert">{{ errors.agreements }}</p>
      </fieldset>

      <p v-if="errors.form" class="text-danger small" role="alert">{{ errors.form }}</p>
      <button type="submit" class="btn btn-coral w-100" :disabled="sending">시작하기</button>
    </form>
    <p class="mt-4 mb-0 text-secondary small">
      다른 계정으로 들어오려면 <button type="button" class="btn btn-link btn-sm p-0 align-baseline" @click="logout">로그아웃</button>
    </p>
  </AuthLayout>
</template>

<style scoped>
.text-ok { color: var(--mm-success-dark); }
.agree { border: 1px solid var(--mm-line); border-radius: var(--mm-r-md); padding: var(--mm-sp-4); display: grid; gap: var(--mm-sp-2); }
.agree-all { padding-bottom: var(--mm-sp-2); border-bottom: 1px solid var(--mm-line); }
</style>
