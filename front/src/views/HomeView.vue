<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import MateCard from '@/components/mate/MateCard.vue'
import HomeTour from '@/components/HomeTour.vue'
import { mateApi } from '@/api/mate'
import { useAuthStore } from '@/stores/auth'
import { CATEGORIES } from '@/utils/trip'

// 홈에서는 모집 중인 글과 지역별 모집 수를 각각 조회한다.
const auth = useAuthStore()
const router = useRouter()

const categories = [{ code: '', label: '전체' }, ...CATEGORIES]
const listTitle = ref(null)
function browse() {
  listTitle.value?.focus({ preventScroll: true })
  listTitle.value?.scrollIntoView({ block: 'start' })
}

const TABS = [
  { sort: 'NEW', label: '최신순' },
  { sort: 'START_DATE', label: '출발순' },
  { sort: 'DEADLINE', label: '마감순' },
]
const sort = ref('NEW')
const category = ref('')
const posts = ref([])
const loading = ref(true)
const error = ref('')
const regions = ref([])

// 지역 소개는 화면에 둔다 (C13). 없는 지역은 공통 문구를 쓴다
const REGION_NOTES = {
  서울: '궁궐 산책부터 한강 야경까지', 부산: '바다 보며 걷는 해안 길', 제주: '오름과 바다를 천천히', 강원: '산과 바다를 한 번에',
  경기: '가볍게 다녀오는 근교 여행', 경북: '천년 고도의 골목', 전남: '남도 맛 기행', 교토: '사찰과 골목 산책', 오사카: '먹고 걷는 도시 여행',
  도쿄: '동네마다 다른 도시', 후쿠오카: '가까운 맛집 여행', 타이베이: '야시장과 온천', 방콕: '사원과 야시장', 다낭: '바다와 리조트', 파리: '미술관과 카페', 로마: '걸어서 만나는 유적',
}
const regionNote = (name) => REGION_NOTES[name] || '지금 동행을 찾는 여행이 있어요'
const regionLink = (r) => ({
  name: 'mates',
  query: r.cityId ? { countryCode: r.countryCode, cityId: r.cityId, place: r.name } : { countryCode: 'KR', areaCode: r.areaCode },
})

async function loadRegions() {
  try {
    regions.value = (await mateApi.regionCounts(5)).items
  } catch {
    regions.value = [] // 카드만 숨긴다. 목록은 따로 불러온다
  }
}

let requestId = 0
async function load() {
  const id = ++requestId
  loading.value = true
  error.value = ''
  try {
    const res = await mateApi.search({ status: 'OPEN', sort: sort.value, size: 9, ...(category.value ? { category: category.value } : {}) })
    if (id === requestId) posts.value = res.items
  } catch (e) {
    if (id === requestId) error.value = e.message
  } finally {
    if (id === requestId) loading.value = false
  }
}
onMounted(() => {
  load()
  loadRegions()
})
watch([sort, category], load)

function write() {
  router.push(auth.isLogin ? { name: 'plans' } : { name: 'login', query: { next: '/plans' } })
}
</script>

