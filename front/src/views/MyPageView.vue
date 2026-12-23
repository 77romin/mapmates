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

const panel = ref('travel')
const sections = [
  { key: 'travel', label: '여행 성향', icon: 'compass' },
  { key: 'profile', label: '프로필 수정', icon: 'person' },
  { key: 'account', label: '계정 관리', icon: 'shield-lock' },
]
const icons = {
  PHOTOGRAPHY: 'camera', FOOD: 'egg-fried', NATURE: 'tree', CULTURE: 'bank', SHOPPING: 'bag',
  ACTIVITY: 'bicycle', CAFE: 'cup-hot', NIGHTLIFE: 'moon-stars', RELAXATION: 'sun',
}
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
    <h1 class="visually-hidden">마이페이지</h1>

    <div v-if="loadError" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ loadError }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <template v-else-if="me">
      <div :class="['layout', { setup: route.query.setup && panel === 'travel' }]">
        <aside>
          <div class="identity">
            <div class="landscape"></div>
            <div class="portrait"><AvatarImage :url="me.profileImageUrl" :name="me.nickname" :size="78" /></div>
            <div class="name">{{ me.nickname }} <span>{{ gradeLabel(me.grade) }}</span></div>
            <p v-if="me.aboutMe" class="bio">{{ me.aboutMe }}</p>
            <dl class="summary">
              <div><dt>받은 평가</dt><dd>{{ me.reviewCount }}<small>건</small></dd></div>
              <div><dt>마일리지</dt><dd>{{ me.totalMileage.toLocaleString() }}<small>miles</small></dd></div>
            </dl>
            <div class="links">
              <RouterLink to="/passport"><i class="bi bi-passport"></i> 여행 여권</RouterLink>
              <RouterLink to="/passport/map"><i class="bi bi-globe2"></i> 내 여행지도</RouterLink>
            </div>
          </div>
          <nav aria-label="내 정보 설정">
            <button v-for="item in sections" :key="item.key" type="button" :aria-pressed="panel === item.key" @click="panel = item.key">
              <i :class="'bi bi-' + item.icon" aria-hidden="true"></i>{{ item.label }}<i class="bi bi-chevron-right"></i>
            </button>
          </nav>
        </aside>
        <div class="settings">
          <div v-if="panel === 'travel' && (route.query.setup || me.needsTravelProfile)" class="notice mb-4" role="status">
            <i class="bi bi-compass" aria-hidden="true"></i>
            여행 성향을 저장하면 속도와 관심사가 맞는 동행을 추천받을 수 있어요.
          </div>

          <section v-show="panel === 'travel'" aria-labelledby="sec-travel">
            <h2 id="sec-travel" class="mm-title fs-5 mb-3">여행 성향</h2>
            <form novalidate @submit.prevent="saveTravel">
              <div class="pace mb-4">
                <label class="form-label" for="travel-pace">여행 속도 <span class="pace-now">{{ PACES[travel.pace - 1].label }}</span></label>
                <input id="travel-pace" v-model.number="travel.pace" type="range" class="form-range" :aria-valuetext="PACES[travel.pace - 1].label" :style="{ '--progress': (travel.pace - 1) * 25 + '%' }" min="1" max="5" step="1" />
                <div class="d-flex justify-content-between small text-secondary"><span>여유롭게</span><span>부지런히</span></div>
              </div>

              <fieldset class="mb-4">
                <legend class="form-label fs-6">관심사 <span class="text-secondary">(하나 이상)</span></legend>
                <div class="d-flex flex-wrap gap-2">
                  <button v-for="i in INTERESTS" :key="i.code" type="button" class="interest"
                    :aria-pressed="travel.interests.includes(i.code)" @click="toggleInterest(i.code)"><i :class="'bi bi-' + icons[i.code]" aria-hidden="true"></i>{{ i.label }}</button>
                </div>
              </fieldset>

              <div class="row g-3 mb-3">
                <div class="col-sm-6">
                  <label class="form-label" for="travel-start">여행 시작 시간 <span class="text-secondary">(선택)</span></label>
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
              <p class="small text-secondary">성별과 출생연도는 동행 조건을 확인할 때만 쓰고 다른 회원에게 공개하지 않아요.</p>
              <p class="small text-secondary">추천에는 여행 성향과 검색 조건, 일정만 반영해요. 평점·등급·마일리지는 영향을 주지 않아요.</p>
              <p v-if="travel.error" class="text-danger small" role="alert">{{ travel.error }}</p>
              <button type="submit" class="btn btn-coral" :disabled="travel.sending">여행 성향 저장</button>
            </form>
          </section>

          <section v-show="panel === 'account'" aria-labelledby="sec-password">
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
              <button type="submit" class="btn btn-coral" :disabled="pw.sending">{{ me.hasPassword ? '비밀번호 바꾸기' : '비밀번호 정하기' }}</button>
            </form>
          </section>

          <section v-show="panel === 'profile'" aria-labelledby="sec-info">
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
              <button type="submit" class="btn btn-coral" :disabled="info.sending">프로필 저장</button>
            </form>
          </section>

          <BlockList v-show="panel === 'account'" />

          <section v-show="panel === 'account'" aria-labelledby="sec-leave">
            <h2 id="sec-leave" class="mm-title fs-5 mb-2">회원 탈퇴</h2>
            <p class="text-secondary small">탈퇴하면 이메일·닉네임·프로필이 지워지고 되돌릴 수 없어요. 확정된 동행이나 대기 중인 요청이 있으면 먼저 정리해야 해요.</p>
            <button type="button" class="btn btn-outline-danger btn-sm" @click="openWithdraw">회원 탈퇴</button>
          </section>
        </div>
      </div>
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
.narrow { max-width: 1090px; color: var(--mm-ink); }
.layout { display: grid; grid-template-columns: 32% 1fr; gap: clamp(32px, 5vw, 80px); align-items: start; }
.identity { border: 1px solid var(--mm-line); border-radius: 24px; overflow: hidden; text-align: center; }
.landscape { height: 130px; background: #16324b url('/gwangalli-dusk.webp') center 57% / cover; }
.portrait { display: flex; width: fit-content; padding: 5px; background: white; border-radius: 50%; margin: -44px auto 10px; position: relative; }
.name { font-size: 24px; font-weight: 800; letter-spacing: -.04em; overflow-wrap: anywhere; padding: 0 12px; }
.name span { white-space: nowrap; vertical-align: middle; background: var(--mm-coral-tint); color: var(--mm-coral-darker); padding: 5px 9px; border-radius: 20px; font-size: 13px; }
.bio { margin: 8px 20px 0; font-size: 14px; color: var(--mm-muted); overflow-wrap: anywhere; display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; }
.summary, .links { display: grid; grid-template-columns: 1fr 1fr; }
.summary { margin: 24px 0; }
.summary div + div { border-left: 1px solid var(--mm-line); }
.summary dt, .summary small { font-size: 13px; font-weight: 500; color: var(--mm-muted); }
.summary dd { margin: 0; font-size: 21px; font-weight: 750; }
.summary small { margin-left: 4px; }
.links { background: #f4f7fa; }
.links a { color: inherit; padding: 15px 0; text-decoration: none; font-size: 14px; font-weight: 650; }
.links a:hover { color: var(--mm-coral-dark); }
nav { display: grid; margin-top: 22px; gap: 4px; }
nav button { display: flex; align-items: center; padding: 15px 20px; gap: 12px; background: transparent; color: inherit; font-weight: 650; border: 0; border-radius: 14px; }
nav button:hover { background: var(--mm-surface); }
nav button[aria-pressed=true] { background: var(--mm-ink); color: white; }
.bi-chevron-right { font-size: 12px; margin-left: auto; }
.settings, aside { min-width: 0; }
.settings :deep(h2.mm-title) { font: 800 29px/1.3 var(--bs-body-font-family) !important; letter-spacing: -.04em; margin-bottom: 22px !important; }
.settings :deep(section[aria-labelledby=sec-blocks]), .settings section[aria-labelledby=sec-leave] { border: 0; border-top: 1px solid var(--mm-line); background: none; box-shadow: none; border-radius: 0; padding: 24px 0 0 !important; margin-top: 28px; }
.pace { padding: 21px 24px; border-radius: 18px; background: #f4f7fa; }
.pace label { width: 100%; }
.pace-now { float: right; }
.form-range::-webkit-slider-runnable-track { background: linear-gradient(to right,var(--mm-coral) var(--progress),#dce3eb var(--progress)); }
.interest { border: 1px solid #dce3eb; background: white; border-radius: 30px; padding: 9px 16px; font-size: 15px; font-weight: 600; color: inherit; }
.interest i { margin-right: 7px; }
.interest:hover { border-color: var(--mm-ink); }
.interest[aria-pressed=true] { background: var(--mm-ink); color: white; border-color: var(--mm-ink); }
.interest[aria-pressed=true] i { color: #ffa48f; }
.form-control, .form-select { min-height: 46px; border-radius: 12px; }
.form-label { font-weight: 650; }
.form-label .text-secondary { font-weight: 400; font-size: 13px; }
form > p.small { margin-bottom: 5px; word-break: keep-all; }
.settings form > button { margin-top: 18px; padding: 12px 24px; border-radius: 28px; }
@media(max-width: 820px) {
  .layout { grid-template-columns: 100%; gap: 25px; }
  .landscape { height: 90px; }
  .setup .identity { display: none; }
  .summary { margin: 14px 0; }
  nav { display: flex; margin-top: 16px; }
  nav button { flex: 1; justify-content: center; font-size: 14px; padding: 12px 0; }
  nav i { display: none; }
  .settings :deep(h2.mm-title) { font-size: 24px !important; margin-bottom: 15px !important; }
  .settings form > button { width: 100%; }
  .interest { padding: 8px 11px; font-size: 14px; }
}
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
