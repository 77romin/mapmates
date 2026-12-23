<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue'
import PostCover from '@/components/mate/PostCover.vue'
import GeoMap from '@/components/map/GeoMap.vue'
import { mateApi } from '@/api/mate'
import { CATEGORIES, categoryLabel, formatDay } from '@/utils/trip'

/**
 * 지도로 모집글 찾기 (S19). 지도를 옮기면 보이는 범위 안의 모집 중 글을 다시 부른다 (C1 bounds).
 * 핀은 모집글의 첫 공개 일정 장소다. 핀을 누르면 목록에서 그 글을 보여 주고, 글을 누르면 상세(S04)로 간다.
 */
const SIZE = 50
const categories = [{ code: '', label: '전체' }, ...CATEGORIES]
const initialZoom = window.matchMedia('(max-width: 767px), (max-height: 760px)').matches ? 6 : 7
let requestId = 0

const posts = ref([])
const total = ref(0)
const loading = ref(true)
const error = ref('')
const category = ref('')
const activeId = ref(null)
const mapRef = ref(null)
let lastBounds = null
let timer = null

const points = computed(() =>
  posts.value.map((p, i) => ({ id: p.postId, lat: p.lat, lng: p.lng, label: i + 1, title: p.title, tone: p.postId === activeId.value ? 'pick' : 'main' })),
)

async function load() {
  if (!lastBounds) return
  clearTimeout(timer)
  const id = ++requestId
  loading.value = true
  error.value = ''
  try {
    const res = await mateApi.search({ status: 'OPEN', sort: 'DEADLINE', size: SIZE, ...lastBounds, ...(category.value ? { category: category.value } : {}) })
    if (id !== requestId) return
    posts.value = res.items
    total.value = res.total
    if (!posts.value.some((p) => p.postId === activeId.value)) activeId.value = null
  } catch (e) {
    if (id === requestId) error.value = e.message
  } finally {
    if (id === requestId) loading.value = false
  }
}

// 지도를 끌 때마다 부르지 않도록 잠깐 기다렸다 부른다
function onMoved(bounds) {
  requestId++
  loading.value = true
  lastBounds = bounds
  clearTimeout(timer)
  timer = setTimeout(load, 400)
}
onBeforeUnmount(() => clearTimeout(timer))

function pickCategory(code) {
  category.value = category.value === code ? '' : code
  lastBounds = mapRef.value?.bounds() || lastBounds
  load()
}

