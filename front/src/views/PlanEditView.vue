<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { placeNames, rankPlaces, uniquePlaces } from '@/utils/placeSearch'
import PlanCountry from '@/components/PlanCountry.vue'
import MoneyInput from '@/components/MoneyInput.vue'
import GeoMap from '@/components/map/GeoMap.vue'
import { attractionApi, planApi } from '@/api/plan'
import { useToastStore } from '@/stores/toast'
import { COUNTRIES, INTERESTS } from '@/utils/codes'
import { formatMinutes } from '@/utils/format'
import { CURRENCY_BY_COUNTRY, SIDOS, daysBetween, formatDay, formatDistance, todayLocal } from '@/utils/trip'

/**
 * 일정 만들기·고치기 (S05). 날짜별로 장소와 방문 시간을 담고 지도에서 경로를 본다 (B2~B4, B6, B7).
 * 방문 시각은 여행지 현지 시각이다. 해외 일정은 선택한 나라와 시간대를 기준으로 한다.
 */
const route = useRoute()
const router = useRouter()
const toast = useToastStore()

const ABROAD = COUNTRIES.filter((c) => c.code !== 'KR')
const planId = computed(() => (route.params.planId ? Number(route.params.planId) : null))

const form = reactive({ title: '', kind: 'KR', areaCode: 1, countryCode: 'JP', timeZone: 'Asia/Tokyo', savedCurrency: '', cityId: null, startDate: '', endDate: '', description: '', version: null })
const items = ref([])
const postId = ref(null)
const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const error = ref('')
const dirty = ref(false)
const showInfo = ref(true)
let seq = 0

const countries = ref([])
const catalogError = ref(false)
const country = computed(() => countries.value.find(c => c.code === form.countryCode))
async function loadCountries() {
  catalogError.value = false
  try {
    countries.value = await planApi.countries()
  } catch {
    catalogError.value = true
  }
}
function chooseCountry(c) {
  Object.assign(form, { countryCode: c.code, timeZone: c.zones[0].id, cityId: null, savedCurrency: '' })
}
const currency = computed(() => (form.kind === 'KR' ? 'KRW' : form.savedCurrency || country.value?.currency || CURRENCY_BY_COUNTRY[form.countryCode] || 'KRW'))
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
      timeZone: p.cityId ? p.timeZone : 'Asia/Tokyo', savedCurrency: p.cityId ? p.currency : '',
      countryCode: p.cityId ? (p.countryCode || ABROAD.find(c => c.timeZone === p.timeZone)?.code || 'JP') : 'JP',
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
onMounted(loadCountries)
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
const preview = ref(null)
const suggestions = ref([])
let timer
let pending
function clearResults() {
  clearTimeout(timer)
  pending?.abort()
  pending = null
  searching.value = false
  searchError.value = ''
  results.value = []
  suggestions.value = []
  preview.value = null
}
onBeforeUnmount(clearResults)
watch(keyword, value => {
  clearResults()
  if (value.trim().length >= 2 && !draftPin.value) timer = setTimeout(() => search(), 500)
}, { flush: 'sync' })

