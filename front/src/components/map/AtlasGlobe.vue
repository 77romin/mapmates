<script setup>
import { computed, ref, watch } from 'vue'
import { geoCentroid, geoGraticule10, geoOrthographic, geoPath } from 'd3-geo'

const props = defineProps({ features: Array, selected: Object, visited: Array })
const emit = defineEmits(['select'])
const lon = ref(115)
const lat = ref(30)
const zoom = ref(1)
const grid = geoGraticule10()
const path = computed(() => geoPath(geoOrthographic().translate([200, 200])
  .scale(180 * zoom.value).rotate([-lon.value, -lat.value]).precision(0.5)))
watch(() => props.selected, feature => {
  if (!feature) return
  const center = geoCentroid(feature)
  lon.value = center[0]
  lat.value = center[1]
}, { immediate: true })

let drag
function start(e) {
  if (!e.isPrimary || e.button !== 0) return
  e.target.setPointerCapture(e.pointerId)
  drag = { x: e.clientX, y: e.clientY, lon: lon.value, lat: lat.value,
    scale: 135 / (e.currentTarget.clientWidth * zoom.value), moved: false }
}
function rotate(e) {
  if (!drag || !e.isPrimary) return
  const dx = e.clientX - drag.x
  const dy = e.clientY - drag.y
  if (!drag.moved && Math.hypot(dx, dy) < 4) return
  drag.moved = true
  lon.value = drag.lon - dx * drag.scale
  lat.value = Math.max(-90, Math.min(90, drag.lat + dy * drag.scale))
}
function finish(e) {
  if (!drag || !e.isPrimary) return
  const code = e.target.dataset.code
  if (code && !drag.moved) emit('select', code)
  drag = null
}
</script>

<template>
  <div class="globe">
    <svg viewBox="0 0 400 400" aria-label="3D 지구본, 드래그하거나 방향키로 회전" tabindex="0"
      @pointerdown="start" @pointermove="rotate" @pointerup="finish" @pointercancel="drag = null"
      @keydown.left.prevent="lon -= 12" @keydown.right.prevent="lon += 12"
      @keydown.up.prevent="lat = Math.min(90, lat + 10)" @keydown.down.prevent="lat = Math.max(-90, lat - 10)">
      <defs>
        <radialGradient id="atlas-shade" cx="36%" cy="30%" r="72%">
          <stop stop-color="#fff" stop-opacity=".2"/>
          <stop offset=".64" stop-color="#fff" stop-opacity="0"/>
          <stop offset=".94" stop-color="#143c62" stop-opacity=".26"/>
          <stop offset="1" stop-color="#0c3453" stop-opacity=".44"/>
        </radialGradient>
      </defs>
      <circle cx="200" cy="200" :r="180 * zoom" fill="#aedbea"/>
      <path :d="path(grid)" fill="none" stroke="white" stroke-opacity=".4" stroke-width=".65"/>
      <path v-for="(f,i) in features" :key="i" :d="path(f)" :data-code="f.properties.code"
        :fill="visited.includes(f.properties.code) ? '#ff6b4a' : '#eef1ef'" stroke="white" stroke-width=".85">
        <title>{{ f.properties.name }}</title>
      </path>
      <circle cx="200" cy="200" :r="180 * zoom" fill="url(#atlas-shade)" pointer-events="none"/>
      <path v-if="selected" :d="path(selected)" pointer-events="none" stroke="#783021" stroke-width="2.6"
        stroke-linejoin="round" :fill="visited.includes(selected.properties.code) ? '#c93d22' : 'none'"/>
    </svg>
    <div class="controls">
      <button aria-label="지구본 확대" :disabled="zoom >= 8" @click="zoom *= 2">+</button>
      <button aria-label="지구본 축소" :disabled="zoom <= 1" @click="zoom /= 2">−</button>
    </div>
  </div>
</template>

<style scoped>
.globe { display: grid; place-items: center; overflow: hidden; position: relative; background: radial-gradient(ellipse, #f7fcff, #e3eef4); }
svg { position: absolute; width: min(100%, 420px); height: 100%; touch-action: none; cursor: grab; user-select: none; overflow: visible; filter: drop-shadow(0 10px 10px #16496c29); }
svg:active { cursor: grabbing; }
svg:focus:not(:focus-visible) { outline: none; }
svg:focus-visible { outline: 2px solid #315b85; outline-offset: -3px; border-radius: 50%; }
.controls { position: absolute; bottom: 12px; right: 12px; display: grid; border-radius: 10px; overflow: hidden; }
button { background: white; border: 0; width: 36px; height: 36px; font-size: 21px; }
button:disabled { color: #abb6bf; }
</style>