<template>
  <div class="home">
    <section class="hero" aria-labelledby="hero-title">
      <HomeTour @browse="browse" />
      <h1 id="hero-title">혼자 떠나도,<br />한 끼는 <span>함께.<svg viewBox="0 0 200 18" preserveAspectRatio="none" aria-hidden="true">
        <path d="M5 14 Q84 -3 193 10" fill="none" stroke="#ff805b" stroke-width="7" stroke-linecap="round" />
      </svg></span></h1>
      <p>여행 중 원하는 시간만 골라 동행을 찾아보세요.</p>
      <div class="actions">
        <button data-tour="browse" class="btn btn-coral browse" type="button" @click="browse">
          동행 둘러보기 <i class="bi bi-arrow-right" aria-hidden="true"></i>
        </button>
        <RouterLink data-tour="match" to="/match">말로 찾기</RouterLink>
      </div>
      <span class="location"><i class="bi bi-geo-alt" aria-hidden="true"></i> 부산 광안리</span>
    </section>

    <div class="heading">
      <h2 ref="listTitle" tabindex="-1">지금 모집 중인 동행</h2>
      <button data-tour="write" type="button" class="write" @click="write">＋ 모집하기</button>
    </div>
    <div class="toolbar">
      <div class="filters" role="group" aria-label="여행 분류">
        <button v-for="c in categories" :key="c.code" type="button" :aria-pressed="category === c.code"
          @click="category = c.code">{{ c.label }}</button>
      </div>
      <select v-model="sort" aria-label="모집글 정렬">
        <option v-for="t in TABS" :key="t.sort" :value="t.sort">{{ t.label }}</option>
      </select>
    </div>

    <div v-if="loading" class="grid" aria-busy="true" aria-label="모집글을 불러오는 중">
      <div v-for="n in 3" :key="n"><div class="mm-skel skel-cover"></div><div class="mm-skel mm-skel-line w-75 mt-3"></div></div>
    </div>
    <div v-else-if="error" class="mm-empty" role="alert">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i><p>{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>
    <div v-else-if="!posts.length" class="mm-empty" role="status">
      <i class="bi bi-signpost-2" aria-hidden="true"></i>
      <p>{{ category ? '이 분류에는 아직 모집 중인 글이 없어요.' : '아직 모집 중인 글이 없어요. 첫 모집글을 올려 보세요.' }}</p>
      <button v-if="category" type="button" class="btn mm-btn-quiet" @click="category = ''">전체 분류 보기</button>
      <button v-else type="button" class="btn mm-btn-quiet" @click="write">모집글 쓰기</button>
    </div>
    <ul v-else class="grid list-unstyled" :class="{ single: posts.length === 1 }">
      <li v-for="p in posts" :key="p.postId"><MateCard :post="p" :featured="posts.length === 1" /></li>
    </ul>
    <RouterLink :to="{ name: 'mates', query: { sort, ...(category ? { category } : {}) } }" class="all">
      모집글 전체 보기 <i class="bi bi-arrow-right" aria-hidden="true"></i>
    </RouterLink>

    <aside class="regions" aria-labelledby="regions-title">
      <div class="heading">
        <h2 id="regions-title">어디로 떠나볼까요?</h2>
        <RouterLink data-tour="map" :to="{ name: 'mates-map' }">지도로 찾기 <i class="bi bi-chevron-right" aria-hidden="true"></i></RouterLink>
      </div>
      <ol v-if="regions.length" class="list-unstyled">
        <li v-for="r in regions" :key="`${r.cityId}-${r.areaCode}`">
          <RouterLink :to="regionLink(r)" class="region">
            <strong>{{ r.name }}</strong>
            <span class="note text-truncate">{{ regionNote(r.name) }}</span>
            <span class="count">{{ r.openCount }}개 모집 중</span>
          </RouterLink>
        </li>
      </ol>
    </aside>
  </div>
</template>

<style scoped>
.home { width: min(1200px, 92%); margin: 16px auto 80px; color: var(--mm-ink); letter-spacing: -.025em; }
.hero {
  position: relative;
  background: linear-gradient(90deg, #01152585, transparent 70%), #0b263f url('/gwangalli-dusk.webp') 50% 53% / cover;
  color: white;
  border-radius: 26px;
  padding: 46px 56px 44px;
}
.hero h1 { margin: 0; font: 800 clamp(44px, 4.65vw, 68px)/1.09 var(--bs-body-font-family); letter-spacing: -.04em; }
.hero h1 span { position: relative; white-space: nowrap; }
.hero svg { position: absolute; bottom: -7px; width: 107%; left: -4%; height: 15px; }
.hero p { font-size: 18px; margin: 20px 0 26px; word-break: keep-all; }
.actions, .heading, .toolbar, .filters, .region { display: flex; align-items: center; }
.actions { gap: 22px; }
.actions a, .heading a, .region, .all { color: inherit; text-decoration: none; font-weight: 650; }
.actions a:hover, .heading a:hover, .write:hover, .all:hover { text-decoration: underline; }
.browse { display: inline-flex; gap: 20px; padding: 14px 21px; border-radius: 13px; font-weight: 700; }
.location { position: absolute; bottom: 23px; right: 30px; font-size: 14px; text-shadow: 0 1px 5px #000; }
.heading, .toolbar { justify-content: space-between; gap: 12px; }
.heading { margin: 36px 0 15px; }
.heading h2 { font-size: clamp(21px, 2.5vw, 30px); font-weight: 750; letter-spacing: -.04em; margin: 0; scroll-margin-top: calc(var(--mm-nav-h) + 20px); }
.write { border: 0; background: none; padding: 8px 0; }
.heading a, .write { font-weight: 650; color: var(--mm-coral-dark); white-space: nowrap; }
.filters { gap: 8px; overflow-x: auto; scrollbar-width: thin; padding-block: 2px; }
.filters button { white-space: nowrap; font-size: 15px; font-weight: 600; background: var(--mm-surface); padding: 10px 18px; border: 0; color: inherit; border-radius: 24px; }
.filters button[aria-pressed=true] { background: var(--mm-ink); color: white; }
.filters button:hover:not([aria-pressed=true]) { background: var(--mm-route-tint); }
.filters button:focus-visible { outline: 2px solid var(--mm-route); outline-offset: -2px; }
select { color: var(--mm-muted); border: none; background: white; font-size: 15px; font-weight: 600; padding: 8px 0; }
.grid { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); gap: 35px 23px; margin: 21px 0 0; }
.grid.single { grid-template-columns: minmax(0,1fr); }
.skel-cover { aspect-ratio: 1.62; border-radius: 18px; }
.all { display: block; width: fit-content; margin: 26px auto; padding: 10px 20px; border: 1px solid var(--mm-line); border-radius: 24px; }
.regions { border-top: 1px solid var(--mm-line); }
.region { gap: 12px; padding: 14px 0; border-bottom: 1px solid var(--mm-line); }
.note { font-size: 14px; font-weight: 400; color: var(--mm-muted); }
.count { margin-left: auto; font-size: 14px; white-space: nowrap; }
.region:hover strong { color: var(--mm-coral-dark); }
@media (max-width: 990px) {
  .grid { grid-template-columns: repeat(2,minmax(0,1fr)); }
  .hero { padding: 40px; }
}
@media (max-width: 720px) {
  .home { margin-top: 6px; }
  .hero {
    min-height: 318px; padding: 27px 21px 22px; border-radius: 19px;
    display: flex; flex-direction: column; justify-content: flex-end;
    background: linear-gradient(0deg,#061627ed,transparent 58%), linear-gradient(90deg,#001326ab,transparent 83%), #0b263f url('/gwangalli-dusk.webp') 74% center / cover;
  }
  .hero h1 { font-size: clamp(31px,9.3vw,44px); margin-bottom: auto; }
  .hero p { font-size: 14px; margin: 24px 0 14px; }
  .actions { gap: 17px; font-size: 14px; }
  .browse { padding: 12px 15px; gap: 9px; font-size: 14px; }
  .location { display: none; }
  .heading { margin: 21px 0 8px; }
  .heading a, .write { font-size: 14px; }
  .filters { scrollbar-width: none; }
  .filters button { font-size: 14px; padding: 10px 14px; }
  select { font-size: 13px; }
  .grid { grid-template-columns: minmax(0,1fr); gap: 28px; margin-top: 15px; }
}
@media (prefers-reduced-motion: no-preference) {
  @keyframes draw { from { stroke-dashoffset: 230; } to { stroke-dashoffset: 0; } }
  .hero path { stroke-dasharray: 230; animation: draw .7s .2s cubic-bezier(.16,1,.3,1) both; }
  .browse i, .filters button { transition: transform .2s, background-color .2s, color .2s; }
  .browse:hover i { transform: translateX(4px); }
  @keyframes reveal { from { opacity: .55; transform: translateY(5px); } }
  ul.grid { animation: reveal .24s ease-out; }
}
</style>
