<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import MateCard from '@/components/mate/MateCard.vue'
import MoneyInput from '@/components/MoneyInput.vue'
import { mateApi } from '@/api/mate'
import { useAuthStore } from '@/stores/auth'
import { GENDERS } from '@/utils/codes'
import { useCountries } from '@/utils/countries'
import { CATEGORIES, PURPOSES, SIDOS } from '@/utils/trip'

/** 동행 모집 목록·필터 (S01, C1). 카드를 누르면 모집글 상세(S04)로 간다. */
const auth = useAuthStore()
const countries = useCountries()
const route = useRoute()
const router = useRouter()

const SIZE = 12
const empty = () => ({
  keyword: '', countryCode: '', areaCode: '', startDate: '', endDate: '', purpose: '', maxBudgetKrw: '', category: '',
  gender: '', partialAvailable: false, excludeClosingSoon: false, closed: false, sort: 'NEW',
})
// 홈의 지역 카드(C13)에서 오면 나라·지역이 걸려 있다. 해외 도시는 필터 칸이 없어 이름 칩으로 보여 준다
const q = route.query
const f = reactive({
  ...empty(), keyword: q.keyword || '', category: q.category || '', sort: q.sort || 'NEW',
  countryCode: q.countryCode || (q.areaCode ? 'KR' : ''), areaCode: q.areaCode ? Number(q.areaCode) : '',
})
const city = ref(q.cityId ? { id: Number(q.cityId), name: q.place || '고른 도시' } : null)
const page = ref(1)
const res = ref({ items: [], total: 0 })
const loading = ref(true)
const error = ref('')
const showMore = ref(false)

function params() {
  const p = { page: page.value, size: SIZE, sort: f.sort, status: f.closed ? 'CLOSED' : 'OPEN' }
  for (const k of ['keyword', 'countryCode', 'startDate', 'endDate', 'purpose', 'category', 'gender']) if (f[k]) p[k] = f[k]
  if (f.countryCode === 'KR' && f.areaCode) p.areaCode = f.areaCode
  if (city.value) p.cityId = city.value.id
  if (f.maxBudgetKrw !== '') p.maxBudgetKrw = Number(f.maxBudgetKrw)
  if (f.partialAvailable) p.partialAvailable = true
  if (f.excludeClosingSoon) p.excludeClosingSoon = true
  return p
}

const categories = [{ code: '', label: '전체' }, ...CATEGORIES]
const icons = { '': 'grid', SEA: 'water', HIKING: 'tree', FOOD: 'cup-hot', PHOTO: 'camera', HISTORY: 'bank', CITY: 'buildings', REST: 'sun' }
const extraCount = computed(() => [f.purpose, f.maxBudgetKrw !== '', f.gender, f.partialAvailable, f.excludeClosingSoon, f.closed].filter(Boolean).length)
const filtered = computed(() => f.keyword || city.value || f.countryCode || f.startDate || f.endDate || f.category || extraCount.value)

let requestId = 0
async function load() {
  const id = ++requestId
  error.value = ''
  if (f.startDate && f.endDate && f.endDate < f.startDate) {
    loading.value = false
    error.value = '끝 날짜는 시작 날짜와 같거나 뒤여야 해요'
    return
  }
  loading.value = true
  try {
    const result = await mateApi.search(params())
    if (id === requestId) res.value = result
  } catch (e) {
    if (id === requestId) error.value = e.message
  } finally {
    if (id === requestId) loading.value = false
  }
}
onMounted(load)

function apply() {
  page.value = 1
  load()
}
function clearCity() {
  city.value = null
  apply()
}
function reset() {
  city.value = null
  Object.assign(f, empty())
  apply()
}
function pickCategory(code) {
  f.category = f.category === code ? '' : code
  apply()
}
const pageCount = computed(() => Math.max(1, Math.ceil(res.value.total / SIZE)))
function goPage(n) {
  page.value = n
  load()
  window.scrollTo({ top: 0 })
}
function write() {
  // 모집글은 내 일정에서 시작한다 (S22 → S06)
  router.push(auth.isLogin ? { name: 'plans' } : { name: 'login', query: { next: '/plans' } })
}
</script>