async function selectPin(id) {
  activeId.value = id
  await nextTick()
  document.getElementById(`map-post-${id}`)?.scrollIntoView({ block: 'nearest', behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth' })
}

function period(dates) {
  if (!dates?.length) return ''
  return dates.length === 1 ? formatDay(dates[0]) : `${formatDay(dates[0])} ~ ${formatDay(dates[dates.length - 1])}`
}
</script>

<template>
  <div class="explore">
    <header>
      <h1>지도로 찾기</h1>
      <div class="filters" role="group" aria-label="여행 분류">
        <button v-for="c in categories" :key="c.code" type="button"
          :aria-pressed="category === c.code" @click="pickCategory(c.code)">{{ c.label }}</button>
      </div>
      <RouterLink class="list-link" :to="{ name: 'mates', query: category ? { category } : {} }">
        <i class="bi bi-list-ul" aria-hidden="true"></i> 목록으로
      </RouterLink>
    </header>

    <div class="workspace">
      <div class="canvas">
        <GeoMap ref="mapRef" :points="points" :active-id="activeId" :auto-fit="false"
          :center="[35.85, 127.8]" :zoom="initialZoom" @moved="onMoved" @select="selectPin" />
        <button type="button" class="restore" @click="mapRef.resetView()">
          <i class="bi bi-crosshair" aria-hidden="true"></i> 처음 위치
        </button>
      </div>

      <section class="results" aria-labelledby="results-title">
        <div class="summary">
          <h2 id="results-title" aria-live="polite">이 지역 동행 <span v-if="!error">{{ loading ? '찾는 중…' : total + '개' }}</span></h2>
          <span v-if="posts.length && !error">마감순</span>
        </div>
        <p v-if="total > posts.length && !error" class="hint">마감이 가까운 {{ posts.length }}개를 표시했어요. 지도를 확대해 보세요.</p>
        <div v-if="error" class="mm-empty" role="alert">
          <p>{{ error }}</p><button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
        </div>
        <div v-else-if="!posts.length && loading" class="mm-skel skeleton"></div>
        <div v-else-if="!posts.length" class="mm-empty">
          <i class="bi bi-map" aria-hidden="true"></i>
          <p>이 지역에는 모집 중인 글이 없어요.<br />지도를 옮기거나 축소해 보세요.</p>
          <button v-if="category" type="button" class="btn mm-btn-quiet" @click="pickCategory('')">전체 분류 보기</button>
        </div>
        <ol v-else class="list-unstyled" :class="{ single: posts.length === 1 }">
          <li v-for="(p, i) in posts" :id="`map-post-${p.postId}`" :key="p.postId">
            <RouterLink :to="{ name: 'mate-detail', params: { postId: p.postId } }" class="post"
              :class="{ selected: p.postId === activeId }" @mouseenter="activeId = p.postId" @focus="activeId = p.postId">
              <div class="photo">
                <PostCover :url="p.coverImageUrl" :category="p.category" />
                <span class="num">{{ i + 1 }}</span>
              </div>
              <div class="info">
                <div class="place">
                  <span>{{ [p.cityName, categoryLabel(p.category)].filter(Boolean).join(' · ') }}</span>
                  <strong v-if="p.closingSoon">마감 임박</strong>
                </div>
                <h3>{{ p.title }}</h3>
                <div v-if="p.dates?.length" class="dates"><i class="bi bi-calendar4" aria-hidden="true"></i> {{ period(p.dates) }}</div>
                <div v-if="posts.length === 1" class="details">함께할 수 있는 일정 {{ p.openItemCount }}개 <i class="bi bi-arrow-right" aria-hidden="true"></i></div>
              </div>
            </RouterLink>
          </li>
        </ol>
      </section>
    </div>
  </div>
</template>

<style scoped>
.explore {
  width: min(1200px, 92%); margin: auto; height: calc(100dvh - var(--mm-nav-h)); min-height: 480px;
  display: flex; flex-direction: column; color: var(--mm-ink); letter-spacing: -.025em; padding-bottom: 24px;
}
header, .filters, .summary, .place, .details, .list-link { display: flex; align-items: center; }
header { gap: clamp(18px, 3vw, 48px); padding: 26px 0; white-space: nowrap; }
h1, h2, h3 { margin: 0; letter-spacing: -.04em; font-weight: 750; }
h1 { font-size: clamp(26px, 2.6vw, 36px); font-weight: 800; }
.filters { gap: 6px; overflow-x: auto; scrollbar-width: thin; }
.filters button, .list-link, .restore { font-size: 15px; font-weight: 650; padding: 10px 17px; border-radius: var(--mm-r-pill); color: inherit; background: var(--mm-surface); border: 0; }
.filters button:hover { background: var(--mm-route-tint); }
.filters button[aria-pressed=true] { color: white; background: var(--mm-ink); }
.filters button:focus-visible { outline-offset: -3px; }
.list-link { gap: 7px; margin-left: auto; text-decoration: none; background: white; border: 1px solid var(--mm-line-strong); }
.list-link:hover, .restore:hover { color: var(--mm-coral-dark); }
.workspace { display: grid; grid-template-columns: 34% minmax(0,1fr); gap: 26px; flex: 1; min-height: 0; grid-template-rows: minmax(0,1fr); }
.canvas { grid-column: 2; grid-row: 1; position: relative; border-radius: var(--mm-r-lg); overflow: hidden; }
.restore { position: absolute; top: 16px; right: 16px; font-size: 14px; background: white; box-shadow: var(--mm-shadow-2); }
.restore i { margin-right: 4px; }
.results { grid-area: 1 / 1; min-width: 0; display: flex; flex-direction: column; }
.summary, .place, .details { justify-content: space-between; gap: 6px; }
.summary { padding: 5px 0 15px; }
h2 { font-size: 21px; }
h2 span, .place strong, .details { color: var(--mm-coral-dark); }
.summary > span, .dates, .hint { color: var(--mm-muted); font-size: 14px; }
ol { overflow-y: auto; scrollbar-width: thin; margin: 0; }
.post { display: flex; gap: 15px; align-items: center; color: inherit; text-decoration: none; border-radius: 16px; padding: 12px; }
.post:focus-visible { outline-offset: -3px; }
li + li { margin-top: 6px; }
.photo { width: 32%; aspect-ratio: 1.08; position: relative; overflow: hidden; border-radius: 13px; flex: none; }
.photo .post-cover { position: absolute; inset: 0; }
.num, .canvas :deep(.mm-pin) {
  display: grid; place-items: center; border-radius: 50%; width: 30px; height: 30px; font-size: 14px;
  background: var(--mm-ink); color: white; border: 2px solid white; box-shadow: var(--mm-shadow-2); font-weight: 750;
}
.num { position: absolute; top: 7px; left: 7px; }
.selected { background: var(--mm-coral-tint); }
.selected .num, .canvas :deep(.mm-pin.on) { background: var(--mm-coral-dark); }
.canvas :deep(.leaflet-control-zoom) { border: none; border-radius: 12px; overflow: hidden; box-shadow: var(--mm-shadow-2); margin: 16px; }
.canvas :deep(.leaflet-control-zoom a) { width: 40px; height: 40px; line-height: 40px; color: var(--mm-ink); }
.info { flex: 1; min-width: 0; }
.place { font-size: 14px; font-weight: 650; color: #096f72; flex-wrap: wrap; }
h3 { font-size: 18px; line-height: 1.35; margin: 5px 0 8px; word-break: keep-all; overflow-wrap: anywhere; }
.dates i { margin-right: 4px; }
.details { font-weight: 650; margin-top: 16px; }
.skeleton { height: 180px; border-radius: var(--mm-r-md); }
@media (min-width: 768px) {
  .single .post { display: block; padding: 0 0 16px; }
  .single .photo { width: 100%; aspect-ratio: 1.62; border-radius: 16px; }
  .single .num { top: 14px; left: 14px; }
  .single .info { padding: 18px 14px 0; }
  .single h3 { font-size: 24px; }
}
@media (max-width: 1050px) {
  .workspace { grid-template-columns: 39% minmax(0,1fr); gap: 14px; }
  .filters button { padding: 9px 12px; }
  .post { padding: 8px; gap: 10px; }
  .dates { font-size: 13px; }
}
@media (max-width: 767px) {
  .explore { padding-bottom: 0; min-height: 520px; }
  header { flex-wrap: wrap; gap: 10px; padding: 12px 0; }
  .filters { order: 1; width: 100%; gap: 4px; }
  .filters button { flex: 1 0 40px; font-size: 14px; padding: 10px 2px; }
  .list-link { font-size: 14px; padding: 8px 14px; }
  .workspace { display: flex; flex-direction: column; gap: 12px; }
  .canvas { height: clamp(220px, 38dvh, 420px); flex: none; border-radius: 16px; }
  .canvas .geo-map { min-height: 0; }
  .restore { top: 10px; right: 10px; padding: 8px 12px; font-size: 13px; }
  .results { min-height: 0; flex: 1; }
  .summary { padding: 0 0 8px; }
  h2 { font-size: 19px; }
  .photo { max-width: 126px; }
  .details { margin-top: 6px; font-size: 14px; }
  .mm-empty { padding: 10px; overflow-y: auto; }
}
@media (prefers-reduced-motion: no-preference) {
  .post, .filters button, .num { transition: background-color .18s, color .18s; }
}
</style>
