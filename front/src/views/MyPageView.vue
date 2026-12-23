<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AvatarImage from '@/components/AvatarImage.vue'
import BaseModal from '@/components/BaseModal.vue'
import BlockList from '@/components/BlockList.vue'
import { memberApi } from '@/api'
import { passwordApi } from '@/api/account'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { GENDERS, INTERESTS, PACES, gradeLabel, socialProviderLabel } from '@/utils/codes'
import { PASSWORD_HINT, checkNewPassword } from '@/utils/password'

const auth = useAuthStore()
const toast = useToastStore()
const route = useRoute()
const router = useRouter()

const me = ref(null)
const loadError = ref('')

const info = reactive({ nickname: '', aboutMe: '', error: '', sending: false })
const travel = reactive({ gender: '', birthYear: '', pace: 3, interests: [], preferredStartTime: '', smoking: '', error: '', sending: false })
const pw = reactive({ current: '', password: '', again: '', error: '', sending: false })
const withdraw = reactive({ open: false, confirmText: '', error: '', sending: false })
const photo = reactive({ error: '', sending: false })
const photoInput = ref(null)
const MAX_PHOTO_BYTES = 5 * 1024 * 1024

const thisYear = new Date().getFullYear()

async function load() {
  loadError.value = ''
  try {
    const res = await memberApi.me()
    me.value = res
    info.nickname = res.nickname || ''
    info.aboutMe = res.aboutMe || ''
    const t = res.travelProfile
    if (t) {
      travel.gender = t.gender || ''
      travel.birthYear = t.birthYear || ''
      travel.pace = t.pace || 3
      travel.interests = [...(t.interests || [])]
      travel.preferredStartTime = (t.preferredStartTime || '').slice(0, 5)
      travel.smoking = t.smoking == null ? '' : String(t.smoking)
    } else {
      // 성향을 아직 안 넣었어도 가입 때 받은 성별·출생연도는 채워 둔다. 비워 두면 저장할 때 지워진다
      travel.gender = res.gender || ''
      travel.birthYear = res.birthYear || ''
    }
  } catch (e) {
    loadError.value = e.message
  }
}
onMounted(load)

const hasPhoto = () => !!me.value?.profileImageUrl && !me.value.profileImageUrl.endsWith('/default.png')

function applyPhoto(url) {
  me.value = { ...me.value, profileImageUrl: url }
  auth.setMember({ ...auth.member, profileImageUrl: url })
}

/** 고르자마자 올린다 (A10). 서버도 같은 규칙으로 다시 본다. */
async function uploadPhoto(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  photo.error = ''
  if (!['image/jpeg', 'image/png'].includes(file.type)) {
    photo.error = 'JPG 또는 PNG 사진을 올려 주세요'
    return
  }
  if (file.size > MAX_PHOTO_BYTES) {
    photo.error = '사진은 5MB 이하로 올려 주세요'
    return
  }
  photo.sending = true
  try {
    const res = await memberApi.uploadProfileImage(file)
    applyPhoto(res.profileImageUrl)
    toast.ok('프로필 사진을 바꿨어요')
  } catch (e) {
    photo.error = e.message
  } finally {
    photo.sending = false
  }
}

async function deletePhoto() {
  photo.error = ''
  photo.sending = true
  try {
    const res = await memberApi.deleteProfileImage()
    applyPhoto(res.profileImageUrl)
    toast.ok('프로필 사진을 지웠어요')
  } catch (e) {
    photo.error = e.message
  } finally {
    photo.sending = false
  }
}

async function saveInfo() {
  info.error = ''
  info.sending = true
  try {
    const res = await memberApi.updateMe({ nickname: info.nickname, aboutMe: info.aboutMe })
    me.value = res
    auth.setMember({ ...auth.member, nickname: res.nickname })
    toast.ok('내 정보를 저장했어요')
  } catch (e) {
    info.error = e.message
  } finally {
    info.sending = false
  }
}

function toggleInterest(code) {
  const i = travel.interests.indexOf(code)
  if (i >= 0) travel.interests.splice(i, 1)
  else travel.interests.push(code)
}

async function saveTravel() {
  travel.error = ''
  if (!travel.interests.length) {
    travel.error = '관심사를 하나 이상 골라 주세요'
    return
  }
  if (travel.birthYear && (travel.birthYear < 1900 || travel.birthYear > thisYear)) {
    travel.error = '출생연도를 확인해 주세요'
    return
  }
  travel.sending = true
  try {
    await memberApi.saveTravelProfile({
      gender: travel.gender || null,
      birthYear: travel.birthYear || null,
      pace: travel.pace,
      interests: travel.interests,
      preferredStartTime: travel.preferredStartTime || null,
      smoking: travel.smoking === '' ? null : travel.smoking === 'true',
    })
    toast.ok('여행 성향을 저장했어요')
    if (route.query.setup) router.replace({ name: 'home' })
    else load()
  } catch (e) {
    travel.error = e.message
  } finally {
    travel.sending = false
  }
}

