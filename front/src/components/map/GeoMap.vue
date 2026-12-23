<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { imageUrl } from '@/api/http'

/**
 * 국내·해외 공통 지도 (Leaflet + OpenStreetMap). 키 없이 어느 나라든 쓸 수 있다.
 * points: [{ id, lat, lng, label, title, tone }] tone 은 main(경로), pick(함께하는 일정), muted(비공개·혼자) 중 하나.
 * image 를 주면(빈 글자 포함) 번호 대신 둥근 사진 핀이 된다. 사진이 없거나 못 불러오면 label 글자를 보여 준다.
 * line 이 true 면 points 순서대로 점선을 그린다. 서버 경로(B6)가 직선이라 점선으로 실제 길과 구분한다.
 * autoFit 이 false 면 점이 바뀌어도 화면을 옮기지 않는다 (지도 탐색 S19). 지도를 옮기면 moved 로 보이는 범위를 알린다.
 */
const props = defineProps({
  points: { type: Array, default: () => [] },
  line: { type: Boolean, default: false },
  activeId: { type: [Number, String], default: null },
  center: { type: Array, default: () => [36.5, 127.8] }, // 점이 없을 때 (한국 가운데)
  zoom: { type: Number, default: 7 },
  autoFit: { type: Boolean, default: true },
  picking: Boolean,
  draftPin: { type: Object, default: null },
})
const emit = defineEmits(['select', 'moved', 'pick'])

const el = ref(null)
let map = null
let layer = null
let draftMarker = null

watch(() => props.draftPin, (point) => {
  draftMarker?.remove()
  draftMarker = null
  if (map && point) {
    draftMarker = L.circleMarker([point.lat, point.lng], {
      radius: 10, fillOpacity: 1, color: 'white', fillColor: '#c93d22', interactive: false,
    }).addTo(map)
  }
})

function icon(p) {
  const cls = ['mm-pin', `mm-pin--${p.tone || 'main'}`, p.id === props.activeId ? 'on' : ''].join(' ')
  // 닉네임이 들어올 수 있어 HTML 문자열 대신 요소로 만든다
  const pin = document.createElement('span')
  pin.className = cls
  pin.textContent = p.label ?? ''
  const photo = p.image !== undefined
  if (photo) pin.classList.add('mm-pin--photo')
  if (p.image && !p.image.endsWith('/default.png')) {
    const img = document.createElement('img')
    img.src = imageUrl(p.image)
    img.alt = ''
    img.onerror = () => img.remove()
    pin.append(img)
  }
  const size = photo ? 44 : 28
  return L.divIcon({ className: '', html: pin, iconSize: [size, size], iconAnchor: [size / 2, size / 2] })
}

function draw() {
  if (!map) return
  layer.clearLayers()
  const pts = props.points.filter((p) => p.lat != null && p.lng != null)
  const latlngs = pts.map((p) => [Number(p.lat), Number(p.lng)])
  if (props.line && latlngs.length > 1) {
    L.polyline(latlngs, { className: 'mm-route-line', weight: 3, dashArray: '6 8', opacity: 0.9 }).addTo(layer)
  }
  pts.forEach((p, i) => {
    const m = L.marker(latlngs[i], { icon: icon(p), title: p.title || '', keyboard: true, riseOnHover: true, zIndexOffset: p.id === props.activeId ? 1000 : 0 }).addTo(layer)
    m.on('click', () => emit('select', p.id))
  })
  if (!props.autoFit) return
  if (latlngs.length === 1) map.setView(latlngs[0], 14)
  else if (latlngs.length > 1) map.fitBounds(L.latLngBounds(latlngs), { padding: [40, 40], maxZoom: 15 })
}

onMounted(() => {
  // 확대 버튼은 오른쪽 아래에 둔다. 왼쪽 위는 떠 있는 패널이 가린다
  map = L.map(el.value, { zoomControl: false, attributionControl: true }).setView(props.center, props.zoom)
  L.control.zoom({ position: 'bottomright' }).addTo(map)
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
  }).addTo(map)
  layer = L.layerGroup().addTo(map)
  map.on('moveend', () => emit('moved', bounds()))
  map.on('click', ({ latlng }) => {
    if (props.picking) emit('pick', { lat: latlng.lat, lng: latlng.wrap().lng })
  })
  draw()
  emit('moved', bounds())
  // 부모 크기가 늦게 정해지는 경우(탭, 모달) 다시 맞춘다
  setTimeout(() => map && map.invalidateSize(), 200)
})
/** 보이는 범위. 서버 조건(C1 swLat·swLng·neLat·neLng) 이름을 그대로 쓴다. */
function bounds() {
  const b = map.getBounds()
  const r = (v) => Math.round(v * 1e6) / 1e6
  return { swLat: r(b.getSouth()), swLng: r(b.getWest()), neLat: r(b.getNorth()), neLng: r(b.getEast()) }
}
defineExpose({
  moveTo: (lat, lng, zoom) => map?.setView([lat, lng], zoom, { animate: false }),
  bounds: () => (map ? bounds() : null),
  resetView: () => map?.setView(props.center, props.zoom, { animate: false }),
})

onBeforeUnmount(() => {
  map?.remove()
  map = null
})
watch(() => [props.points, props.line, props.activeId], draw, { deep: true })
</script>

<template>
  <div ref="el" class="geo-map" :class="{ picking }" role="region" aria-label="지도"></div>
</template>

<style scoped>
/* isolation: Leaflet 의 pane(z-index 200~700)이 지도 밖으로 나와 위에 뜬 패널을 덮지 않게 지도 안에 가둔다 */
.geo-map { width: 100%; height: 100%; min-height: 240px; background: var(--mm-surface); isolation: isolate; }
.geo-map :deep(.leaflet-tile-pane) { filter: saturate(0.55); }
.geo-map.picking { cursor: crosshair; }
.geo-map :deep(.mm-route-line) { stroke: var(--mm-route); }
.geo-map :deep(.mm-pin) { width: 28px; height: 28px; border-radius: 50%; display: flex; align-items: center; justify-content: center;
  font-size: var(--mm-fs-xs); font-weight: 700; background: #fff; border: 3px solid var(--mm-route); color: var(--mm-ink);
  box-shadow: var(--mm-shadow-1); transition: transform 0.15s; }
.geo-map :deep(.mm-pin--pick) { border-color: var(--mm-coral); background: var(--mm-coral-dark); color: #fff; }
.geo-map :deep(.mm-pin--muted) { border-color: var(--mm-placeholder); color: var(--mm-muted); }
.geo-map :deep(.mm-pin--photo) { position: relative; overflow: hidden; width: 44px; height: 44px; border-color: #800020; }
.geo-map :deep(.mm-pin--photo.mm-pin--pick) { border-color: var(--mm-coral); }
.geo-map :deep(.mm-pin--photo img) { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; border-radius: 50%; }
.geo-map :deep(.mm-pin.on) { transform: scale(1.25); }
@media (prefers-reduced-motion: reduce) { .geo-map :deep(.mm-pin) { transition: none; } }
</style>
