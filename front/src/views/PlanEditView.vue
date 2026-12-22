<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import GeoMap from '@/components/map/GeoMap.vue'
import { attractionApi, planApi } from '@/api/plan'
import { useToastStore } from '@/stores/toast'
import { COUNTRIES, INTERESTS } from '@/utils/codes'
import { formatMinutes } from '@/utils/format'
import { CURRENCY_BY_COUNTRY, SIDOS, daysBetween, formatDay, formatDistance, todayLocal } from '@/utils/trip'

/**
 * 일정 만들기·고치기 (S05). 날짜별로 장소와 방문 시간을 담고 지도에서 경로를 본다 (B2~B4, B6, B7).
 * 방문 시각은 여행지 현지 시각이다. 해외 일정의 도시는 처음 담은 장소의 도시로 정한다.
 */
const route = useRoute()
const router = useRouter()
const toast = useToastStore()

const ABROAD = COUNTRIES.filter((c) => c.code !== 'KR')
const planId = computed(() => (route.params.planId ? Number(route.params.planId) : null))

const form = reactive({ title: '', kind: 'KR', areaCode: 1, countryCode: 'JP', cityId: null, startDate: '', endDate: '', description: '', version: null })
const items = ref([])
const postId = ref(null)
const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const error = ref('')
const dirty = ref(false)
const showInfo = ref(true)
let seq = 0

const currency = computed(() => (form.kind === 'KR' ? 'KRW' : CURRENCY_BY_COUNTRY[form.countryCode] || 'KRW'))
const days = computed(() => daysBetween(form.startDate, form.endDate))
const day = ref('')
watch(days, (list) => {
  if (!list.includes(day.value)) day.value = list[0] || ''
})

const hhmm = (iso) => (iso || '').slice(11, 16)
const toMin = (t) => (t === '24:00' ? 1440 : +t.slice(0, 2) * 60 + +t.slice(3, 5))
const fromMin = (m) => `${String(Math.floor(Math.min(m, 1439) / 60)).padStart(2, '0')}:${String(Math.min(m, 1439) % 60).padStart(2, '0')}`

function fromResponse(it) {
  return {
    key: ++seq, id: it.planItemId, attractionNo: it.attractionNo, placeName: it.placeName, imageUrl: it.imageUrl,
    lat: it.lat, lng: it.lng, date: it.startAt.slice(0, 10), start: hhmm(it.startAt), end: hhmm(it.endAt), endRaw: it.endAt,
    activityType: it.activityType || '', cost: it.costKnown ? it.cost : '', isPublic: it.isPublic, memo: it.memo || '', locked: it.locked,
  }
}

async function load() {
  if (!planId.value) {
    const t = todayLocal()
    form.startDate = t
    form.endDate = t
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const p = await planApi.get(planId.value)
    Object.assign(form, {
      title: p.title, startDate: p.startDate, endDate: p.endDate, description: p.description || '', version: p.version,
      cityId: p.cityId, kind: p.cityId ? 'ABROAD' : 'KR', areaCode: p.areaCode || 1,
      countryCode: ABROAD.find((c) => c.timeZone === p.timeZone)?.code || 'JP',
    })
    postId.value = p.postId
    items.value = p.items.map(fromResponse)
    showInfo.value = false
    setTimeout(() => (dirty.value = false))
  } catch (e) {
    loadError.value = e.message
  } finally {
    loading.value = false
  }
}
onMounted(load)
watch([form, items], () => (dirty.value = true), { deep: true })

onBeforeRouteLeave(() => (!dirty.value || saving.value ? true : window.confirm('저장하지 않은 내용이 있어요. 나갈까요?')))

// ---- 그날의 장소 ----
const dayItems = computed(() => items.value.filter((it) => it.date === day.value).sort((a, b) => toMin(a.start) - toMin(b.start)))
const activeKey = ref(null)