/** 비밀번호 바꾸기 (A13). 소셜로만 가입해 비밀번호가 없으면 지금 비밀번호 없이 새로 정한다. */
async function savePassword() {
  pw.error = me.value.hasPassword && !pw.current ? '지금 비밀번호를 넣어 주세요' : checkNewPassword(pw.password, pw.again)
  if (pw.error) return
  pw.sending = true
  try {
    await passwordApi.change(me.value.hasPassword ? pw.current : null, pw.password)
    toast.ok(me.value.hasPassword ? '비밀번호를 바꿨어요' : '비밀번호를 정했어요. 이제 이메일로도 로그인할 수 있어요')
    me.value = { ...me.value, hasPassword: true }
    Object.assign(pw, { current: '', password: '', again: '' })
  } catch (e) {
    pw.error = e.message
  } finally {
    pw.sending = false
  }
}

function openWithdraw() {
  withdraw.open = true
  withdraw.confirmText = ''
  withdraw.error = ''
}

async function submitWithdraw() {
  withdraw.error = ''
  withdraw.sending = true
  try {
    await memberApi.withdraw(withdraw.confirmText.trim())
    auth.clear()
    toast.ok('탈퇴했어요. 그동안 함께해 주셔서 고마워요')
    router.push('/')
  } catch (e) {
    const d = e.data?.details || e.data || {}
    withdraw.error = e.code === 'WITHDRAW_BLOCKED' && (d.acceptedCount != null || d.pendingCount != null)
      ? `${e.message} (확정 동행 ${d.acceptedCount ?? 0}건, 대기 중인 요청 ${d.pendingCount ?? 0}건)`
      : e.message
  } finally {
    withdraw.sending = false
  }
}
</script>

