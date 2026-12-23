<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { memberApi } from '@/api'
import TripsModal from '@/components/passport/TripsModal.vue'
import AtlasMap from '@/components/map/AtlasMap.vue'
import { COUNTRIES } from '@/utils/codes'
import { sidoLabel } from '@/utils/trip'

/** 여행 지도 (S11, F4): 동행을 완료한 나라와 국내 시도를 지도에 칠한다. 탐험률 숫자는 여권(S10)과 같다. */
const atlas = ref(null)
const loading = ref(true)
const error = ref('')
const tab = ref('world') // world | kr
const active = ref(null)
const worldNames = ref({})

// 지역을 누르면 그곳에서 완료한 동행을 팝업으로 보여 준다
const popup = ref(null) // { name, ids }

const VIEWS = {
  world: { url: '/geo/world.json', center: [25, 15], zoom: 1.25, fit: false },
  kr: { url: '/geo/kr-sido.json', center: [35.9, 127.8], zoom: 6.5, fit: true },
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    atlas.value = await memberApi.atlas()
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
onMounted(load)

const percent = (rate) => `${(rate * 100).toFixed(1)}%`
const countFor = (key) => atlas.value?.regions.find((r) => r.code === key)?.applicationIds.length || 0

/** 우리 나라 목록 → 지도 경계 파일 이름 → 브라우저의 한국어 나라 이름 → 코드 순으로 찾는다 */
const regionNames = typeof Intl.DisplayNames === 'function' ? new Intl.DisplayNames(['ko'], { type: 'region' }) : null
const countryName = (code) =>
  COUNTRIES.find((c) => c.code === code)?.label || worldNames.value[code] || regionNames?.of(code) || code
function onLoaded(props) {
  if (tab.value !== 'world') return
  worldNames.value = Object.fromEntries(props.map((p) => [p.code, p.name]))
}

const visited = computed(() => {
  if (!atlas.value) return []
  return tab.value === 'world' ? atlas.value.countries : atlas.value.krSidos.map(Number)
})
/** 지도 아래 목록: 다녀온 곳과 완료한 동행 수, 많은 순 */
const places = computed(() => {
  if (!atlas.value) return []
  const rows = tab.value === 'world'
    ? atlas.value.countries.map((code) => ({ code, name: countryName(code), count: countFor(code) }))
    : atlas.value.krSidos.map((c) => ({ code: Number(c), name: sidoLabel(Number(c)) || c, count: countFor(`KR-${c}`) }))
  return rows.sort((a, b) => b.count - a.count || a.name.localeCompare(b.name, 'ko'))
})
const summary = computed(() => {
  if (!atlas.value) return ''
  return tab.value === 'world'
    ? `${atlas.value.countries.length} / 195개국 · ${percent(atlas.value.worldRate)}`
    : `${atlas.value.krSidos.length} / 17개 시도 · ${percent(atlas.value.krRate)}`
})

function switchTab(next) {
  tab.value = next
  active.value = null
}
function select(code) {
  // 지도는 코드를 글자로, 국내 시도는 숫자로 쓴다
  const key = tab.value === 'kr' ? Number(code) : code
  active.value = key
  const place = places.value.find((p) => p.code === key)
  if (!place) return
  popup.value = { name: place.name, ids: atlas.value.regions.find((r) => r.code === (tab.value === 'kr' ? `KR-${key}` : key))?.applicationIds || [] }
}
</script>

<template>
  <div class="mm-page narrow">
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
      <h1 class="mm-title m-0">여행 지도</h1>
      <RouterLink to="/passport" class="small text-secondary">여행 여권으로</RouterLink>
    </div>

    <div v-if="loading && !atlas" class="mm-card p-4" aria-busy="true" aria-label="여행 지도를 불러오는 중">
      <div class="mm-skel mm-skel-line w-50"></div><div class="mm-skel mm-skel-line"></div>
    </div>

    <div v-else-if="error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <section v-else-if="atlas" class="mm-card p-4">
      <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
        <div class="seg" role="tablist" aria-label="지도 범위">
          <button type="button" role="tab" :aria-selected="tab === 'world'" :class="{ on: tab === 'world' }" @click="switchTab('world')">세계</button>
          <button type="button" role="tab" :aria-selected="tab === 'kr'" :class="{ on: tab === 'kr' }" @click="switchTab('kr')">국내</button>
        </div>
        <div class="rate-text">{{ tab === 'world' ? '세계 탐험률' : '국내 탐험률' }} <strong>{{ summary }}</strong></div>
      </div>

      <AtlasMap
        :url="VIEWS[tab].url"
        :center="VIEWS[tab].center"
        :zoom="VIEWS[tab].zoom"
        :fit="VIEWS[tab].fit"
        :visited="visited"
        :active-code="active"
        @select="select"
        @loaded="onLoaded"
      />
      <p class="legend small"><span class="dot on" aria-hidden="true"></span>동행을 완료한 곳 <span class="dot off ms-3" aria-hidden="true"></span>아직 안 간 곳</p>

      <h2 class="mm-title fs-6 mt-4 mb-2">{{ tab === 'world' ? '다녀온 나라' : '다녀온 시도' }}</h2>
      <p v-if="!places.length" class="small text-secondary mb-0">
        아직 칠해진 곳이 없어요. 동행을 완료하면 그 여행지가 지도에 칠해져요.
        <RouterLink to="/mates" class="ms-1">동행 찾으러 가기</RouterLink>
      </p>
      <ul v-else class="places">
        <li v-for="p in places" :key="p.code">
          <button type="button" :class="{ on: active === p.code }" :aria-pressed="active === p.code" @click="select(p.code)">
            <span class="name">{{ p.name }}</span>
            <span class="count">동행 {{ p.count }}번</span>
          </button>
        </li>
      </ul>
    </section>

    <TripsModal v-if="popup" :title="`${popup.name} 동행 ${popup.ids.length}번`" :ids="popup.ids" @close="popup = null" />
  </div>
</template>

<style scoped>
.narrow { max-width: 880px; }
.seg { display: inline-flex; background: var(--mm-surface); border-radius: var(--mm-r-pill); padding: 3px; }
.seg button { border: 0; background: transparent; padding: 6px 16px; border-radius: var(--mm-r-pill); font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.seg button.on { background: var(--mm-bg); color: var(--mm-ink); font-weight: 700; box-shadow: 0 1px 2px rgba(0, 0, 0, 0.08); }
.rate-text { font-size: var(--mm-fs-sm); color: var(--mm-muted); font-variant-numeric: tabular-nums; }
.rate-text strong { color: var(--mm-ink); }
.legend { color: var(--mm-muted); margin: var(--mm-sp-2) 0 0; }
.dot { display: inline-block; width: 10px; height: 10px; border-radius: 2px; margin-right: 4px; vertical-align: -1px; }
.dot.on { background: var(--mm-coral); }
.dot.off { background: #e4e4e4; }
.places { list-style: none; padding: 0; margin: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: var(--mm-sp-2); }
.places button { width: 100%; display: flex; justify-content: space-between; align-items: baseline; gap: var(--mm-sp-2); border: 1px solid var(--mm-line); background: var(--mm-bg); border-radius: var(--mm-r-md); padding: var(--mm-sp-2) var(--mm-sp-3); text-align: left; }
.places button.on { border-color: var(--mm-coral); background: var(--mm-coral-tint); }
.name { font-weight: 600; color: var(--mm-ink); }
.count { font-size: var(--mm-fs-xs); color: var(--mm-muted); white-space: nowrap; }
</style>
