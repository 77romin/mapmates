<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import MateCard from '@/components/mate/MateCard.vue'
import { mateApi } from '@/api/mate'
import { useAuthStore } from '@/stores/auth'
import { COUNTRIES, GENDERS } from '@/utils/codes'
import { CATEGORIES, PURPOSES, SIDOS } from '@/utils/trip'

/** 동행 모집 목록·필터 (S01, C1). 카드를 누르면 모집글 상세(S04)로 간다. */
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const SIZE = 12
const empty = () => ({
  countryCode: '', areaCode: '', startDate: '', endDate: '', purpose: '', maxBudgetKrw: '', category: '',
  gender: '', partialAvailable: false, excludeClosingSoon: false, closed: false, sort: 'NEW',
})
// 홈의 지역 카드(C13)에서 오면 나라·지역이 걸려 있다. 해외 도시는 필터 칸이 없어 이름 칩으로 보여 준다
const q = route.query
const f = reactive({
  ...empty(), category: q.category || '', sort: q.sort || 'NEW',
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
  for (const k of ['countryCode', 'startDate', 'endDate', 'purpose', 'category', 'gender']) if (f[k]) p[k] = f[k]
  if (f.countryCode === 'KR' && f.areaCode) p.areaCode = f.areaCode
  if (city.value) p.cityId = city.value.id
  if (f.maxBudgetKrw !== '') p.maxBudgetKrw = Number(f.maxBudgetKrw)
  if (f.partialAvailable) p.partialAvailable = true
  if (f.excludeClosingSoon) p.excludeClosingSoon = true
  return p
}

async function load() {
  error.value = ''
  if (f.startDate && f.endDate && f.endDate < f.startDate) {
    error.value = '끝 날짜는 시작 날짜와 같거나 뒤여야 해요'
    return
  }
  loading.value = true
  try {
    res.value = await mateApi.search(params())
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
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
  <div class="mm-page">
    <div class="d-flex flex-wrap align-items-center justify-content-between gap-3 mb-3">
      <h1 class="mm-title mb-0">동행 모집</h1>
      <div class="d-flex gap-2">
        <RouterLink :to="{ name: 'mates-map' }" class="btn mm-btn-quiet"><i class="bi bi-map me-1" aria-hidden="true"></i>지도로 찾기</RouterLink>
        <button type="button" class="btn btn-coral" @click="write"><i class="bi bi-pencil-square me-1" aria-hidden="true"></i>모집글 쓰기</button>
      </div>
    </div>

    <p v-if="city" class="mb-3">
      <span class="badge rounded-pill bg-ink fs-6 fw-normal">
        <i class="bi bi-geo-alt" aria-hidden="true"></i> {{ city.name }}
        <button type="button" class="btn btn-link btn-sm p-0 ms-1 text-white" :aria-label="`${city.name} 조건 빼기`" @click="clearCity"><i class="bi bi-x-lg" aria-hidden="true"></i></button>
      </span>
    </p>

    <RouterLink v-if="auth.isLogin" :to="{ name: 'match' }" class="guide mb-4">
      <i class="bi bi-stars" aria-hidden="true"></i>
      <span><strong>취향이 맞는 동행을 찾고 있나요?</strong> 여행지와 기간을 알려 주면 잘 맞는 순서로 골라 드려요.</span>
      <i class="bi bi-chevron-right ms-auto" aria-hidden="true"></i>
    </RouterLink>

    <div class="d-flex flex-wrap gap-2 mb-3" role="group" aria-label="분류">
      <button type="button" class="btn btn-sm rounded-pill" :class="!f.category ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="!f.category" @click="pickCategory('')">전체</button>
      <button v-for="c in CATEGORIES" :key="c.code" type="button" class="btn btn-sm rounded-pill"
        :class="f.category === c.code ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="f.category === c.code" @click="pickCategory(c.code)">{{ c.label }}</button>
    </div>

    <form class="mm-card p-3 mb-4" novalidate @submit.prevent="apply">
      <div class="row g-2 align-items-end">
        <div class="col-6 col-md-2">
          <label class="form-label small" for="ml-country">나라</label>
          <select id="ml-country" v-model="f.countryCode" class="form-select form-select-sm" @change="f.areaCode = ''">
            <option value="">전체</option>
            <option v-for="c in COUNTRIES" :key="c.code" :value="c.code">{{ c.label }}</option>
          </select>
        </div>
        <div v-if="f.countryCode === 'KR'" class="col-6 col-md-2">
          <label class="form-label small" for="ml-area">지역</label>
          <select id="ml-area" v-model="f.areaCode" class="form-select form-select-sm">
            <option value="">전체</option>
            <option v-for="s in SIDOS" :key="s.code" :value="s.code">{{ s.label }}</option>
          </select>
        </div>
        <div class="col-6 col-md-2">
          <label class="form-label small" for="ml-from">시작 날짜</label>
          <input id="ml-from" v-model="f.startDate" type="date" class="form-control form-control-sm" />
        </div>
        <div class="col-6 col-md-2">
          <label class="form-label small" for="ml-to">끝 날짜</label>
          <input id="ml-to" v-model="f.endDate" type="date" class="form-control form-control-sm" :min="f.startDate" />
        </div>
        <div class="col-6 col-md-2">
          <label class="form-label small" for="ml-sort">정렬</label>
          <select id="ml-sort" v-model="f.sort" class="form-select form-select-sm" @change="apply">
            <option value="NEW">새로 올라온</option>
            <option value="START_DATE">곧 출발</option>
            <option value="DEADLINE">마감 가까운</option>
          </select>
        </div>
        <div class="col-6 col-md-2 d-flex gap-2">
          <button type="submit" class="btn btn-sm bg-ink flex-fill">찾기</button>
          <button type="button" class="btn btn-sm mm-btn-quiet" :aria-expanded="showMore" @click="showMore = !showMore">
            <i class="bi bi-sliders" aria-hidden="true"></i><span class="visually-hidden">조건 더 보기</span>
          </button>
        </div>
      </div>

      <div v-if="showMore" class="row g-2 mt-1 align-items-end">
        <div class="col-6 col-md-3">
          <label class="form-label small" for="ml-purpose">목적</label>
          <select id="ml-purpose" v-model="f.purpose" class="form-select form-select-sm">
            <option value="">전체</option>
            <option v-for="p in PURPOSES" :key="p.code" :value="p.code">{{ p.label }}</option>
          </select>
        </div>
        <div class="col-6 col-md-3">
          <label class="form-label small" for="ml-budget">내 예산 (원)</label>
          <input id="ml-budget" v-model="f.maxBudgetKrw" type="number" min="0" step="10000" class="form-control form-control-sm" placeholder="예: 100000" />
        </div>
        <div class="col-6 col-md-3">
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
          <button type="button" class="btn btn-link btn-sm p-0 ms-auto text-secondary" @click="reset">조건 지우기</button>
        </div>
      </div>
    </form>

    <p v-if="!loading && !error" class="small text-secondary mb-3" aria-live="polite">모집글 {{ res.total }}개</p>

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
    <ul v-else class="grid list-unstyled m-0">
      <li v-for="p in res.items" :key="p.postId"><MateCard :post="p" /></li>
    </ul>

    <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="page <= 1" @click="goPage(page - 1)">이전</button>
      <span class="small text-secondary">{{ page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="page >= pageCount" @click="goPage(page + 1)">다음</button>
    </nav>
  </div>
</template>

<style scoped>
.guide { display: flex; align-items: center; gap: var(--mm-sp-3); padding: var(--mm-sp-3) var(--mm-sp-4); border-radius: var(--mm-r-md); background: var(--mm-coral-tint); color: var(--mm-coral-darker); text-decoration: none; font-size: var(--mm-fs-sm); }
.guide:hover { background: var(--mm-line); }
.grid { display: grid; gap: var(--mm-sp-4); }
@media (min-width: 768px) { .grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (min-width: 992px) { .grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
.skel-cover { aspect-ratio: 16 / 10; }
</style>