<template>
  <div class="mm-page narrow">
    <h1 class="mm-title mb-4">내 정보</h1>

    <div v-if="loadError" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ loadError }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <template v-else-if="me">
      <div v-if="route.query.setup || me.needsTravelProfile" class="notice mb-4" role="status">
        <i class="bi bi-compass" aria-hidden="true"></i>
        여행 성향을 저장하면 속도와 관심사가 맞는 동행을 추천받을 수 있어요.
      </div>

      <section class="mm-card p-4 mb-4" aria-labelledby="sec-travel">
        <h2 id="sec-travel" class="mm-title fs-5 mb-3">여행 성향</h2>
        <form novalidate @submit.prevent="saveTravel">
          <div class="mb-4">
            <label class="form-label" for="travel-pace">여행 속도 <span class="pace-now">{{ PACES[travel.pace - 1].label }}</span></label>
            <input id="travel-pace" v-model.number="travel.pace" type="range" class="form-range" min="1" max="5" step="1" />
            <div class="d-flex justify-content-between small text-secondary"><span>여유롭게</span><span>부지런히</span></div>
          </div>

          <fieldset class="mb-4">
            <legend class="form-label fs-6">관심사 <span class="text-secondary">(하나 이상)</span></legend>
            <div class="d-flex flex-wrap gap-2">
              <button v-for="i in INTERESTS" :key="i.code" type="button" class="btn btn-sm rounded-pill"
                :class="travel.interests.includes(i.code) ? 'bg-ink' : 'mm-btn-quiet'"
                :aria-pressed="travel.interests.includes(i.code)" @click="toggleInterest(i.code)">{{ i.label }}</button>
            </div>
          </fieldset>

          <div class="row g-3 mb-3">
            <div class="col-sm-6">
              <label class="form-label" for="travel-start">선호하는 시작 시간 <span class="text-secondary">(선택)</span></label>
              <input id="travel-start" v-model="travel.preferredStartTime" type="time" class="form-control" />
            </div>
            <div class="col-sm-6">
              <label class="form-label" for="travel-smoking">흡연 <span class="text-secondary">(선택)</span></label>
              <select id="travel-smoking" v-model="travel.smoking" class="form-select">
                <option value="">알리지 않음</option>
                <option value="false">비흡연</option>
                <option value="true">흡연</option>
              </select>
            </div>
            <div class="col-sm-6">
              <label class="form-label" for="travel-gender">성별 <span class="text-secondary">(선택)</span></label>
              <select id="travel-gender" v-model="travel.gender" class="form-select">
                <option value="">알리지 않음</option>
                <option v-for="g in GENDERS" :key="g.code" :value="g.code">{{ g.label }}</option>
              </select>
            </div>
            <div class="col-sm-6">
              <label class="form-label" for="travel-birth">출생연도 <span class="text-secondary">(선택)</span></label>
              <input id="travel-birth" v-model.number="travel.birthYear" type="number" class="form-control" min="1900" :max="thisYear" placeholder="예: 1998" />
            </div>
          </div>
          <p class="small text-secondary">성별과 출생연도는 상대가 조건을 걸었을 때 맞는지 확인하는 데만 쓰고, 다른 회원에게 그대로 보여 주지 않아요.</p>
          <p class="small text-secondary">추천 점수는 여행 성향과 찾을 때 넣은 조건, 일정으로 계산해요. 평점·등급·마일리지는 점수에 넣지 않아요.</p>
          <p v-if="travel.error" class="text-danger small" role="alert">{{ travel.error }}</p>
          <button type="submit" class="btn btn-coral" :disabled="travel.sending">여행 성향 저장</button>
        </form>
      </section>

      <section class="mm-card p-4 mb-4" aria-labelledby="sec-password">
        <h2 id="sec-password" class="mm-title fs-5 mb-2">비밀번호</h2>
        <p v-if="!me.hasPassword" class="text-secondary small">
          {{ me.socialProviders.map(socialProviderLabel).join(', ') || '소셜' }} 로그인으로 가입해서 아직 비밀번호가 없어요.
          <template v-if="me.email">비밀번호를 정하면 이메일로도 로그인할 수 있어요.</template>
        </p>
        <form novalidate @submit.prevent="savePassword">
          <input type="email" class="visually-hidden" :value="me.email || ''" autocomplete="username" tabindex="-1" aria-hidden="true" readonly />
          <div v-if="me.hasPassword" class="mb-3">
            <label class="form-label" for="pw-current">지금 비밀번호</label>
            <input id="pw-current" v-model="pw.current" type="password" class="form-control" autocomplete="current-password" />
          </div>
          <div class="row g-3 mb-3">
            <div class="col-sm-6">
              <label class="form-label" for="pw-new">새 비밀번호</label>
              <input id="pw-new" v-model="pw.password" type="password" class="form-control" autocomplete="new-password" aria-describedby="pw-new-msg" />
            </div>
            <div class="col-sm-6">
              <label class="form-label" for="pw-again">새 비밀번호 확인</label>
              <input id="pw-again" v-model="pw.again" type="password" class="form-control" autocomplete="new-password" />
            </div>
          </div>
          <div id="pw-new-msg" class="form-text mb-3">{{ PASSWORD_HINT }}</div>
          <p v-if="pw.error" class="text-danger small" role="alert">{{ pw.error }}</p>
          <button type="submit" class="btn mm-btn-quiet" :disabled="pw.sending">{{ me.hasPassword ? '비밀번호 바꾸기' : '비밀번호 정하기' }}</button>
        </form>
      </section>

      <section class="mm-card p-4 mb-4" aria-labelledby="sec-info">
        <h2 id="sec-info" class="mm-title fs-5 mb-3">프로필</h2>
        <div class="photo mb-4">
          <AvatarImage :url="me.profileImageUrl" :name="me.nickname" :size="72" />
          <div>
            <div class="d-flex flex-wrap gap-2">
              <button type="button" class="btn btn-sm mm-btn-quiet" :disabled="photo.sending" @click="photoInput.click()">
                {{ hasPhoto() ? '사진 바꾸기' : '사진 올리기' }}
              </button>
              <button v-if="hasPhoto()" type="button" class="btn btn-sm btn-link text-secondary text-decoration-none" :disabled="photo.sending" @click="deletePhoto">사진 지우기</button>
            </div>
            <input ref="photoInput" type="file" class="visually-hidden" accept="image/jpeg,image/png" aria-label="프로필 사진 파일" tabindex="-1" @change="uploadPhoto" />
            <p class="small mt-2 mb-0" :class="photo.error ? 'text-danger' : 'text-secondary'" :role="photo.error ? 'alert' : null">
              {{ photo.error || 'JPG·PNG, 5MB 이하' }}
            </p>
          </div>
        </div>
        <dl class="facts">
          <div><dt>이메일</dt><dd>{{ me.email || '없음' }}</dd></div>
          <div v-if="me.socialProviders.length"><dt>연결된 로그인</dt><dd>{{ me.socialProviders.map(socialProviderLabel).join(', ') }}</dd></div>
          <div><dt>등급</dt><dd>{{ gradeLabel(me.grade) }}</dd></div>
          <div><dt>받은 평가</dt><dd>{{ me.reviewCount }}건</dd></div>
          <div><dt>마일리지</dt><dd>{{ me.totalMileage.toLocaleString() }}</dd></div>
          <div><dt>여행 기록</dt><dd><RouterLink to="/passport/map">내 여행 지도 보기</RouterLink></dd></div>
        </dl>
        <form novalidate @submit.prevent="saveInfo">
          <div class="mb-3">
            <label class="form-label" for="info-nickname">닉네임</label>
            <input id="info-nickname" v-model="info.nickname" type="text" class="form-control" maxlength="12" />
            <div class="form-text">2~12자, 한글·영문·숫자</div>
          </div>
          <div class="mb-3">
            <label class="form-label" for="info-about">자기소개 <span class="text-secondary">(선택)</span></label>
            <textarea id="info-about" v-model="info.aboutMe" class="form-control" rows="3" maxlength="300"></textarea>
            <div class="form-text text-end">{{ info.aboutMe.length }} / 300</div>
          </div>
          <p v-if="info.error" class="text-danger small" role="alert">{{ info.error }}</p>
          <button type="submit" class="btn mm-btn-quiet" :disabled="info.sending">프로필 저장</button>
        </form>
      </section>

      <BlockList />

      <section class="mm-card p-4" aria-labelledby="sec-leave">
        <h2 id="sec-leave" class="mm-title fs-5 mb-2">회원 탈퇴</h2>
        <p class="text-secondary small">탈퇴하면 이메일·닉네임·프로필이 지워지고 되돌릴 수 없어요. 확정된 동행이나 대기 중인 요청이 있으면 먼저 정리해야 해요.</p>
        <button type="button" class="btn btn-outline-danger btn-sm" @click="openWithdraw">회원 탈퇴</button>
      </section>
    </template>

    <div v-else aria-busy="true" aria-label="내 정보를 불러오는 중">
      <div class="mm-card p-4 mb-4"><div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line"></div><div class="mm-skel mm-skel-line w-75"></div></div>
      <div class="mm-card p-4"><div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line"></div></div>
    </div>

    <BaseModal v-if="withdraw.open" title="회원 탈퇴" @close="withdraw.open = false">
      <form novalidate @submit.prevent="submitWithdraw">
        <p>탈퇴하면 계정을 되살릴 수 없어요. 계속하려면 아래에 <strong>탈퇴</strong>라고 입력해 주세요.</p>
        <label class="visually-hidden" for="withdraw-text">확인 문구</label>
        <input id="withdraw-text" v-model="withdraw.confirmText" type="text" class="form-control mb-3" placeholder="탈퇴" autocomplete="off" />
        <p v-if="withdraw.error" class="text-danger small" role="alert">{{ withdraw.error }}</p>
        <div class="d-flex justify-content-end gap-2">
          <button type="button" class="btn mm-btn-quiet" @click="withdraw.open = false">닫기</button>
          <button type="submit" class="btn btn-danger" :disabled="withdraw.sending || withdraw.confirmText.trim() !== '탈퇴'">탈퇴하기</button>
        </div>
      </form>
    </BaseModal>
  </div>
</template>

<style scoped>
.narrow { max-width: 680px; }
.notice { background: var(--mm-coral-tint); color: var(--mm-coral-darker); border-radius: var(--mm-r-md); padding: var(--mm-sp-3) var(--mm-sp-4); font-size: var(--mm-fs-sm); display: flex; gap: var(--mm-sp-2); }
.pace-now { margin-left: var(--mm-sp-2); font-weight: 700; color: var(--mm-coral-dark); }
.form-range::-webkit-slider-thumb { background: var(--mm-coral-dark); }
.form-range::-moz-range-thumb { background: var(--mm-coral-dark); }
.form-range:focus::-webkit-slider-thumb { box-shadow: 0 0 0 0.2rem rgba(255, 107, 74, 0.3); }
.photo { display: flex; align-items: center; gap: var(--mm-sp-4); }
.facts { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--mm-sp-3); margin-bottom: var(--mm-sp-5); }
.facts dt { font-size: var(--mm-fs-xs); font-weight: 400; color: var(--mm-muted); }
.facts dd { margin: 0; font-weight: 600; color: var(--mm-ink); overflow-wrap: anywhere; }
</style>