/** 시간이 겹치거나 끝이 시작보다 앞선 항목. 저장 전에 알려 준다. */
const problems = computed(() => {
  const out = []
  for (const d of days.value) {
    const list = items.value.filter((it) => it.date === d).sort((a, b) => toMin(a.start) - toMin(b.start))
    list.forEach((it, i) => {
      if (toMin(it.end) <= toMin(it.start) && it.end !== '00:00') out.push(`${formatDay(d)} ${it.placeName}: 끝나는 시각이 시작보다 빨라요`)
      if (i > 0 && toMin(it.start) < toMin(list[i - 1].end)) out.push(`${formatDay(d)} ${list[i - 1].placeName}와 ${it.placeName}의 시간이 겹쳐요`)
    })
  }
  const outside = items.value.filter((it) => !days.value.includes(it.date))
  if (outside.length) out.push(`여행 기간 밖의 장소가 ${outside.length}곳 있어요. 기간을 늘리거나 장소를 빼 주세요`)
  return out
})

function remove(it) {
  items.value = items.value.filter((x) => x.key !== it.key)
}

// ---- 장소 검색 (B7) ----
const keyword = ref('')
const results = ref([])
const searching = ref(false)
const searchError = ref('')
async function search() {
  searchError.value = ''
  if (!keyword.value.trim()) {
    searchError.value = '찾을 장소 이름을 적어 주세요'
    return
  }
  searching.value = true
  try {
    const params = { keyword: keyword.value.trim(), size: 20 }
    if (form.kind === 'KR') params.areaCode = form.areaCode
    // 도시가 정해진 뒤에는 그 도시 안에서만 찾는다. 다른 도시 장소를 담으면 저장할 때 PLAN_PLACE_REGION_MISMATCH 가 난다
    else if (form.cityId) params.cityId = form.cityId
    else params.countryCode = form.countryCode
    const res = await attractionApi.search(params)
    results.value = res.items
    if (!res.items.length) searchError.value = '찾는 장소가 없어요. 다른 이름으로 찾아보세요'
  } catch (e) {
    searchError.value = e.message
  } finally {
    searching.value = false
  }
}
watch(() => [form.kind, form.areaCode, form.countryCode], () => (results.value = []))

function add(a) {
  if (!day.value) {
    toast.error('여행 기간을 먼저 정해 주세요')
    return
  }
  const last = dayItems.value[dayItems.value.length - 1]
  const startMin = last ? Math.min(toMin(last.end), 1380) : 600
  const it = {
    key: ++seq, id: null, attractionNo: a.attractionNo, placeName: a.title, imageUrl: a.imageUrl, lat: a.lat, lng: a.lng,
    date: day.value, start: fromMin(startMin), end: fromMin(startMin + 60), endRaw: null,
    activityType: '', cost: '', isPublic: true, memo: '', locked: false,
  }
  if (form.kind === 'ABROAD' && !form.cityId && a.cityId) form.cityId = a.cityId
  items.value.push(it)
  activeKey.value = it.key
  toast.ok(`${formatDay(day.value)}에 ${a.title}을(를) 담았어요`)
}
const touchEnd = (it) => (it.endRaw = null)

// ---- 경로 (B6) ----
const routeInfo = ref(null)
const routeFailed = ref(false)
let routeTimer = null
watch(dayItems, (list) => {
  clearTimeout(routeTimer)
  routeInfo.value = null
  routeFailed.value = false
  const pts = list.filter((it) => it.lat != null && it.lng != null)
  if (pts.length < 2) return
  routeTimer = setTimeout(async () => {
    try {
      routeInfo.value = await planApi.route(pts.slice(0, 30).map((it) => ({ lat: it.lat, lng: it.lng })))
    } catch {
      routeFailed.value = true
    }
  }, 400)
}, { deep: true, immediate: true })
const segmentAfter = (i) => routeInfo.value?.segments.find((s) => s.fromIndex === i)

const mapPoints = computed(() =>
  dayItems.value.map((it, i) => ({ id: it.key, lat: it.lat, lng: it.lng, label: i + 1, title: it.placeName, tone: it.isPublic ? 'main' : 'muted' })))

function focus(key) {
  activeKey.value = key
  document.getElementById(`item-${key}`)?.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
}