<template>
  <div class="directory">
    <header class="heading">
      <h1>동행 모집</h1>
      <RouterLink :to="{ name: 'mates-map' }" class="map-link"><i class="bi bi-map" aria-hidden="true"></i> 지도로 찾기</RouterLink>
      <button type="button" class="btn btn-coral write" @click="write"><i class="bi bi-plus-lg" aria-hidden="true"></i> 모집글 쓰기</button>
    </header>

    <form @submit.prevent="apply">
      <label class="keyword">
        <i class="bi bi-search" aria-hidden="true"></i>
        <input id="ml-keyword" v-model.trim="f.keyword" type="search" maxlength="50" enterkeyhint="search" aria-label="키워드 검색" placeholder="제목, 장소, 도시로 검색 (예: 타임스 스퀘어)" />
      </label>
      <div class="search-bar">
        <div class="places">
          <label class="field">
            <span><i class="bi bi-geo-alt" aria-hidden="true"></i> 여행지</span>
            <select id="ml-country" v-model="f.countryCode" @change="f.areaCode = ''; city = null">
              <option value="">모든 나라</option>
              <option v-for="c in countries" :key="c.code" :value="c.code">{{ c.label }}</option>
            </select>
          </label>
          <label v-if="f.countryCode === 'KR'" class="field">
            <span>지역</span>
            <select id="ml-area" v-model="f.areaCode">
              <option value="">전국</option>
              <option v-for="s in SIDOS" :key="s.code" :value="s.code">{{ s.label }}</option>
            </select>
          </label>
          <button v-if="city" class="city" type="button" :aria-label="`${city.name} 조건 빼기`" @click="clearCity">
            {{ city.name }} <i class="bi bi-x" aria-hidden="true"></i>
          </button>
        </div>
        <label class="field">
          <span><i class="bi bi-calendar4" aria-hidden="true"></i> 시작일</span>
          <input id="ml-from" v-model="f.startDate" type="date" />
        </label>
        <label class="field">
          <span><i class="bi bi-calendar4" aria-hidden="true"></i> 종료일</span>
          <input id="ml-to" v-model="f.endDate" type="date" :min="f.startDate" />
        </label>
        <button type="button" class="more" :aria-expanded="showMore" aria-controls="extra" @click="showMore = !showMore">
          <i class="bi bi-sliders" aria-hidden="true"></i> 상세 필터 <b v-if="extraCount">{{ extraCount }}</b>
        </button>
        <button type="submit" class="find"><i class="bi bi-search" aria-hidden="true"></i> 찾기</button>
      </div>
      <div v-show="showMore" id="extra" class="row g-3 m-0 pb-3 px-2">
        <div class="col-6 col-md-4">
          <label class="form-label small" for="ml-purpose">목적</label>
          <select id="ml-purpose" v-model="f.purpose" class="form-select form-select-sm">
            <option value="">전체</option>
            <option v-for="p in PURPOSES" :key="p.code" :value="p.code">{{ p.label }}</option>
          </select>
        </div>
        <div class="col-6 col-md-4">
          <label class="form-label small" for="ml-budget">내 예산 (원)</label>
          <MoneyInput id="ml-budget" v-model="f.maxBudgetKrw" class="form-control form-control-sm" placeholder="예: 100,000" />
        </div>
        <div class="col-6 col-md-4">
          <label class="form-label small" for="ml-gender">바라는 동행 성별</label>
          <select id="ml-gender" v-model="f.gender" class="form-select form-select-sm">
            <option value="">상관없음</option>
            <option v-for="g in GENDERS.filter((x) => x.code !== 'OTHER')" :key="g.code" :value="g.code">{{ g.label }}</option>
          </select>
        </div>
        <div class="col-12 d-flex flex-wrap gap-3 small">
          <label class="form-check m-0"><input v-model="f.partialAvailable" type="checkbox" class="form-check-input" /> 부분 동행 가능</label>
          <label class="form-check m-0"><input v-model="f.excludeClosingSoon" type="checkbox" class="form-check-input" /> 마감 임박 빼기</label>
          <label class="form-check m-0"><input v-model="f.closed" type="checkbox" class="form-check-input" /> 마감된 글 보기</label>
          <button type="submit" class="apply ms-auto">조건 적용</button>
        </div>
      </div>
    </form>

    <div class="categories" role="group" aria-label="여행 분류">
      <button v-for="c in categories" :key="c.code" type="button" :aria-pressed="f.category === c.code" @click="pickCategory(c.code)">
        <i :class="['bi', 'bi-' + icons[c.code]]" aria-hidden="true"></i>{{ c.label }}
      </button>
    </div>

    <div class="results">
      <h2 aria-live="polite">모집글 <span v-if="!loading && !error">{{ res.total }}개</span></h2>
      <button v-if="filtered" type="button" class="reset" @click="reset"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i> 초기화</button>
      <RouterLink v-if="auth.isLogin" :to="{ name: 'match' }" class="guide"><i class="bi bi-stars" aria-hidden="true"></i> 취향으로 찾기</RouterLink>
      <select id="ml-sort" v-model="f.sort" aria-label="모집글 정렬" @change="apply">
        <option value="NEW">최신순</option>
        <option value="START_DATE">출발순</option>
        <option value="DEADLINE">마감순</option>
      </select>
    </div>

    <div v-if="loading" class="grid" aria-busy="true" aria-label="모집글을 불러오는 중">
      <div v-for="n in 6" :key="n" class="mm-card overflow-hidden"><div class="mm-skel skel-cover"></div><div class="p-3"><div class="mm-skel mm-skel-line w-75"></div><div class="mm-skel mm-skel-line w-50"></div></div></div>
    </div>
    <div v-else-if="error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i><p>{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>
    <div v-else-if="!res.items.length" class="mm-empty">
      <i class="bi bi-signpost-2" aria-hidden="true"></i>
      <p>조건에 맞는 모집글이 아직 없어요.<br />조건을 넓히거나, 첫 모집글을 올려 보세요.</p>
      <button type="button" class="btn mm-btn-quiet" @click="write">모집글 쓰기</button>
    </div>
    <ul v-else class="grid list-unstyled m-0" :class="{ single: res.total === 1 }">
      <li v-for="p in res.items" :key="p.postId"><MateCard :post="p" :featured="res.total === 1" /></li>
    </ul>

    <nav v-if="!loading && !error && pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="page <= 1" @click="goPage(page - 1)">이전</button>
      <span class="small text-secondary">{{ page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="page >= pageCount" @click="goPage(page + 1)">다음</button>
    </nav>
  </div>
</template>

<style scoped>
.directory { width: min(1200px, 92%); margin: 40px auto 80px; color: var(--mm-ink); letter-spacing: -.025em; }
.heading, .results, .places, .categories { display: flex; align-items: center; }
.heading { gap: 24px; margin-bottom: 26px; }
h1 { margin: 0 auto 0 0; font-size: clamp(26px, 3vw, 40px); font-weight: 800; letter-spacing: -.045em; }
.map-link, .guide { color: inherit; text-decoration: none; font-weight: 650; }
.map-link i, .write i, .find i, .more i { margin-right: 5px; }
.write { padding: 12px 20px; font-weight: 700; border-radius: var(--mm-r-md); }
form { border: 1px solid var(--mm-line); border-radius: var(--mm-r-lg); box-shadow: 0 5px 22px #1f2a440d; }
.keyword { display: flex; align-items: center; gap: 10px; padding: 14px 28px; border-bottom: 1px solid var(--mm-line); }
.keyword i { color: var(--mm-coral-dark); }
.keyword input { flex: 1; min-width: 0; border: 0; background: none; color: var(--mm-ink); font-size: 15px; font-weight: 550; }
.search-bar { display: grid; grid-template-columns: 1.4fr 1fr 1fr auto auto; align-items: center; gap: 12px; padding: 16px; }
.places { gap: 8px; }
.places .field { flex: 1; }
.field { min-width: 0; padding: 0 12px; }
.search-bar > .field { border-left: 1px solid var(--mm-line); padding-left: 24px; }
.field span { display: block; font-size: 14px; font-weight: 700; }
.field i { color: var(--mm-coral-dark); margin-right: 3px; }
.field select, .field input, #ml-sort { background: white; color: var(--mm-muted); border: 0; font-weight: 550; font-size: 15px; padding: 0; }
.field select, .field input { display: block; width: 100%; margin-top: 5px; height: 26px; min-width: 0; }
.search-bar button { border-radius: var(--mm-r-md); font-weight: 650; border: 0; padding: 15px 22px; white-space: nowrap; }
.more, .city { color: var(--mm-ink); background: var(--mm-surface); }
.more[aria-expanded=true], .more:hover, .city:hover { background: var(--mm-route-tint); }
.more b, .guide, .results span, .map-link:hover, .apply { color: var(--mm-coral-dark); }
.find { background: var(--mm-ink); color: white; }
.find:hover { background: var(--mm-coral-dark); }
#extra { border-top: 1px solid var(--mm-line); }
.apply, .reset, .categories button { border: none; background: none; font-weight: 650; }
.categories { gap: clamp(20px, 3vw, 42px); margin-top: 24px; border-bottom: 1px solid var(--mm-line); overflow-x: auto; scrollbar-width: thin; }
.categories button { padding: 10px 4px 16px; color: var(--mm-muted); white-space: nowrap; border-bottom: 3px solid transparent; }
.categories i { margin-right: 8px; font-size: 19px; vertical-align: middle; }
.categories button[aria-pressed=true] { color: var(--mm-ink); border-color: var(--mm-coral); }
.categories button:hover, .categories button[aria-pressed=true] i { color: var(--mm-coral-dark); }
.categories button:focus-visible { outline-offset: -3px; }
.results { margin: 22px 0 18px; gap: 14px; flex-wrap: wrap; font-size: 14px; }
.results h2 { margin: 0; font-size: 19px; font-weight: 750; }
.reset { padding: 0; color: var(--mm-muted); }
#ml-sort { margin-left: auto; padding-block: 7px; }
.grid { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); gap: 35px 23px; }
.grid.single { grid-template-columns: minmax(0,1fr); }
.skel-cover { aspect-ratio: 1.62; }
@media (max-width: 1020px) {
  .search-bar { grid-template-columns: repeat(4,minmax(0,1fr)); }
  .places, .search-bar button:not(.city) { grid-column: span 2; }
  .search-bar > .field { padding: 0 6px; }
  .field input { font-size: 14px; }
  .grid { grid-template-columns: repeat(2,minmax(0,1fr)); }
}
@media (max-width: 760px) {
  .directory { margin-top: 24px; }
  .heading { gap: 12px; margin-bottom: 18px; font-size: 14px; }
  .write { font-size: 14px; padding: 10px 12px; }
  .write i, .map-link i { margin-right: 0; }
  .search-bar { grid-template-columns: repeat(2,minmax(0,1fr)); padding: 12px; gap: 10px; }
  .places { padding-bottom: 10px; border-bottom: 1px solid var(--mm-line); }
  .field { padding: 0 6px; }
  .keyword { padding: 12px 18px; }
  .search-bar > .field { border: none; }
  .search-bar button:not(.city) { grid-column: span 1; }
  .search-bar button { font-size: 14px; padding: 12px 6px; }
  .categories { margin-top: 12px; gap: 0; scrollbar-width: thin; }
  .categories button { flex: 1 0 40px; font-size: 14px; padding: 10px 3px; }
  .categories i { display: block; margin: 0 0 3px; font-size: 21px; }
  .results { margin: 12px 0; gap: 8px; }
  .results h2 { font-size: 16px; }
  .guide { order: 1; width: 100%; }
  .grid { grid-template-columns: minmax(0,1fr); gap: 28px; }
}
@media (max-width: 380px) {
  .heading { gap: 8px; }
  h1 { font-size: 22px; }
  .map-link i, .write i { display: none; }
  .field input { font-size: 12px; }
}
@media (prefers-reduced-motion: no-preference) {
  .categories button, .search-bar button { transition: color .2s, background-color .2s, border-color .2s; }
}
</style>