async function search(selectedName) {
  clearResults()
  const query = keyword.value.trim()
  if (!query) {
    searchError.value = '찾을 장소 이름을 적어 주세요'
    return
  }
  cancelPin()
  searching.value = true
  const request = new AbortController()
  pending = request
  const { signal } = request
  const abroad = form.kind === 'ABROAD'
  const region = abroad ? { countryCode: form.countryCode } : { areaCode: form.areaCode }
  try {
    const local = attractionApi.search({ keyword: query, size: 20, ...region }, signal)
    const names = selectedName ? [selectedName] : abroad
      ? placeNames(query, region.countryCode, AbortSignal.any([signal, AbortSignal.timeout(3500)])) : []
    const [db, lookup] = await Promise.allSettled([local, names])
    if (signal.aborted) return
    const items = db.value?.items || []
    results.value = uniquePlaces(items)
    const aliases = lookup.value || []
    suggestions.value = aliases.filter(([ko]) => ko !== query)
    if (abroad && !results.value.length) {
      const alias = aliases[0]
      const find = q => attractionApi.overseas(q, region.countryCode, AbortSignal.any([signal, AbortSignal.timeout(7000)]))
      let places = await find(alias?.[1] || query)
      if (signal.aborted) return
      if (!places.length && alias && alias[1] !== query) places = await find(query)
      if (signal.aborted) return
      results.value = uniquePlaces(rankPlaces(places, alias || [query, query]))
    }
    if (!results.value.length) {
      if (db.status === 'rejected' || lookup.status === 'rejected') throw new Error()
      searchError.value = abroad ? '검색 결과가 없어요. 영문이나 현지 이름으로 검색하거나 지도에 핀을 찍어 주세요.'
        : '다른 이름으로 찾거나 지도에 핀을 찍어 주세요.'
    }
  } catch {
    if (!signal.aborted) searchError.value = '검색에 연결하지 못했어요. 지도에서 직접 핀을 찍을 수 있어요.'
  } finally {
    if (!signal.aborted) searching.value = false
  }
}
function complete(name) {
  keyword.value = name[0]
  search(name)
}
const mapBox = ref(null)
function showPlace(place) {
  cancelPin()
  preview.value = place
  geo.value?.moveTo(place.lat, place.lng, 16)
  if (window.matchMedia('(max-width: 767px)').matches) mapBox.value?.scrollIntoView({ block: 'center' })
}
const geo = ref(null)
const picking = ref(false)
const draftPin = ref(null)
const pinName = ref('')
function cancelPin() {
  picking.value = false
  draftPin.value = null
  pinName.value = ''
}
watch(day, () => { cancelPin(); clearResults() })
watch([() => form.kind, () => form.areaCode, () => form.countryCode], () => {
  clearResults()
  keyword.value = ''
  cancelPin()
})
watch([country, () => form.timeZone, () => form.kind], () => {
  if (dayItems.value.length) return
  if (form.kind === 'KR') return geo.value?.resetView()
  const zone = country.value?.zones.find(z => z.id === form.timeZone)
  if (zone) geo.value?.moveTo(zone.lat, zone.lng, 7)
}, { flush: 'post' })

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
    activityType: '', cost: '', isPublic: !a.manual, memo: '', locked: false,
  }
  if (!a.attractionNo) it.pin = { title: a.title, lat: a.lat, lng: a.lng }
  if (form.kind === 'ABROAD' && !form.cityId && a.cityId && country.value?.zones.length === 1) form.cityId = a.cityId
  cancelPin()
  clearResults()
  keyword.value = ''
  items.value.push(it)
  activeKey.value = it.key
  toast.ok(`${formatDay(day.value)}에 ${a.title}을(를) 담았어요`)
}
const touchEnd = (it) => (it.endRaw = null)

// ---- 경로 (B6) ----
const routeInfo = ref(null)
const routeFailed = ref(false)
const located = it => it?.lat != null && it.lng != null
const routeStops = computed(() => dayItems.value.filter(located).slice(0, 30))
watch(routeStops, (pts, _, onCleanup) => {
  routeInfo.value = null
  routeFailed.value = false
  if (pts.length < 2) return
  let current = true
  const timer = setTimeout(async () => {
    try {
      const res = await planApi.route(pts.map((it) => ({ lat: it.lat, lng: it.lng })))
      if (current) routeInfo.value = res
    } catch {
      if (current) routeFailed.value = true
    }
  }, 400)
  onCleanup(() => { current = false; clearTimeout(timer) })
}, { immediate: true })