// ---- 저장 (B3, B4) ----
function body() {
  const sorted = [...items.value].sort((a, b) => (a.date + a.start).localeCompare(b.date + b.start))
  const seqOfDay = {}
  return {
    title: form.title.trim(),
    cityId: form.kind === 'ABROAD' ? form.cityId : null,
    areaCode: form.kind === 'KR' ? form.areaCode : null,
    startDate: form.startDate,
    endDate: form.endDate,
    currency: currency.value,
    description: form.description.trim() || null,
    version: form.version,
    items: sorted.map((it) => {
      seqOfDay[it.date] = (seqOfDay[it.date] ?? -1) + 1
      const endAt = it.endRaw || (it.end === '00:00' ? nextDay(it.date) + 'T00:00' : `${it.date}T${it.end}`)
      return {
        id: it.id, seq: seqOfDay[it.date], attractionNo: it.attractionNo, startAt: `${it.date}T${it.start}`, endAt,
        activityType: it.activityType || null, cost: it.cost === '' ? 0 : Number(it.cost), costKnown: it.cost !== '',
        isPublic: it.isPublic, memo: it.memo.trim() || null,
      }
    }),
  }
}
function nextDay(date) {
  const d = new Date(date + 'T00:00:00Z')
  d.setUTCDate(d.getUTCDate() + 1)
  return d.toISOString().slice(0, 10)
}

function check() {
  if (!form.title.trim()) return '여행 제목을 입력해 주세요'
  if (!form.startDate || !form.endDate) return '여행 기간을 골라 주세요'
  if (form.endDate < form.startDate) return '여행 종료일은 시작일과 같거나 뒤여야 해요'
  if (form.kind === 'ABROAD' && !form.cityId) return '해외 일정은 장소를 하나 이상 담아야 도시가 정해져요'
  if (problems.value.length) return problems.value[0]
  return ''
}

async function save() {
  error.value = check()
  if (error.value) {
    showInfo.value = showInfo.value || !form.title.trim()
    return false
  }
  saving.value = true
  try {
    const res = planId.value ? await planApi.update(planId.value, body()) : await planApi.create(body())
    form.version = res.version
    postId.value = res.postId
    items.value = res.items.map(fromResponse)
    toast.ok('일정을 저장했어요')
    setTimeout(() => (dirty.value = false))
    if (!planId.value) await router.replace({ name: 'plan-edit', params: { planId: res.planId } })
    return true
  } catch (e) {
    error.value = e.message
    return false
  } finally {
    saving.value = false
  }
}

async function recruit() {
  if (dirty.value && !(await save())) return
  dirty.value = false
  router.push({ name: 'mate-new', query: { planId: planId.value } })
}

const totalMinutes = computed(() => dayItems.value.reduce((s, it) => s + Math.max(0, toMin(it.end === '00:00' ? '24:00' : it.end) - toMin(it.start)), 0))
</script>

