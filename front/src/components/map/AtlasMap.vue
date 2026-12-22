<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'

/**
 * 여행 지도 (S11) 의 칠하는 지도. 배경 타일 없이 나라·시도 경계만 그린다.
 * url: public/geo 아래 GeoJSON (properties.code·name). visited: 다녀온 code 목록.
 * 다녀온 곳을 누르면 select 로 code 를 알린다.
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
let map = null
let layer = null

const COLORS = { on: '#ff6b4a', onActive: '#c93d22', off: '#e4e4e4', line: '#ffffff' }

function style(feature) {
  const code = feature.properties.code
  const on = props.visited.includes(code)
  return {
    color: COLORS.line,
    weight: 1,
    fillOpacity: 1,
    fillColor: on ? (code === props.activeCode ? COLORS.onActive : COLORS.on) : COLORS.off,
  }
}

async function load() {
  failed.value = false
  try {
    const res = await fetch(props.url)
    if (!res.ok) throw new Error(res.statusText)
    const data = await res.json()
    layer?.remove()
    layer = L.geoJSON(data, {
      style,
      onEachFeature(feature, lyr) {
        const { code, name } = feature.properties
        lyr.bindTooltip(name, { sticky: true, direction: 'top' })
        lyr.on('click', () => {
          if (props.visited.includes(code)) emit('select', code)
        })
      },
    }).addTo(map)
    if (props.fit) map.fitBounds(layer.getBounds(), { padding: [16, 16] })
    emit('loaded', data.features.map((f) => f.properties))
  } catch {
    failed.value = true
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
  map?.remove()
  map = null
})
watch(() => props.url, () => {
  map?.setView(props.center, props.zoom)
  load()
})
watch(() => [props.visited, props.activeCode], () => layer?.setStyle(style), { deep: true })
</script>

<template>
  <div class="atlas-wrap">
    <div ref="el" class="atlas-map" role="img" aria-label="다녀온 곳을 칠한 지도"></div>
    <p v-if="failed" class="atlas-fail small" role="alert">지도 경계를 불러오지 못했어요.</p>
  </div>
</template>

<style scoped>
.atlas-wrap { position: relative; }
.atlas-map { width: 100%; height: 420px; background: var(--mm-route-tint); border-radius: var(--mm-r-md); isolation: isolate; }
.atlas-map :deep(.leaflet-interactive) { cursor: default; }
.atlas-fail { position: absolute; inset: auto 0 var(--mm-sp-3); text-align: center; color: var(--mm-danger); margin: 0; }
@media (max-width: 576px) { .atlas-map { height: 320px; } }
</style>
