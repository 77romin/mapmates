<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue'
import GeoMap from '@/components/map/GeoMap.vue'
import { mateApi } from '@/api/mate'
import { CATEGORIES, categoryLabel, formatDay } from '@/utils/trip'

/**
 * 지도로 모집글 찾기 (S19). 지도를 옮기면 보이는 범위 안의 모집 중 글을 다시 부른다 (C1 bounds).
 * 핀은 모집글의 첫 공개 일정 장소다. 핀을 누르면 목록에서 그 글을 보여 주고, 글을 누르면 상세(S04)로 간다.
 */
const SIZE = 50

const posts = ref([])
const total = ref(0)
const loading = ref(false)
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
  loading.value = true
  error.value = ''
  try {
    const res = await mateApi.search({ status: 'OPEN', sort: 'DEADLINE', size: SIZE, ...lastBounds, ...(category.value ? { category: category.value } : {}) })
    posts.value = res.items
    total.value = res.total
    if (!posts.value.some((p) => p.postId === activeId.value)) activeId.value = null
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

// 지도를 끌 때마다 부르지 않도록 잠깐 기다렸다 부른다
function onMoved(bounds) {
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
  document.getElementById(`map-post-${id}`)?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
}

function period(dates) {
  if (!dates?.length) return ''
  return dates.length === 1 ? formatDay(dates[0]) : `${formatDay(dates[0])} ~ ${formatDay(dates[dates.length - 1])}`
}
</script>

<template>
  <div class="mm-split">
    <section class="mm-panel" aria-labelledby="map-title">
      <div class="p-3 border-bottom">
        <div class="d-flex align-items-center justify-content-between gap-2 mb-2">
          <h1 id="map-title" class="h5 fw-bold mb-0">지도로 찾기</h1>
          <RouterLink :to="{ name: 'mates' }" class="btn btn-sm mm-btn-quiet"><i class="bi bi-list-ul me-1" aria-hidden="true"></i>목록으로</RouterLink>
        </div>
        <div class="d-flex flex-wrap gap-1" role="group" aria-label="분류">
          <button type="button" class="btn btn-sm rounded-pill" :class="!category ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="!category" @click="pickCategory('')">전체</button>
          <button v-for="c in CATEGORIES" :key="c.code" type="button" class="btn btn-sm rounded-pill"
            :class="category === c.code ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="category === c.code" @click="pickCategory(c.code)">{{ c.label }}</button>
        </div>
        <p class="small text-secondary mt-2 mb-0" aria-live="polite">
          <template v-if="loading">찾는 중…</template>
          <template v-else>지도 안에 모집 중인 글 {{ total }}개<template v-if="total > posts.length"> · 가까이 확대하면 더 보여요</template></template>
        </p>
      </div>

      <div class="mm-panel-body">
        <p v-if="error" class="text-danger small p-3" role="alert">{{ error }} <button type="button" class="btn btn-link btn-sm p-0" @click="load">다시 불러오기</button></p>
        <div v-else-if="!loading && !posts.length" class="mm-empty">
          <i class="bi bi-map" aria-hidden="true"></i>
          <p>이 지역에는 모집 중인 글이 없어요.<br />지도를 옮기거나 축소해 보세요.</p>
        </div>
        <ol v-else class="list-unstyled m-0">
          <li v-for="(p, i) in posts" :id="`map-post-${p.postId}`" :key="p.postId">
            <RouterLink :to="{ name: 'mate-detail', params: { postId: p.postId } }" class="row-link" :class="{ on: p.postId === activeId }"
              @mouseenter="activeId = p.postId" @focus="activeId = p.postId">
              <span class="num" aria-hidden="true">{{ i + 1 }}</span>
              <span class="min-w-0 flex-grow-1">
                <span class="title text-truncate">{{ p.title }}</span>
                <span class="meta">
                  <span v-if="p.cityName">{{ p.cityName }}</span>
                  <span v-if="p.dates?.length">{{ period(p.dates) }}</span>
                  <span v-if="p.category">{{ categoryLabel(p.category) }}</span>
                </span>
              </span>
              <span v-if="p.closingSoon" class="badge rounded-pill badge-soft flex-shrink-0">마감 임박</span>
            </RouterLink>
          </li>
        </ol>
      </div>
    </section>

    <div class="mm-map">
      <GeoMap ref="mapRef" :points="points" :active-id="activeId" :auto-fit="false" @moved="onMoved" @select="selectPin" />
    </div>
  </div>
</template>

<style scoped>
.row-link { display: flex; align-items: center; gap: var(--mm-sp-3); padding: var(--mm-sp-3); border-bottom: 1px solid var(--mm-line); color: inherit; text-decoration: none; }
.row-link:hover, .row-link.on { background: var(--mm-surface); }
.num { width: 26px; height: 26px; border-radius: 50%; border: 2px solid var(--mm-route); display: flex; align-items: center; justify-content: center;
  font-size: var(--mm-fs-xs); font-weight: 700; flex-shrink: 0; color: var(--mm-ink); }
.row-link.on .num { border-color: var(--mm-coral); background: var(--mm-coral-dark); color: #fff; }
.title { display: block; font-weight: 600; color: var(--mm-ink); }
.meta { display: flex; flex-wrap: wrap; gap: var(--mm-sp-2); font-size: var(--mm-fs-xs); color: var(--mm-muted); }
</style>