<template>
  <div class="mm-split mm-split--float">
    <section class="mm-panel" aria-labelledby="plan-title">
      <div class="panel-head">
        <RouterLink :to="{ name: 'plans' }" class="back" aria-label="내 일정으로"><i class="bi bi-chevron-left" aria-hidden="true"></i></RouterLink>
        <h1 id="plan-title" class="mm-title fs-5 mb-0 text-truncate">{{ planId ? form.title || '일정' : '새 일정 만들기' }}</h1>
        <button type="button" class="btn btn-sm mm-btn-quiet ms-auto" :aria-expanded="showInfo" @click="showInfo = !showInfo">
          <i class="bi bi-pencil" aria-hidden="true"></i><span class="visually-hidden">여행 정보 {{ showInfo ? '접기' : '펼치기' }}</span>
        </button>
      </div>

      <div v-if="loading" class="p-4" aria-busy="true"><div class="mm-skel mm-skel-line w-75"></div><div class="mm-skel mm-skel-line w-50"></div></div>
      <div v-else-if="loadError" class="mm-empty">
        <i class="bi bi-exclamation-circle" aria-hidden="true"></i><p>{{ loadError }}</p>
        <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
      </div>

      <div v-else class="mm-panel-body">
        <!-- 여행 기본 정보 -->
        <div v-if="showInfo" class="info">
          <label class="form-label" for="pl-title">여행 제목</label>
          <input id="pl-title" v-model="form.title" class="form-control mb-3" maxlength="100" placeholder="예: 교토 단풍 3일" />

          <div class="mm-seg mb-2" role="group" aria-label="국내 또는 해외">
            <button type="button" :class="{ on: form.kind === 'KR' }" :disabled="!!postId" @click="form.kind = 'KR'; form.cityId = null">국내</button>
            <button type="button" :class="{ on: form.kind === 'ABROAD' }" :disabled="!!postId" @click="form.kind = 'ABROAD'">해외</button>
          </div>
          <select v-if="form.kind === 'KR'" v-model.number="form.areaCode" class="form-select mb-1" aria-label="여행할 시도" :disabled="!!postId">
            <option v-for="s in SIDOS" :key="s.code" :value="s.code">{{ s.label }}</option>
          </select>
          <select v-else v-model="form.countryCode" class="form-select mb-1" aria-label="여행할 나라" :disabled="!!postId || items.length > 0"
            @change="form.cityId = null">
            <option v-for="c in ABROAD" :key="c.code" :value="c.code">{{ c.label }}</option>
          </select>
          <p class="form-text mb-3">
            <template v-if="postId">모집글이 있는 일정은 여행지를 바꿀 수 없어요.</template>
            <template v-else-if="form.kind === 'ABROAD'">방문 시각은 그 나라 현지 시각이에요. 비용은 {{ currency }}로 적어요.</template>
            <template v-else>방문 시각은 한국 시각이에요.</template>
          </p>

          <div class="row g-2 mb-3">
            <div class="col-6">
              <label class="form-label" for="pl-start">시작하는 날</label>
              <input id="pl-start" v-model="form.startDate" type="date" class="form-control" />
            </div>
            <div class="col-6">
              <label class="form-label" for="pl-end">끝나는 날</label>
              <input id="pl-end" v-model="form.endDate" type="date" class="form-control" :min="form.startDate" />
            </div>
          </div>
          <label class="form-label" for="pl-desc">여행 설명 <span class="text-secondary">(선택)</span></label>
          <textarea id="pl-desc" v-model="form.description" class="form-control" rows="2" maxlength="1000"></textarea>
        </div>

        <!-- 날짜 탭 -->
        <div v-if="days.length" class="day-tabs" role="tablist" aria-label="여행 날짜">
          <button v-for="(d, i) in days" :key="d" type="button" role="tab" :aria-selected="day === d" :class="{ on: day === d }" @click="day = d">
            <span class="day-no">{{ i + 1 }}일차</span><span class="day-date">{{ formatDay(d) }}</span>
          </button>
        </div>

        <!-- 장소 검색 -->
        <form class="search" role="search" @submit.prevent="search">
          <label class="visually-hidden" for="pl-keyword">장소 찾기</label>
          <div class="input-group">
            <input id="pl-keyword" v-model="keyword" class="form-control" placeholder="장소 이름으로 찾기" />
            <button type="submit" class="btn mm-btn-quiet" :disabled="searching"><i class="bi bi-search" aria-hidden="true"></i><span class="visually-hidden">찾기</span></button>
          </div>
          <p v-if="searchError" class="small text-secondary mt-2 mb-0" role="status">{{ searchError }}</p>
        </form>
        <ul v-if="results.length" class="results list-unstyled m-0" aria-label="찾은 장소">
          <li v-for="a in results" :key="a.attractionNo" class="mm-item pick" @click="add(a)">
            <img v-if="a.imageUrl" :src="a.imageUrl" alt="" class="mm-thumb small-thumb" loading="lazy" />
            <span v-else class="mm-thumb small-thumb"><i class="bi bi-image" aria-hidden="true"></i></span>
            <div class="min-w-0 flex-grow-1">
              <div class="mm-item-title text-truncate">{{ a.title }}</div>
              <div class="mm-item-meta text-truncate">{{ a.address }}</div>
            </div>
            <button type="button" class="mm-add" :aria-label="`${a.title} 담기`" @click.stop="add(a)"><i class="bi bi-plus-lg" aria-hidden="true"></i></button>
          </li>
          <li class="text-end p-2"><button type="button" class="btn btn-link btn-sm text-secondary" @click="results = []">검색 결과 닫기</button></li>
        </ul>

        <!-- 그날의 일정 -->
        <div class="day-head">
          <strong>{{ day ? formatDay(day) : '날짜를 골라 주세요' }}</strong>
          <span v-if="dayItems.length" class="text-secondary small">{{ dayItems.length }}곳 · 머무는 시간 {{ formatMinutes(totalMinutes) }}</span>
        </div>
        <p v-if="!dayItems.length" class="mm-empty py-4"><i class="bi bi-signpost-split" aria-hidden="true"></i>이 날 갈 곳을 찾아 담아 보세요.</p>
        <ol v-else class="timeline list-unstyled m-0">
          <li v-for="(it, i) in dayItems" :id="`item-${it.key}`" :key="it.key" class="stop" :class="{ active: activeKey === it.key }" @focusin="activeKey = it.key">
            <div class="d-flex align-items-start gap-2">
              <span class="mm-num" :class="{ muted: !it.isPublic }">{{ i + 1 }}</span>
              <div class="min-w-0 flex-grow-1">
                <div class="d-flex align-items-center gap-2">
                  <span class="mm-item-title text-truncate">{{ it.placeName }}</span>
                  <span v-if="it.locked" class="badge rounded-pill badge-soft" title="동행 요청에 들어간 일정이라 메모만 고칠 수 있어요">요청 있음</span>
                </div>
                <div class="row g-2 mt-1">
                  <div class="col-6"><label class="visually-hidden" :for="`st-${it.key}`">시작 시각</label>
                    <input :id="`st-${it.key}`" v-model="it.start" type="time" class="form-control form-control-sm" :disabled="it.locked" /></div>
                  <div class="col-6"><label class="visually-hidden" :for="`en-${it.key}`">끝 시각</label>
                    <input :id="`en-${it.key}`" v-model="it.end" type="time" class="form-control form-control-sm" :disabled="it.locked" @input="touchEnd(it)" /></div>
                  <div class="col-6"><label class="visually-hidden" :for="`co-${it.key}`">예상 비용</label>
                    <input :id="`co-${it.key}`" v-model="it.cost" type="number" min="0" class="form-control form-control-sm" :placeholder="`비용 (${currency})`" :disabled="it.locked" /></div>
                  <div class="col-6"><label class="visually-hidden" :for="`ac-${it.key}`">활동</label>
                    <select :id="`ac-${it.key}`" v-model="it.activityType" class="form-select form-select-sm" :disabled="it.locked">
                      <option value="">활동 (선택)</option>
                      <option v-for="x in INTERESTS" :key="x.code" :value="x.code">{{ x.label }}</option>
                    </select></div>
                  <div class="col-12"><label class="visually-hidden" :for="`me-${it.key}`">메모</label>
                    <input :id="`me-${it.key}`" v-model="it.memo" class="form-control form-control-sm" maxlength="500" placeholder="메모 (선택)" /></div>
                </div>
                <div class="d-flex align-items-center justify-content-between mt-2">
                  <div class="form-check form-switch m-0">
                    <input :id="`pu-${it.key}`" v-model="it.isPublic" class="form-check-input" type="checkbox" role="switch" :disabled="it.locked" />
                    <label class="form-check-label small" :for="`pu-${it.key}`">모집글에 보이기</label>
                  </div>
                  <button v-if="!it.locked" type="button" class="btn btn-link btn-sm text-secondary p-0" @click="remove(it)">빼기</button>
                </div>
              </div>
            </div>
            <div v-if="i < dayItems.length - 1" class="leg">
              <template v-if="segmentAfter(i)"><i class="bi bi-arrow-down" aria-hidden="true"></i> 직선 {{ formatDistance(segmentAfter(i).distanceM) }}</template>
            </div>
          </li>
        </ol>
        <p v-if="routeFailed" class="small text-secondary px-4">경로를 불러오지 못해 장소 순서만 보여 줘요.</p>
        <p v-else-if="routeInfo" class="small text-secondary px-4">이동 거리는 직선 거리예요. 실제 길은 더 길 수 있어요.</p>

        <div v-if="problems.length" class="warn" role="alert">
          <i class="bi bi-exclamation-triangle" aria-hidden="true"></i>
          <ul class="m-0 ps-3"><li v-for="p in problems" :key="p">{{ p }}</li></ul>
        </div>
      </div>

      <div v-if="!loading && !loadError" class="panel-foot">
        <p v-if="error" class="text-danger small mb-2" role="alert">{{ error }}</p>
        <div class="d-flex gap-2">
          <RouterLink v-if="postId" :to="{ name: 'mate-detail', params: { postId } }" class="btn mm-btn-quiet flex-fill">모집글 보기</RouterLink>
          <button v-else-if="planId" type="button" class="btn btn-outline-coral flex-fill" :disabled="saving || !items.length" @click="recruit">이 일정으로 동행 모집하기</button>
          <button type="button" class="btn btn-coral flex-fill" :disabled="saving" @click="save">{{ saving ? '저장 중…' : '저장' }}</button>
        </div>
      </div>
    </section>

    <div class="mm-map">
      <GeoMap :points="mapPoints" :line="!routeFailed" :active-id="activeKey" @select="focus" />
    </div>
  </div>
