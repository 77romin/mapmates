<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, shallowRef, watch } from 'vue'
import AtlasGlobe from './AtlasGlobe.vue'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'

/**
 * 여행 지도 (S11) 의 칠하는 지도. 배경 타일 없이 나라·시도 경계만 그린다.
 * url: public/geo 아래 GeoJSON (properties.code·name). visited: 다녀온 code 목록.
 * 지역을 누르면 select 로 code 를 알린다.
 */
const props = defineProps({
  url: { type: String, required: true },
  visited: { type: Array, default: () => [] },
  activeCode: { type: [String, Number], default: null },
  center: { type: Array, required: true },
  zoom: { type: Number, required: true },
  fit: { type: Boolean, default: false }, // 경계 전체가 보이게 맞춘다 (국내)
})
const emit = defineEmits(['select', 'loaded'])

const el = ref(null)
const failed = ref(false)
const globe = ref(!props.fit) // 세계 지도는 3D 지구본으로 시작한다
const features = shallowRef([])
const selected = computed(() => features.value.find(f => f.properties.code === props.activeCode))
let request
let map = null
let layer = null

const COLORS = { on: '#ff6b4a', onActive: '#c93d22', off: '#e4e4e4', line: '#ffffff' }

function style(feature) {
  const code = feature.properties.code
  const on = props.visited.includes(code)
  return {
    color: code === props.activeCode ? '#783021' : COLORS.line,
    weight: code === props.activeCode ? 3 : 1,
    fillOpacity: 1,
    fillColor: on ? (code === props.activeCode ? COLORS.onActive : COLORS.on) : COLORS.off,
  }
}

async function load() {
  request?.abort()
  const controller = request = new AbortController()
  features.value = []
  failed.value = false
  try {
    const res = await fetch(props.url, { signal: controller.signal })
    if (!res.ok) throw new Error(res.statusText)
    const data = await res.json()
    if (controller.signal.aborted) return
    // 축약된 경계에 한 점만 남은 섬은 구면 투영에서 유효한 다각형이 아니다.
    for (const { geometry } of data.features) {
      if (geometry.type === 'MultiPolygon') {
        geometry.coordinates = geometry.coordinates.filter(polygon => polygon[0]?.length >= 4)
      }
    }
    features.value = data.features
    layer?.remove()
    layer = L.geoJSON(data, {
      style,
      onEachFeature(feature, lyr) {
        const { code, name } = feature.properties
        lyr.bindTooltip(name, { sticky: true, direction: 'top' })
        lyr.on('click', () => {
          emit('select', code)
        })
      },
    }).addTo(map)
    if (props.fit) map.fitBounds(layer.getBounds(), { padding: [16, 16] })
    emit('loaded', data.features.map((f) => f.properties))
  } catch {
    if (!controller.signal.aborted) failed.value = true
  }
}

onMounted(() => {
  map = L.map(el.value, { zoomControl: false, attributionControl: false, zoomSnap: 0.25, worldCopyJump: false })
    .setView(props.center, props.zoom)
  L.control.zoom({ position: 'bottomright' }).addTo(map)
  load()
  setTimeout(() => map && map.invalidateSize(), 200)
})
onBeforeUnmount(() => {
  request?.abort()
  map?.remove()
  map = null
})
watch(() => props.url, async () => {
  globe.value = !props.fit
  await nextTick()
  map?.invalidateSize()
  map?.setView(props.center, props.zoom)
  load()
})
watch(() => [props.visited, props.activeCode, features.value, globe.value], async () => {
  if (globe.value) return
  await nextTick()
  map?.invalidateSize()
  layer?.setStyle(style)
  layer?.eachLayer(lyr => {
    if (lyr.feature === selected.value) {
      lyr.bringToFront()
      map.panInside(lyr.getBounds().getCenter(), { padding: [50, 50], animate: false })
    }
  })
})
</script>

<template>
  <div class="atlas-wrap">
    <div v-if="!fit" class="mode" role="group" aria-label="지도 보기 방식">
      <button :aria-pressed="!globe" @click="globe = false"><i aria-hidden="true" class="bi bi-map"></i> 평면</button>
      <button :aria-pressed="globe" @click="globe = true"><i aria-hidden="true" class="bi bi-globe2"></i> 3D</button>
    </div>
    <AtlasGlobe v-if="globe" class="atlas-map" :features="features" :selected="selected" :visited="visited" @select="emit('select', $event)" />
    <div v-show="!globe" ref="el" class="atlas-map" role="img" aria-label="다녀온 곳을 칠한 지도"></div>
    <span v-if="selected" class="place" role="status">{{ selected.properties.name }}</span>
    <p v-if="failed" class="atlas-fail small" role="alert">지도 경계를 불러오지 못했어요.</p>
  </div>
</template>

<style scoped>
.atlas-wrap { position: relative; isolation: isolate; }
.mode, .place { position: absolute; z-index: 2; left: 14px; background: white; border-radius: 24px; padding: 4px; box-shadow: 0 3px 16px #17365520; }
.mode { top: 14px; display: flex; }
.mode button { border: 0; background: transparent; border-radius: 20px; padding: 6px 12px; font-size: 14px; font-weight: 600; }
.mode button[aria-pressed=true] { background: #203048; color: white; }
.place { bottom: 14px; padding: 6px 14px; font-weight: 700; font-size: 14px; pointer-events: none; }
.atlas-map { width: 100%; height: 420px; background: var(--mm-route-tint); border-radius: var(--mm-r-md); isolation: isolate; }
.atlas-map :deep(.leaflet-interactive) { cursor: pointer; outline: none !important; }
.atlas-map:focus:not(:focus-visible) { outline: none; }
.atlas-fail { position: absolute; inset: auto 0 var(--mm-sp-3); text-align: center; color: var(--mm-danger); margin: 0; }
@media (max-width: 576px) { .atlas-map { height: 320px; } }
</style>
