<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'

/**
 * 해외용 지도 (Leaflet + OpenStreetMap 타일).
 * 배경 타일은 기본으로 키가 필요 없는 OSM 표준 타일을 쓰고, VITE_MAP_TILE_URL(+ VITE_MAP_TILE_ATTRIBUTION)로 바꿀 수 있다.
 * 카카오 지도는 국외 지역을 거의 그리지 않아서, 해외 장소를 보여 줄 때만 이 지도를 쓴다.
 * props·이벤트는 KakaoMap 과 같다. 핀 모양(.mm-pin)도 KakaoMap 의 스타일을 그대로 쓴다.
 */
const props = defineProps({
  markers: { type: Array, default: () => [] },
  path: { type: Boolean, default: false },
  routePath: { type: Array, default: null },
  dashed: { type: Boolean, default: false },
  fitKey: { type: Number, default: undefined },
  selectedId: { type: [Number, String], default: null },
  clickable: { type: Boolean, default: false },
  picked: { type: Object, default: null },
  padLeft: { type: Number, default: 0 },
  padRight: { type: Number, default: 0 },
  hoverId: { type: [Number, String], default: null },
  cluster: { type: Boolean, default: false },
})
const emit = defineEmits(['marker-click', 'map-click', 'view-change'])

const el = ref(null)
let map = null
let layer = null // 핀과 경로선을 담는 묶음
let pickedLayer = null
let pinsById = new Map() // 장소 id -> { el, marker, baseZ }
let resizeObserver = null
let lastFitKey
let programmatic = false

const OSM_ATTRIBUTION = '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
const TILE = import.meta.env.VITE_MAP_TILE_URL || 'https://tile.openstreetmap.org/{z}/{x}/{y}.png'
const ATTRIBUTION = import.meta.env.VITE_MAP_TILE_ATTRIBUTION || OSM_ATTRIBUTION
const valid = (m) => Number.isFinite(m.latitude) && Number.isFinite(m.longitude) && Math.abs(m.latitude) <= 90 && Math.abs(m.longitude) <= 180

function pinEl(m, count = 1) {
  const b = document.createElement('button')
  b.type = 'button'
  b.className = 'mm-pin' + (m.kind ? ' ' + m.kind : '') + (m.id === props.selectedId ? ' selected' : '') + (count > 1 ? ' stack' : '')
  b.title = count > 1 ? `${m.title} 외 ${count - 1}곳` : m.title || ''
  b.setAttribute('aria-label', count > 1 ? `${m.title} 외 ${count - 1}곳, 확대하기` : m.title || '장소')
  const iconEl = () => {
    const i = document.createElement('i')
    i.className = 'bi ' + (m.icon || 'bi-geo-alt-fill')
    return i
  }
  if (m.label != null) {
    b.textContent = m.label
  } else if (m.image) {
    b.classList.add('photo')
    const img = document.createElement('img')
    img.src = m.image
    img.alt = ''
    img.loading = 'lazy'
    img.referrerPolicy = 'no-referrer'
    img.addEventListener('error', () => {
      b.classList.remove('photo')
      b.replaceChildren(iconEl())
    })
    b.appendChild(img)
  } else {
    b.appendChild(iconEl())
  }
  if (count > 1) {
    const n = document.createElement('span')
    n.className = 'mm-pin-count'
    n.textContent = count
    b.appendChild(n)
  }
  b.addEventListener('click', (e) => {
    e.stopPropagation()
    if (count > 1) return map.setZoomAround([m.latitude, m.longitude], Math.min(map.getZoom() + 2, 18))
    emit('marker-click', m)
  })
  // 핀 아래쪽 가운데가 좌표에 오도록 0x0 상자 안에 핀을 둔다
  const wrap = document.createElement('div')
  wrap.className = 'wmap-anchor'
  wrap.appendChild(b)
  return { wrap, pin: b }
}

function groupPins(list) {
  if (!props.cluster) return list.map((m) => ({ m, members: [m] }))
  const R = 46
  const groups = []
  for (const m of list) {
    const p = map.latLngToContainerPoint([m.latitude, m.longitude])
    const solo = m.id === props.selectedId || m.label != null || !!m.kind
    const g = solo ? null : groups.find((x) => !x.solo && Math.hypot(x.x - p.x, x.y - p.y) < R)
    if (g) g.members.push(m)
    else groups.push({ m, x: p.x, y: p.y, solo, members: [m] })
  }
  return groups
}