</template>

<style scoped>
.panel-head { display: flex; align-items: center; gap: var(--mm-sp-2); padding: var(--mm-sp-3) var(--mm-sp-4); border-bottom: 1px solid var(--mm-line); }
.back { color: var(--mm-ink); font-size: var(--mm-fs-lg); line-height: 1; }
.info { padding: var(--mm-sp-4); border-bottom: 1px solid var(--mm-line); }
.day-tabs { display: flex; gap: var(--mm-sp-2); overflow-x: auto; padding: var(--mm-sp-3) var(--mm-sp-4); border-bottom: 1px solid var(--mm-line); }
.day-tabs button { flex-shrink: 0; display: flex; flex-direction: column; align-items: flex-start; border: 1px solid var(--mm-line-strong); background: #fff; border-radius: var(--mm-r-sm); padding: var(--mm-sp-1) var(--mm-sp-3); }
.day-tabs button.on { background: var(--mm-ink); border-color: var(--mm-ink); color: #fff; }
.day-no { font-size: var(--mm-fs-xs); font-weight: 700; }
.day-date { font-size: var(--mm-fs-sm); }
.search { padding: var(--mm-sp-3) var(--mm-sp-4); }
.results .pick { cursor: pointer; }
.results { border-top: 1px solid var(--mm-line); border-bottom: 1px solid var(--mm-line); max-height: 320px; overflow-y: auto; }
.small-thumb { width: 56px; height: 56px; }
.day-head { display: flex; justify-content: space-between; align-items: baseline; padding: var(--mm-sp-3) var(--mm-sp-4) var(--mm-sp-2); color: var(--mm-ink); }
.stop { padding: var(--mm-sp-3) var(--mm-sp-4); border-left: 3px solid transparent; }
.stop.active { background: var(--mm-surface); border-left-color: var(--mm-coral); }
.mm-num.muted { background: var(--mm-muted); }
.leg { margin: var(--mm-sp-2) 0 0 12px; padding-left: var(--mm-sp-4); border-left: 2px dashed var(--mm-route); font-size: var(--mm-fs-xs); color: var(--mm-route); min-height: 16px; }
.warn { display: flex; gap: var(--mm-sp-2); margin: var(--mm-sp-3) var(--mm-sp-4); padding: var(--mm-sp-3); border-radius: var(--mm-r-sm); background: var(--mm-danger-bg); color: var(--mm-danger); font-size: var(--mm-fs-sm); }
.panel-foot { padding: var(--mm-sp-3) var(--mm-sp-4); border-top: 1px solid var(--mm-line); background: #fff; }
</style>