// 직선 거리와 달리 실제 길찾기는 사용자가 선택한 구간만 외부 지도에서 연다.
const provider = computed(() => form.kind === 'KR' ? '카카오맵' : 'Google 지도')
const modes = [
  { name: '도보', icon: 'bi-person-walking', kakao: 'walk', google: 'walking' },
  { name: '차량', icon: 'bi-car-front', kakao: 'car', google: 'driving' },
]
function directions(from, to, mode) {
  const coords = it => `${it.lat},${it.lng}`
  if (form.kind === 'KR') {
    const point = it => `${encodeURIComponent(it.placeName.replaceAll(',', ' '))},${coords(it)}`
    return `https://map.kakao.com/link/by/${mode.kakao}/${point(from)}/${point(to)}`
  }
  const query = new URLSearchParams({ api: '1', origin: coords(from), destination: coords(to), travelmode: mode.google })
  return 'https://www.google.com/maps/dir/?' + query
}
const legs = computed(() => dayItems.value.slice(0, -1).map((from, i) => {
  const to = dayItems.value[i + 1]
  if (!located(from) || !located(to)) return null
  const index = routeStops.value.indexOf(from)
  return {
    distance: routeInfo.value?.segments.find(s => s.fromIndex === index)?.distanceM,
    links: modes.map(mode => ({ ...mode, href: directions(from, to, mode) })),
  }
}))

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
    ...(form.kind === 'ABROAD' && !form.cityId ? { countryCode: form.countryCode, timeZone: form.timeZone } : {}),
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
        id: it.id, seq: seqOfDay[it.date], attractionNo: it.attractionNo, pin: it.pin, startAt: `${it.date}T${it.start}`, endAt,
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
  if (form.kind === 'ABROAD' && !form.cityId && !country.value) return '여행할 나라를 선택해 주세요'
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
    form.cityId = res.cityId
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
  <div class="mm-split planner">
    <section class="mm-panel" aria-labelledby="plan-title">
      <div class="panel-head">
        <RouterLink :to="{ name: 'plans' }" class="back" aria-label="내 일정으로"><i class="bi bi-chevron-left" aria-hidden="true"></i></RouterLink>
        <h1 id="plan-title" class="mb-0 text-truncate">{{ planId ? form.title || '일정' : '새 일정 만들기' }}</h1>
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
            <button type="button" :class="{ on: form.kind === 'KR' }" :disabled="!!postId || items.length > 0" @click="form.kind = 'KR'; form.cityId = null; form.savedCurrency = ''">국내</button>
            <button type="button" :class="{ on: form.kind === 'ABROAD' }" :disabled="!!postId || items.length > 0" @click="form.kind = 'ABROAD'">해외</button>
          </div>
          <select v-if="form.kind === 'KR'" v-model.number="form.areaCode" class="form-select mb-1" aria-label="여행할 시도" :disabled="!!postId">
            <option v-for="s in SIDOS" :key="s.code" :value="s.code">{{ s.label }}</option>
          </select>
          <template v-else>
            <button v-if="catalogError" type="button" class="btn mm-btn-quiet" @click="loadCountries">나라 목록 다시 불러오기</button>
            <PlanCountry v-else :countries="countries" :selected="form.countryCode" :disabled="!!postId || items.length > 0" @select="chooseCountry" />
            <select v-if="country?.zones.length > 1" v-model="form.timeZone" class="form-select mt-2" aria-label="현지 시간대"
              :disabled="!!postId || items.length > 0" @change="form.cityId = null">
              <option v-for="z in country.zones" :key="z.id" :value="z.id">{{ z.id.replaceAll('_', ' ') }}</option>
            </select>
          </template>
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
        <form class="search" role="search" @submit.prevent="search()" @keydown.esc="clearResults">
          <label class="visually-hidden" for="pl-keyword">장소 찾기</label>
          <div class="input-group">
            <input id="pl-keyword" type="search" autocomplete="off" v-model="keyword" class="form-control" :placeholder="form.kind === 'KR' ? '장소 이름으로 찾기' : '장소 이름 검색 · 한글, 영문, 현지어'" />
            <button type="submit" class="btn mm-btn-quiet" :disabled="searching"><i class="bi bi-search" aria-hidden="true"></i><span class="visually-hidden">찾기</span></button>
          </div>
          <small v-if="form.kind === 'ABROAD'" class="text-secondary">해외 검색어는 Wikidata·Photon에 전송될 수 있어요. © <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a></small>
          <div v-if="suggestions.length" class="suggestions">
            <button v-for="name in suggestions" :key="name[0]" type="button" @click="complete(name)">{{ name[0] }}</button>
          </div>
          <p v-if="searching" role="status" class="small mt-2 mb-0">장소를 찾고 있어요…</p>
          <p v-if="searchError" class="small text-secondary mt-2 mb-0" role="status">{{ searchError }}</p>
        </form>
        <ul v-if="results.length" class="results list-unstyled m-0" aria-label="찾은 장소">
          <li v-for="(a, i) in results" :key="i">
            <button type="button" class="pick" :aria-pressed="preview === a" @click="showPlace(a)">
              <img v-if="a.imageUrl" :src="a.imageUrl" alt="" class="mm-thumb small-thumb" loading="lazy" />
              <i v-else class="bi bi-geo-alt-fill" aria-hidden="true"></i>
              <span class="min-w-0 flex-grow-1">
                <strong class="d-block text-truncate">{{ a.title }}</strong>
                <small class="d-block text-truncate">{{ [a.original, a.address].filter(Boolean).join(' · ') }}</small>
              </span>
              <span class="locate">지도 보기</span>
            </button>
          </li>
          <li class="text-end p-2"><button type="button" class="btn btn-link btn-sm text-secondary" @click="clearResults">검색 결과 닫기</button></li>
        </ul>

        <!-- 그날의 일정 -->
        <div class="day-head">
          <strong>{{ day ? formatDay(day) : '날짜를 골라 주세요' }}</strong>
          <span v-if="dayItems.length" class="text-secondary small">{{ dayItems.length }}곳 · 머무는 시간 {{ formatMinutes(totalMinutes) }}</span>
        </div>
        <p v-if="legs.some(Boolean)" class="route-note">점선은 직선 거리예요. 도보·차량 길찾기는 {{ provider }}에서 열려요.</p>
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
                    <MoneyInput :id="`co-${it.key}`" v-model="it.cost" class="form-control form-control-sm" :placeholder="`비용 (${currency})`" :disabled="it.locked" /></div>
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
              <template v-if="legs[i]">
                <span v-if="legs[i].distance != null">직선 {{ formatDistance(legs[i].distance) }}</span>
                <a v-for="link in legs[i].links" :key="link.name" :href="link.href" target="_blank" rel="noopener noreferrer"
                  :aria-label="`${it.placeName}에서 ${dayItems[i + 1].placeName}까지 ${link.name} 길찾기, ${provider} 새 창`">
                  <i class="bi" :class="link.icon" aria-hidden="true"></i> {{ link.name }}
                  <i class="bi bi-arrow-up-right" aria-hidden="true"></i>
                </a>
              </template>
              <span v-else>좌표가 없어 길찾기를 제공할 수 없어요.</span>
            </div>
          </li>
        </ol>
        <p v-if="routeFailed" class="small text-secondary px-4">직선 거리를 불러오지 못했어요. 도보·차량 길찾기는 이용할 수 있어요.</p>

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

    <div ref="mapBox" class="mm-map">
      <GeoMap ref="geo" :picking="picking" :draft-pin="preview || draftPin" @pick="draftPin = $event" :points="mapPoints" :line="dayItems.every(located)" :active-id="activeKey" @select="focus" />
      <button type="button" class="pin-toggle" :aria-pressed="picking" :disabled="!day || saving"
        @click="picking ? cancelPin() : (clearResults(), picking = true)">
        <i class="bi bi-geo-alt-fill"></i> {{ picking ? '핀 지정 취소' : '지도에 핀 찍기' }}
      </button>
      <div v-if="preview" class="pin-panel preview" @keydown.esc="preview = null">
        <div class="min-w-0 flex-grow-1">
          <strong class="d-block text-truncate">{{ preview.title }}</strong>
          <small class="d-block text-truncate">{{ preview.address || [preview.lat, preview.lng].join(', ') }}</small>
        </div>
        <button class="btn btn-coral text-nowrap" :disabled="saving || !day" @click="add(preview)">일정에 담기</button>
        <button class="btn-close" aria-label="미리보기 닫기" @click="preview = null"></button>
      </div>
      <div v-if="picking" class="pin-panel" @keydown.esc="cancelPin">
        <strong v-if="!draftPin" role="status">지도에서 원하는 위치를 눌러 주세요</strong>
        <form v-else @submit.prevent="pinName.trim() && add({ ...draftPin, title: pinName.trim(), manual: true })">
          <small>비공개로 추가 · {{ draftPin.lat.toFixed(5) }}, {{ draftPin.lng.toFixed(5) }}</small>
          <div class="d-flex gap-2 mt-1">
            <input v-model="pinName" class="form-control" aria-label="핀 이름" placeholder="장소 이름" maxlength="150" required />
            <button type="submit" class="btn btn-coral text-nowrap" :disabled="!pinName.trim()">일정에 담기</button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<style scoped>