function draw(fit = true) {
  if (!map) return
  map.invalidateSize()
  layer.clearLayers()
  pinsById = new Map()
  const list = props.markers.filter(valid)
  const points = list.map((m) => L.latLng(m.latitude, m.longitude))
  groupPins(list).forEach(({ m, members }) => {
    const { wrap, pin } = pinEl(m, members.length)
    const baseZ = m.id === props.selectedId ? 1000 : members.length > 1 ? 200 : 0
    const marker = L.marker([m.latitude, m.longitude], {
      icon: L.divIcon({ html: wrap, className: 'wmap-icon', iconSize: [0, 0] }),
      zIndexOffset: baseZ,
      keyboard: false, // 핀 자체가 버튼이라 포커스를 받는다
    })
    pin.addEventListener('mouseenter', () => marker.setZIndexOffset(2000))
    pin.addEventListener('mouseleave', () => marker.setZIndexOffset(baseZ))
    pin.addEventListener('focus', () => marker.setZIndexOffset(2000))
    pin.addEventListener('blur', () => marker.setZIndexOffset(baseZ))
    marker.addTo(layer)
    members.forEach((x) => pinsById.set(x.id, { el: pin, marker, baseZ }))
  })
  if (props.path && points.length > 1) {
    const line = props.routePath?.length > 1 ? props.routePath.map((p) => L.latLng(p[0], p[1])) : points
    const color = getComputedStyle(document.documentElement).getPropertyValue('--mm-route').trim() || '#0f8b8d'
    L.polyline(line, { color, weight: 5, opacity: 0.9, dashArray: props.dashed ? '8 8' : null, interactive: false }).addTo(layer)
  }
  if (fit && points.length) programmatic = true
  if (fit && points.length === 1) {
    if (map.getZoom() < 13) map.setZoom(15, { animate: false })
    centerOn(points[0])
  }
  if (fit && points.length > 1) {
    map.fitBounds(L.latLngBounds(points), { paddingTopLeft: [60 + props.padLeft, 60], paddingBottomRight: [60 + props.padRight, 60], maxZoom: 16, animate: false })
  }
}

/** 패널에 가려지지 않은 영역의 가운데에 pos 가 오도록 옮긴다 */
function centerOn(pos) {
  if (!props.padLeft) return map.setView(pos, map.getZoom(), { animate: false })
  const p = map.project(pos, map.getZoom()).subtract([props.padLeft / 2, 0])
  map.setView(map.unproject(p, map.getZoom()), map.getZoom(), { animate: false })
}

function drawPicked() {
  if (!map) return
  pickedLayer?.remove()
  pickedLayer = null
  if (props.picked?.latitude) {
    pickedLayer = L.circleMarker([props.picked.latitude, props.picked.longitude], { radius: 9, color: '#fff', weight: 3, fillColor: '#ff6b4a', fillOpacity: 1 }).addTo(map)
  }
}

function currentView() {
  const b = map.getBounds()
  const minLng = props.padLeft ? map.containerPointToLatLng([props.padLeft, 0]).lng : b.getWest()
  // 카카오 지도 축척(level, 1=가장 가까이)과 비슷한 값으로 바꿔 알린다
  return { minLat: b.getSouth(), maxLat: b.getNorth(), minLng, maxLng: b.getEast(), level: Math.max(1, 20 - map.getZoom()) }
}

onMounted(() => {
  map = L.map(el.value, { zoomControl: false, worldCopyJump: true, minZoom: 2 }).setView([35, 135], 4)
  L.control.zoom({ position: 'topright' }).addTo(map)
  L.tileLayer(TILE, { attribution: ATTRIBUTION, maxZoom: 19 }).addTo(map)
  layer = L.layerGroup().addTo(map)
  map.on('click', (e) => {
    if (props.clickable) emit('map-click', { latitude: e.latlng.lat, longitude: e.latlng.lng })
  })
  map.on('moveend', () => {
    if (!map) return
    emit('view-change', { ...currentView(), byUser: !programmatic })
    programmatic = false
  })
  map.on('zoomend', () => props.cluster && map && draw(false))
  lastFitKey = props.fitKey
  draw()
  drawPicked()
  resizeObserver = new ResizeObserver(() => map?.invalidateSize())
  resizeObserver.observe(el.value)
})

function shouldFit() {
  if (props.fitKey === undefined) return true
  const changed = props.fitKey !== lastFitKey
  lastFitKey = props.fitKey
  return changed
}
watch(() => props.markers, () => draw(shouldFit()), { deep: true })
watch(() => props.selectedId, (id) => {
  draw(false)
  const m = props.markers.find((x) => x.id === id)
  if (m && map && valid(m)) {
    programmatic = true
    centerOn(L.latLng(m.latitude, m.longitude))
  }
})
watch(() => props.hoverId, (id, old) => {
  const prev = pinsById.get(old)
  if (prev) {
    prev.el.classList.remove('hover')
    prev.marker.setZIndexOffset(prev.baseZ)
  }
  const cur = pinsById.get(id)
  if (cur) {
    cur.el.classList.add('hover')
    cur.marker.setZIndexOffset(2000)
  }
})
watch(() => props.picked, drawPicked, { deep: true })
watch(() => [props.routePath, props.dashed], () => draw(false))
watch(() => props.fitKey, () => draw(shouldFit()))
watch(() => [props.path, props.cluster], () => draw(false))
onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  map?.remove()
  map = null
})
</script>

<template>
  <div class="kmap-wrap">
    <div ref="el" class="kmap wmap" role="application" aria-label="지도"></div>
  </div>
</template>

<style>
/* Leaflet 내부 z-index(400~1000)가 지도 위에 뜨는 패널을 덮지 않도록 쌓임 맥락을 지도 안에 가둔다 */
.wmap { background: var(--mm-surface); font-family: inherit; isolation: isolate; }
.wmap-icon { background: none; border: 0; }
.wmap-anchor { position: absolute; left: 0; bottom: 0; translate: -50% 0; }
.wmap .leaflet-control-attribution { font-size: 10px; }
/* 화면의 흰 바탕·코랄 강조와 어울리도록 배경 타일의 채도를 낮춘다 */
.wmap .leaflet-tile-pane { filter: saturate(0.55) brightness(1.04); }
</style>
