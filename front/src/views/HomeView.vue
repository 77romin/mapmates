<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import MateCard from '@/components/mate/MateCard.vue'
import { mateApi } from '@/api/mate'
import { useAuthStore } from '@/stores/auth'
import { CATEGORIES } from '@/utils/trip'

/**
 * 홈 (S00): 지금 모집 중인 글을 사진 카드로 둘러보고 상세(S04)나 동행 찾기로 이어진다 (C1).
 * 오른쪽 "어디로 떠나볼까요"는 모집 중 글이 많은 지역이다 (C13). 글이 없으면 그림을 보여 준다.
 */
const auth = useAuthStore()
const router = useRouter()

const TABS = [
  { sort: 'NEW', label: '새로 올라온' },
  { sort: 'START_DATE', label: '곧 출발' },
  { sort: 'DEADLINE', label: '마감 가까운' },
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

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await mateApi.search({ status: 'OPEN', sort: sort.value, size: 9, ...(category.value ? { category: category.value } : {}) })
    posts.value = res.items
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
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
  <div class="mm-page">
    <section class="hero">
      <div>
        <h1 class="mm-title mb-3">너랑 갈 다음 여행을 지도 위에</h1>
        <p class="lead-text">지금 모집 중인 여행을 둘러보고, 같은 일정을 함께 걸을 동행을 찾아요.</p>
        <div class="d-flex flex-wrap gap-2">
          <RouterLink v-if="auth.isLogin" to="/match" class="btn btn-coral">취향 맞는 동행 찾기</RouterLink>
          <RouterLink v-else to="/join" class="btn btn-coral">회원가입</RouterLink>
          <RouterLink to="/mates" class="btn mm-btn-quiet">모집글 둘러보기</RouterLink>
          <button type="button" class="btn mm-btn-quiet" @click="write">내 일정으로 모집하기</button>
        </div>
      </div>
      <aside v-if="regions.length" class="mm-card regions" aria-labelledby="regions-title">
        <h2 id="regions-title" class="h6 fw-bold mb-3">어디로 떠나볼까요</h2>
        <ol class="list-unstyled m-0">
          <li v-for="r in regions" :key="`${r.cityId}-${r.areaCode}`">
            <RouterLink :to="regionLink(r)" class="region">
              <span class="min-w-0">
                <span class="name">{{ r.name }}</span>
                <span class="note text-truncate">{{ regionNote(r.name) }}</span>
              </span>
              <span class="count">{{ r.openCount }}개 모집 중</span>
            </RouterLink>
          </li>
        </ol>
        <RouterLink :to="{ name: 'mates-map' }" class="small d-inline-block mt-2">지도로 찾기 <i class="bi bi-chevron-right" aria-hidden="true"></i></RouterLink>
      </aside>
      <img v-else src="/logo.webp" alt="" class="hero-img" />
    </section>

    <div class="d-flex flex-wrap gap-2 mb-3" role="group" aria-label="분류">
      <button type="button" class="btn btn-sm rounded-pill" :class="!category ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="!category" @click="category = ''">전체</button>
      <button v-for="c in CATEGORIES" :key="c.code" type="button" class="btn btn-sm rounded-pill"
        :class="category === c.code ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="category === c.code" @click="category = c.code">{{ c.label }}</button>
    </div>

    <div class="d-flex flex-wrap align-items-center justify-content-between gap-3 mb-3">
      <div class="mm-seg tabs" role="tablist" aria-label="모집글 순서">
        <button v-for="t in TABS" :key="t.sort" type="button" role="tab" :aria-selected="sort === t.sort" :class="{ on: sort === t.sort }" @click="sort = t.sort">{{ t.label }}</button>
      </div>
      <RouterLink :to="{ name: 'mates', query: { sort, ...(category ? { category } : {}) } }" class="small">전체 보기 <i class="bi bi-chevron-right" aria-hidden="true"></i></RouterLink>
    </div>

    <div v-if="loading" class="grid" aria-busy="true" aria-label="모집글을 불러오는 중">
      <div v-for="n in 3" :key="n" class="mm-card overflow-hidden"><div class="mm-skel skel-cover"></div><div class="p-3"><div class="mm-skel mm-skel-line w-75"></div></div></div>
    </div>
    <div v-else-if="error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i><p>{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>
    <div v-else-if="!posts.length" class="mm-empty">
      <i class="bi bi-signpost-2" aria-hidden="true"></i>
      <p>아직 모집 중인 글이 없어요. 첫 모집글을 올려 보세요.</p>
      <button type="button" class="btn mm-btn-quiet" @click="write">모집글 쓰기</button>
    </div>
    <ul v-else class="grid list-unstyled m-0">
      <li v-for="p in posts" :key="p.postId"><MateCard :post="p" /></li>
    </ul>
  </div>
</template>

<style scoped>
.hero { display: grid; gap: var(--mm-sp-5); align-items: center; padding-block: var(--mm-sp-4) var(--mm-sp-6); }
.hero-img { width: 100%; max-width: 320px; height: auto; border-radius: var(--mm-r-md); background: var(--mm-paper); justify-self: center; }
.regions { padding: var(--mm-sp-4); width: 100%; }
.region { display: flex; align-items: center; justify-content: space-between; gap: var(--mm-sp-3); padding: var(--mm-sp-2) 0;
  border-bottom: 1px solid var(--mm-line); color: inherit; text-decoration: none; }
li:last-child .region { border-bottom: 0; }
.region:hover .name { color: var(--mm-coral-dark); }
.region .name { display: block; font-weight: 700; color: var(--mm-ink); }
.region .note { display: block; font-size: var(--mm-fs-xs); color: var(--mm-muted); }
.region .count { font-size: var(--mm-fs-sm); color: var(--mm-coral-dark); font-weight: 600; flex-shrink: 0; }
.lead-text { font-size: var(--mm-fs-lg); color: var(--mm-muted); margin-bottom: var(--mm-sp-5); }
.tabs { min-width: 300px; }
.grid { display: grid; gap: var(--mm-sp-4); }
.skel-cover { aspect-ratio: 16 / 10; }
@media (min-width: 768px) {
  .hero { grid-template-columns: minmax(0, 3fr) minmax(0, 2fr); }
  .grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (min-width: 992px) { .grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
</style>