.panel-head { display: flex; align-items: center; gap: var(--mm-sp-2); padding: 8px 4px 18px; border-bottom: 1px solid var(--mm-line); }
.back { color: var(--mm-ink); font-size: var(--mm-fs-lg); line-height: 1; }
.info { padding: var(--mm-sp-4); border-bottom: 1px solid var(--mm-line); }
.day-tabs button.on { background: var(--mm-ink); border-color: var(--mm-ink); color: #fff; }
.day-date { font-size: var(--mm-fs-sm); }
.results .pick, .pin-panel.preview { display: flex; align-items: center; gap: 12px; text-align: left; }
.results .pick { width: 100%; padding: 12px; border: none; color: var(--mm-ink); background: white; border-radius: 12px; }
.pick i { background: #edf2f7; border-radius: 13px; padding: 10px 13px; }
.pick small, .preview small { color: #566479; font-size: 13px; }
.pick .locate { flex: none; font-size: 12px; font-weight: 650; }
.results .pick:hover, .results .pick[aria-pressed=true] { background: #fff0e9; }
.pick[aria-pressed=true] i { color: white; background: var(--mm-coral-dark); }
.suggestions { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.search .suggestions button { background: #edf2f7; color: var(--mm-ink); font-size: 14px; min-height: 34px; border: none; padding-inline: 12px; }
.pin-panel.preview { width: min(440px, 94%); padding: 14px; }
.preview .btn-close { flex: none; }
@media(max-width:767px) {
  .pin-panel.preview { left: 8px; transform: none; width: calc(100% - 60px); padding: 9px; gap: 6px; }
  .preview .btn-coral { padding: 8px; font-size: 13px; }
}
.results { border-top: 1px solid var(--mm-line); border-bottom: 1px solid var(--mm-line); max-height: 320px; overflow-y: auto; }
.small-thumb { width: 56px; height: 56px; }
.mm-num.muted { background: var(--mm-muted); }
.planner { width: min(1200px, 92%); margin: auto; padding: 20px 0; gap: 24px; color: var(--mm-ink); letter-spacing: -.025em; }
.mm-panel { border: 0; width: 39%; min-width: 350px; }
.mm-panel-body { scrollbar-width: thin; }
#plan-title { font-family: inherit; font-size: 24px; font-weight: 800; letter-spacing: -.035em; }
.pin-toggle, .pin-panel { position: absolute; z-index: 500; background: white; box-shadow: 0 4px 18px #162b4226; font-size: .88rem; }
.pin-toggle { top: 14px; right: 14px; border: 0; border-radius: 24px; padding: 11px 16px; font-weight: 700; }
.pin-toggle i { color: var(--mm-coral-dark); }
.pin-toggle[aria-pressed=true] { background: #222; color: white; }
.pin-panel { bottom: 24px; left: 50%; transform: translateX(-50%); border-radius: 16px; width: min(380px, 94%); padding: 12px; text-align: center; }
.mm-map { position: relative; overflow: hidden; border-radius: 20px; }
.day-tabs { display: flex; gap: 8px; overflow-x: auto; padding: 14px 0; }
.day-tabs button { flex: none; display: grid; text-align: left; padding: 9px 15px; border: none; border-radius: 13px; background: var(--mm-surface); }
.day-no { font-size: 15px; font-weight: 700; }
.search { padding: 0 4px 10px; }
.search input, .search button { border-radius: 12px; min-height: 45px; }
.search button { background: var(--mm-ink); color: white; padding-inline: 18px; }
.day-head { display: flex; align-items: baseline; justify-content: space-between; padding: 10px 4px; }
.route-note { margin: 0 4px 14px; font-size: 13px; color: var(--mm-muted); word-break: keep-all; }
.stop { border: 0; padding: 0 5px 0 0; }
.stop > div:first-child { border-radius: 16px; background: var(--mm-surface); padding: 16px; }
.stop .form-check-input:checked { background-color: var(--mm-route); border-color: var(--mm-route); }
.stop.active > div:first-child { box-shadow: inset 0 0 0 2px var(--mm-coral); }
.stop .mm-item-title { font-size: 18px; font-weight: 750; }
.stop .mm-num:not(.muted) { background: var(--mm-ink); }
.leg { margin: 4px 0 4px 28px; padding: 6px 0 6px 14px; border-left: 2px dashed var(--mm-route); font-size: 14px; color: #086e71; display: flex; flex-wrap: wrap; align-items: center; gap: 8px; font-weight: 650; }
.leg span { margin-right: auto; }
.leg a { color: var(--mm-ink); text-decoration: none; border: 1px solid var(--mm-line-strong); padding: 8px 12px; border-radius: 20px; }
.leg a:hover { background: var(--mm-route-tint); }
.leg .bi-arrow-up-right { font-size: 11px; }
.warn { display: flex; gap: var(--mm-sp-2); margin: var(--mm-sp-3) var(--mm-sp-4); padding: var(--mm-sp-3); border-radius: var(--mm-r-sm); background: var(--mm-danger-bg); color: var(--mm-danger); font-size: var(--mm-fs-sm); }
.panel-foot { padding: 14px 0 0; border-top: 1px solid var(--mm-line); background: #fff; }
.panel-foot button { padding-block: 12px; border-radius: 13px; font-weight: 650; }
@media (max-width: 767px) {
  .planner { gap: 14px; padding: 10px 0 24px; }
  .mm-panel { width: 100%; min-width: 0; }
  .mm-map { height: 33vh; min-height: 240px; }
  .leg { margin-left: 14px; padding-left: 8px; font-size: 13px; gap: 4px; }
  .leg a { padding: 9px 7px; }
  .panel-foot button { font-size: 14px; }
  .info input[type=date] { min-width: 0; font-size: 14px; padding-inline: 6px; }
}
@media (max-width: 374px) {
  .info .col-6 { width: 100%; }
  .stop input[type=time] { min-width: 0; padding-inline: 3px; }
}
</style>
