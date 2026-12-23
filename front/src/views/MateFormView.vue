<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import GeoMap from '@/components/map/GeoMap.vue'
import MoneyInput from '@/components/MoneyInput.vue'
import { mateApi } from '@/api/mate'
import { planApi } from '@/api/plan'
import { useToastStore } from '@/stores/toast'
import { GENDERS } from '@/utils/codes'
import { formatRange, zoneCity } from '@/utils/format'
import { CATEGORIES, PURPOSES, formatDay } from '@/utils/trip'

/**
 * 동행 모집글 쓰기·고치기 (S06, C3, C4). 내 일정(S05)을 불러와 일정마다 공개 범위를 고른다 (D45).
 * OPEN = 함께할 수 있어요, SOLO = 혼자 가요(보이기만), HIDDEN = 모집글에 안 보여요.
 * 마감 시각은 여행지 현지 시각으로 보낸다.
 */
const route = useRoute()
const router = useRouter()
const toast = useToastStore()

const postId = computed(() => (route.params.postId ? Number(route.params.postId) : null))
const plan = ref(null)
const scope = reactive({}) // planItemId → OPEN | SOLO | HIDDEN
const maxMates = reactive({}) // planItemId → 최대 인원 (함께해요 일정만)
const mateCount = reactive({}) // planItemId → 이미 확정된 인원. 이보다 적게는 못 줄인다
const MAX_MATES = 10
const form = reactive({ title: '', category: '', purpose: '', content: '', preferredGender: '', maxBudgetKrw: '', openChatUrl: '', deadlineAt: '' })
const loading = ref(true)
const loadError = ref('')
const saving = ref(false)
const error = ref('')
const needsProfile = ref(false)
// 일정 시각(startAt)은 여행지 현지 시각이라, 지금 시각도 그 시간대로 맞춰 비교한다 (UTC 로 비교하면 국내는 9시간 어긋난다)
const now = ref('')
const nowIn = (timeZone) => new Date().toLocaleString('sv-SE', { timeZone: timeZone || 'Asia/Seoul' }).replace(' ', 'T').slice(0, 16)

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    let planId = Number(route.query.planId)
    let post = null
    if (postId.value) {
      post = await mateApi.get(postId.value)
      if (!post.mine || !post.hostView) throw new Error('내 모집글만 고칠 수 있어요')
      planId = post.hostView.planId
    }
    if (!planId) throw new Error('모집할 일정을 먼저 골라 주세요')
    plan.value = await planApi.get(planId)
    if (!postId.value && plan.value.postId) {
      router.replace({ name: 'mate-detail', params: { postId: plan.value.postId } })
      toast.error('이 일정에는 이미 모집글이 있어요')
      return
    }
    now.value = nowIn(plan.value.timeZone)
    const upcoming = (it) => it.startAt.slice(0, 16) > now.value
    for (const it of plan.value.items) scope[it.planItemId] = it.isPublic && upcoming(it) ? 'OPEN' : 'HIDDEN'
    if (post) {
      Object.assign(form, {
        title: post.title, category: post.category || '', purpose: post.purpose || '', content: post.content || '',
        preferredGender: post.hostView.preferredGender || '', maxBudgetKrw: post.hostView.maxBudgetKrw ?? '',
        openChatUrl: post.hostView.openChatUrl || '', deadlineAt: (post.hostView.deadlineAtLocal || '').slice(0, 16),
      })
      for (const it of plan.value.items) scope[it.planItemId] = 'HIDDEN'
      for (const r of post.route) {
        maxMates[r.planItemId] = r.maxMates
        mateCount[r.planItemId] = r.mateCount
      }
      for (const r of post.route) scope[r.planItemId] = r.isOpen || lockedIds.value.has(r.planItemId) ? 'OPEN' : 'SOLO'
    } else {
      form.title = plan.value.title
    }
  } catch (e) {
    loadError.value = e.message
  } finally {
    loading.value = false
  }
}
onMounted(load)

const lockedIds = computed(() => new Set((plan.value?.items || []).filter((it) => it.locked).map((it) => it.planItemId)))
const past = (it) => it.startAt.slice(0, 16) <= now.value
const days = computed(() => {
  const by = {}
  for (const it of plan.value?.items || []) (by[it.startAt.slice(0, 10)] ||= []).push(it)
  return Object.entries(by).sort(([a], [b]) => a.localeCompare(b))
})
const mapPoints = computed(() =>
  (plan.value?.items || []).filter((it) => scope[it.planItemId] !== 'HIDDEN').map((it, i) => ({
    id: it.planItemId, lat: it.lat, lng: it.lng, label: i + 1, title: it.placeName, tone: scope[it.planItemId] === 'OPEN' ? 'main' : 'muted',
  })))
const openIds = computed(() => Object.keys(scope).filter((k) => scope[k] === 'OPEN').map(Number))
const publicIds = computed(() => Object.keys(scope).filter((k) => scope[k] !== 'HIDDEN').map(Number))

