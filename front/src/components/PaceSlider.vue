<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { PACES } from '@/utils/codes'

/**
 * 여행 속도 고르기 (A7). 끌 때는 손가락을 그대로 따라가고, 놓으면 가까운 칸으로 부드럽게 붙는다.
 * 값은 1~5 정수로만 내보낸다.
 */
const props = defineProps({ modelValue: { type: Number, default: 3 }, id: { type: String, default: 'travel-pace' } })
const emit = defineEmits(['update:modelValue'])

const HINTS = {
  1: '하루 한두 곳, 쉬는 시간을 넉넉히',
  2: '카페에서 쉬어 가며 천천히',
  3: '보고 싶은 곳은 보고, 쉴 때는 쉬고',
  4: '아침 일찍 나서서 여러 곳을',
  5: '빈틈없이 꽉 채워서',
}

const pos = ref(props.modelValue || 3) // 화면에 보이는 위치 (소수 가능)
const dragging = ref(false)
const target = ref(pos.value) // 붙을 칸 (움직이는 중에도 키를 연달아 누르면 여기서 센다)
const current = computed(() => Math.min(5, Math.max(1, Math.round(pos.value))))
const pct = computed(() => ((pos.value - 1) / 4) * 100)

watch(() => props.modelValue, (v) => { if (!dragging.value && v && v !== current.value) glide(v, false) })

let frame = 0
function glide(to, emitValue = true) {
  cancelAnimationFrame(frame)
  target.value = to
  const from = pos.value
  const start = performance.now()
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  const ms = reduce ? 0 : 180
  const step = (now) => {
    const t = ms ? Math.min(1, (now - start) / ms) : 1
    pos.value = from + (to - from) * (1 - (1 - t) ** 3)
    if (t < 1) frame = requestAnimationFrame(step)
  }
  frame = requestAnimationFrame(step)
  if (emitValue && to !== props.modelValue) emit('update:modelValue', to)
}
onBeforeUnmount(() => cancelAnimationFrame(frame))

function onInput(e) {
  dragging.value = true
  cancelAnimationFrame(frame)
  pos.value = Number(e.target.value)
}
function settle() {
  if (!dragging.value) return
  dragging.value = false
  glide(current.value)
}
function onKey(e) {
  const keys = { ArrowLeft: -1, ArrowDown: -1, ArrowRight: 1, ArrowUp: 1 }
  let to = null
  if (e.key in keys) to = target.value + keys[e.key]
  else if (e.key === 'Home') to = 1
  else if (e.key === 'End') to = 5
  if (to == null) return
  e.preventDefault()
  glide(Math.min(5, Math.max(1, to)))
}
</script>

<template>
  <div class="pace" :class="{ dragging }" :style="{ '--pct': pct + '%' }">
    <div class="head">
      <label class="form-label mb-0" :for="id">여행 속도</label>
      <span class="now" aria-hidden="true">{{ PACES[current - 1].label }}</span>
    </div>
    <p class="hint" aria-live="polite">{{ HINTS[current] }}</p>
    <div class="track-wrap">
      <div class="track" aria-hidden="true">
        <div class="fill"></div>
        <span v-for="p in PACES" :key="p.value" class="dot" :class="{ on: p.value <= current }"
          :style="{ left: ((p.value - 1) / 4) * 100 + '%' }"></span>
      </div>
      <input :id="id" class="range" type="range" min="1" max="5" step="0.01" :value="pos"
        :aria-valuetext="PACES[current - 1].label" aria-valuemin="1" aria-valuemax="5" :aria-valuenow="current"
        @input="onInput" @change="settle" @pointerup="settle" @touchend="settle" @blur="settle" @keydown="onKey" />
    </div>
    <div class="ticks">
      <button v-for="p in PACES" :key="p.value" type="button" :class="{ on: p.value === current }" tabindex="-1"
        :style="{ left: ((p.value - 1) / 4) * 100 + '%' }" @click="glide(p.value)">{{ p.label }}</button>
    </div>
  </div>
</template>

<style scoped>
.pace { background: var(--mm-surface); border: 1px solid var(--mm-line); border-radius: 16px; padding: 18px 20px 14px; }
.head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.head .form-label { font-weight: 700; color: var(--mm-ink); }
.now { background: var(--mm-coral-dark); color: #fff; font-weight: 700; font-size: 14px; padding: 5px 14px; border-radius: 999px; white-space: nowrap; }
.hint { margin: 6px 0 14px; font-size: 14px; color: var(--mm-muted); min-height: 1.5em; }

.track-wrap { position: relative; height: 36px; margin: 0 10px; }
.track { position: absolute; left: 0; right: 0; top: 50%; height: 8px; margin-top: -4px; border-radius: 999px; background: #e3e3e3; }
.fill { position: absolute; left: 0; top: 0; bottom: 0; width: var(--pct); border-radius: inherit; background: linear-gradient(90deg, #ffb59f, var(--mm-coral-dark)); }
.dot { position: absolute; top: 50%; width: 10px; height: 10px; margin: -5px 0 0 -5px; border-radius: 50%; background: #fff; border: 2px solid #cfcfcf; }
.dot.on { border-color: #fff; background: #fff; }

.range { position: absolute; inset: 0 -10px; width: calc(100% + 20px); height: 100%; margin: 0; background: transparent; appearance: none; -webkit-appearance: none; cursor: pointer; touch-action: pan-y; }
.range:focus { outline: none; }
.range::-webkit-slider-runnable-track { height: 36px; background: transparent; }
.range::-moz-range-track { height: 36px; background: transparent; }
.range::-webkit-slider-thumb { -webkit-appearance: none; width: 28px; height: 28px; margin-top: 4px; border-radius: 50%; background: #fff; border: 3px solid var(--mm-coral-dark); box-shadow: 0 2px 6px rgba(31, 42, 68, .25); transition: transform .15s; }
.range::-moz-range-thumb { width: 22px; height: 22px; border-radius: 50%; background: #fff; border: 3px solid var(--mm-coral-dark); box-shadow: 0 2px 6px rgba(31, 42, 68, .25); transition: transform .15s; }
.dragging .range::-webkit-slider-thumb, .range:active::-webkit-slider-thumb { transform: scale(1.12); }
.dragging .range::-moz-range-thumb { transform: scale(1.12); }
.range:focus-visible::-webkit-slider-thumb { box-shadow: 0 0 0 4px rgba(255, 107, 74, .35); }
.range:focus-visible::-moz-range-thumb { box-shadow: 0 0 0 4px rgba(255, 107, 74, .35); }

.ticks { position: relative; height: 1.9em; margin: 4px 10px 0; }
.ticks button { position: absolute; top: 0; transform: translateX(-50%); background: none; border: 0; padding: 4px 2px; font-size: 13px; color: var(--mm-muted); text-align: center; word-break: keep-all; line-height: 1.3; white-space: nowrap; }
.ticks button:first-child { transform: translateX(-10px); text-align: left; }
.ticks button:last-child { transform: translateX(calc(-100% + 10px)); text-align: right; }
.ticks button.on { color: var(--mm-ink); font-weight: 700; }
@media (max-width: 420px) {
  .pace { padding: 16px 14px 12px; }
  .ticks { height: 2.9em; }
  .ticks button { font-size: 12px; white-space: normal; width: max-content; max-width: 60px; }
}
</style>