const SCOPES = [
  { value: 'OPEN', label: '함께해요' },
  { value: 'SOLO', label: '혼자 가요' },
  { value: 'HIDDEN', label: '안 보여요' },
]

async function submit() {
  error.value = ''
  if (!form.title.trim()) error.value = '모집글 제목을 입력해 주세요'
  else if (!form.category) error.value = '분류를 골라 주세요'
  else if (!openIds.value.length) error.value = '함께할 일정을 하나 이상 골라 주세요'
  else if (form.openChatUrl && !/^https:\/\/\S+$/.test(form.openChatUrl)) error.value = '오픈채팅 주소는 https 로 시작해야 해요'
  if (error.value) return
  saving.value = true
  const body = {
    planId: plan.value.planId,
    title: form.title.trim(),
    content: form.content.trim() || null,
    category: form.category,
    purpose: form.purpose || null,
    deadlineAt: form.deadlineAt || null,
    preferredGender: form.preferredGender || null,
    maxBudgetKrw: form.maxBudgetKrw === '' ? null : Number(form.maxBudgetKrw),
    openChatUrl: form.openChatUrl.trim() || null,
    publicPlanItemIds: publicIds.value,
    openPlanItemIds: openIds.value,
    maxMates: Object.fromEntries(openIds.value.map((id) => [id, maxMates[id] || 1])),
  }
  try {
    const res = postId.value ? await mateApi.update(postId.value, body) : await mateApi.create(body)
    toast.ok(postId.value ? '모집글을 고쳤어요' : '모집글을 올렸어요')
    router.replace({ name: 'mate-detail', params: { postId: res.postId } })
  } catch (e) {
    error.value = e.message
    needsProfile.value = e.code === 'TRAVEL_PROFILE_REQUIRED'
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="mm-page">
    <h1 class="mm-title mb-4">{{ postId ? '모집글 고치기' : '동행 모집글 쓰기' }}</h1>

    <div v-if="loading" aria-busy="true"><div class="mm-skel mm-skel-line w-50"></div><div class="mm-skel mm-skel-line w-75"></div></div>
    <div v-else-if="loadError" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i><p>{{ loadError }}</p>
      <RouterLink :to="{ name: 'plans' }" class="btn mm-btn-quiet">내 일정으로</RouterLink>
    </div>

    <form v-else-if="plan" class="layout" novalidate @submit.prevent="submit">
      <div class="min-w-0">
        <div class="banner mb-4">
          <i class="bi bi-calendar2-check" aria-hidden="true"></i>
          <span><strong>{{ plan.title }}</strong> 일정을 불러왔어요 · {{ formatDay(plan.startDate) }} ~ {{ formatDay(plan.endDate) }}</span>
          <RouterLink :to="{ name: 'plan-edit', params: { planId: plan.planId } }" class="ms-auto small">일정 고치기</RouterLink>
        </div>

        <section class="mm-card p-4 mb-4">
          <label class="form-label" for="mf-title">제목</label>
          <input id="mf-title" v-model="form.title" class="form-control mb-3" maxlength="100" />

          <fieldset class="mb-3">
            <legend class="form-label fs-6">분류</legend>
            <div class="d-flex flex-wrap gap-2">
              <button v-for="c in CATEGORIES" :key="c.code" type="button" class="btn btn-sm rounded-pill"
                :class="form.category === c.code ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="form.category === c.code" @click="form.category = c.code">{{ c.label }}</button>
            </div>
          </fieldset>

          <label class="form-label" for="mf-purpose">동행 목적 <span class="text-secondary">(선택)</span></label>
          <select id="mf-purpose" v-model="form.purpose" class="form-select mb-3">
            <option value="">고르지 않음</option>
            <option v-for="p in PURPOSES" :key="p.code" :value="p.code">{{ p.label }}</option>
          </select>

          <label class="form-label" for="mf-content">내용 <span class="text-secondary">(선택)</span></label>
          <textarea id="mf-content" v-model="form.content" class="form-control" rows="5" maxlength="2000"
            placeholder="어떤 여행을 하고 싶은지, 어떤 동행을 찾는지 적어 주세요. 연락처는 적지 마세요."></textarea>
          <div class="form-text">사진은 일정 속 장소 사진을 자동으로 써요.</div>
        </section>

        <section class="mm-card p-4 mb-4">
          <h2 class="sub">일정별 공개 범위</h2>
          <p class="small text-secondary">함께해요는 다른 사람이 골라 요청할 수 있는 일정이에요. 일정마다 최대 인원을 정할 수 있어요. 혼자 가요는 경로에만 보여요. 이미 시작한 일정은 올릴 수 없어요.</p>
          <div class="map mb-3"><GeoMap :points="mapPoints" line /></div>
          <div v-for="([d, list]) in days" :key="d" class="mb-3">
            <div class="day-label">{{ formatDay(d) }}</div>
            <div v-for="it in list" :key="it.planItemId" class="stop">
              <div class="min-w-0 flex-grow-1">
                <div class="name text-truncate">{{ it.placeName }}</div>
                <div class="when">{{ formatRange(it.startAt, it.endAt) }} · {{ zoneCity(plan.timeZone) }} 시각</div>
              </div>
              <select v-if="scope[it.planItemId] === 'OPEN'" class="form-select form-select-sm w-auto" :aria-label="`${it.placeName} 최대 인원`"
                :value="maxMates[it.planItemId] || 1" @change="maxMates[it.planItemId] = Number($event.target.value)">
                <option v-for="n in MAX_MATES" :key="n" :value="n" :disabled="n < mateCount[it.planItemId]">최대 {{ n }}명</option>
              </select>
              <div class="mm-seg scope" role="radiogroup" :aria-label="`${it.placeName} 공개 범위`">
                <button v-for="s in SCOPES" :key="s.value" type="button" role="radio" :aria-checked="scope[it.planItemId] === s.value"
                  :class="{ on: scope[it.planItemId] === s.value }" :disabled="lockedIds.has(it.planItemId) || (past(it) && s.value !== 'HIDDEN')"
                  @click="scope[it.planItemId] = s.value">{{ s.label }}</button>
              </div>
            </div>
          </div>
        </section>

        <section class="mm-card p-4 mb-4">
          <h2 class="sub mb-3">바라는 조건 <span class="text-secondary fw-normal small">(선택)</span></h2>
          <div class="row g-3">
            <div class="col-sm-6">
              <label class="form-label" for="mf-gender">동행 성별</label>
              <select id="mf-gender" v-model="form.preferredGender" class="form-select">
                <option value="">상관없음</option>
                <option v-for="g in GENDERS.filter((x) => x.code !== 'OTHER')" :key="g.code" :value="g.code">{{ g.label }}</option>
              </select>
            </div>
            <div class="col-sm-6">
              <label class="form-label" for="mf-budget">동행의 최대 예산 (원)</label>
              <MoneyInput id="mf-budget" v-model="form.maxBudgetKrw" class="form-control" placeholder="예: 100,000" />
            </div>
            <div class="col-sm-6">
              <label class="form-label" for="mf-deadline">모집 마감 ({{ zoneCity(plan.timeZone) }} 시각)</label>
              <input id="mf-deadline" v-model="form.deadlineAt" type="datetime-local" class="form-control" />
              <div class="form-text">비우면 첫 일정이 시작할 때 마감돼요.</div>
            </div>
            <div class="col-sm-6">
              <label class="form-label" for="mf-chat">오픈채팅 주소</label>
              <input id="mf-chat" v-model="form.openChatUrl" type="url" class="form-control" maxlength="300" placeholder="https://open.kakao.com/..." />
              <div class="form-text">확정된 동행에게만 보여요.</div>
            </div>
          </div>
        </section>
      </div>

      <aside class="side">
        <div class="mm-card p-4">
          <h2 class="sub">올리면 보이는 곳</h2>
          <ul class="small text-secondary ps-3">
            <li>홈과 동행 모집 목록</li>
            <li>다른 사람의 동행 찾기 추천 결과</li>
          </ul>
          <p class="small">함께해요 {{ openIds.length }}개 · 공개 {{ publicIds.length }}개</p>
          <p v-if="error" class="text-danger small" role="alert">{{ error }} <RouterLink v-if="needsProfile" :to="{ name: 'mypage', query: { setup: '1' } }">여행 성향 입력하기</RouterLink></p>
          <button type="submit" class="btn btn-coral w-100" :disabled="saving">{{ saving ? '저장 중…' : postId ? '고친 내용 저장' : '모집글 올리기' }}</button>
        </div>
      </aside>
    </form>
  </div>
</template>

<style scoped>
.layout { display: grid; gap: var(--mm-sp-5); }
@media (min-width: 992px) { .layout { grid-template-columns: minmax(0, 1fr) 300px; } .side { position: sticky; top: calc(var(--mm-nav-h) + var(--mm-sp-4)); align-self: start; } }
.banner { display: flex; align-items: center; gap: var(--mm-sp-2); background: var(--mm-route-tint); color: var(--mm-ink); border-radius: var(--mm-r-md); padding: var(--mm-sp-3) var(--mm-sp-4); font-size: var(--mm-fs-sm); }
.banner i { color: var(--mm-route); }
.sub { font-size: var(--mm-fs-md); font-weight: 700; color: var(--mm-ink); }
.map { height: 240px; border-radius: var(--mm-r-md); overflow: hidden; border: 1px solid var(--mm-line); }
.day-label { font-size: var(--mm-fs-sm); font-weight: 700; color: var(--mm-ink); margin-bottom: var(--mm-sp-1); }
.stop { display: flex; flex-wrap: wrap; align-items: center; gap: var(--mm-sp-2) var(--mm-sp-3); padding: var(--mm-sp-2) var(--mm-sp-3); background: var(--mm-surface); border-radius: var(--mm-r-sm); margin-bottom: var(--mm-sp-1); }
.name { font-weight: 600; color: var(--mm-ink); }
.when { font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.scope { background: #fff; }
.scope button { padding-inline: var(--mm-sp-2); }
.scope button:disabled { opacity: 0.5; }
</style>
