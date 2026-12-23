<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { imageUrl } from '@/api/http'

/**
 * 새 여행 스탬프를 보여 주는 연출. 여권이 화면 앞으로 튀어나와 펼쳐지고, 도장이 쾅 찍힌다.
 * 찍힌 도장을 누르면 open 으로 그 스탬프를 알린다. paused 면(위에 팝업이 떠 있으면) Esc 를 무시한다.
 * stamps 를 하나씩 보여 주고, 다 보면 close 를 보낸다. 움직임 줄이기 설정이면 바로 찍힌 모습만 보인다.
 */
const props = defineProps({
  stamps: { type: Array, required: true }, // [{ applicationId, country, city, date, icon }]
  owner: { type: String, default: '여행자' },
  photo: { type: String, default: '' }, // 프로필 사진 경로
  paused: Boolean,
})
const emit = defineEmits(['close', 'open'])
const photoFailed = ref(false)

const index = ref(0)
const play = ref(0) // 바뀔 때마다 애니메이션을 처음부터 다시 돈다
const dialog = ref(null)
const current = computed(() => props.stamps[index.value])
const last = computed(() => index.value >= props.stamps.length - 1)

function next() {
  if (last.value) return emit('close')
  index.value += 1
  play.value += 1
}
function onKey(e) {
  if (e.key === 'Escape' && !props.paused) emit('close')
}

watch(() => props.stamps, () => {
  index.value = 0
  play.value += 1
})
onMounted(async () => {
  document.addEventListener('keydown', onKey)
  document.body.style.overflow = 'hidden'
  await nextTick()
  dialog.value?.focus()
})
onBeforeUnmount(() => {
  document.removeEventListener('keydown', onKey)
  document.body.style.overflow = ''
})
</script>

<template>
  <div class="backdrop" @click.self="emit('close')">
    <div ref="dialog" class="stage" role="dialog" aria-modal="true" aria-labelledby="stamp-title" tabindex="-1">
      <div :key="play" class="booklet">
        <!-- 오른쪽 쪽에 도장이 찍힌다. 왼쪽 쪽(사진·이름)은 앞표지 안쪽에 있다 -->
        <div class="page right">
          <div class="page-head">VISAS · 입국 도장</div>
          <div class="seal-wrap">
            <button type="button" class="seal" :class="{ square: current.icon === 'bi-airplane-fill' }"
              :aria-label="`${current.city} 동행 일정 보기`" @click="emit('open', current)">
              <div class="country">{{ current.country }}</div>
              <i class="bi" :class="current.icon" aria-hidden="true"></i>
              <div class="city">{{ current.city }}</div>
              <div class="date">{{ current.date }}</div>
            </button>
            <span class="ink" aria-hidden="true"></span>
          </div>
        </div>
        <!-- 앞표지. 펼쳐지면서 왼쪽으로 넘어간다 -->
        <div class="cover" aria-hidden="true">
          <div class="cover-front">
            <div class="emblem"><i class="bi bi-globe-asia-australia"></i></div>
            <div class="cover-title">여행 여권</div>
            <div class="cover-sub">PASSPORT</div>
            <div class="cover-brand">너랑 갈.지도</div>
          </div>
          <div class="cover-back page">
          <div class="page-head">PASSPORT · 여행 여권</div>
          <div class="photo" aria-hidden="true">
            <img v-if="photo && !photo.endsWith('/default.png') && !photoFailed" :src="imageUrl(photo)" alt="" @error="photoFailed = true" />
            <i v-else class="bi bi-person-fill"></i>
          </div>
          <dl class="fields">
            <div><dt>이름 / Name</dt><dd>{{ owner }}</dd></div>
            <div><dt>발행 / Issued by</dt><dd>너랑 갈.지도</dd></div>
          </dl>
          <div class="mrz" aria-hidden="true">P&lt;KOR&lt;MAPMATES&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;<br />WITH&lt;YOU&lt;MAP&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;&lt;</div>
        </div>
        </div>
        <!-- 위에서 내려와 쾅 찍히는 도장 손잡이 -->
        <div class="rubber" aria-hidden="true"><span class="handle"></span><span class="base"></span></div>
      </div>

      <div class="caption">
        <h2 id="stamp-title">새 도장이 찍혔어요!</h2>
        <p>{{ current.country }} · {{ current.city }} · {{ current.date }}<br /><span class="hint">도장을 누르면 그날의 동행을 볼 수 있어요</span></p>
        <button type="button" class="btn btn-coral px-4" @click="next">
          {{ last ? '여권 보러 가기' : `다음 도장 (${index + 1}/${stamps.length})` }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.backdrop { position: fixed; inset: 0; z-index: 2000; display: grid; place-items: center; padding: 16px;
  background: radial-gradient(circle at 50% 40%, #1f2a44cc, #0b1222ee); }
.stage { display: grid; justify-items: center; gap: 26px; outline: none; width: 100%; }

/* 여권: 펼친 크기 기준. 접혀 있을 때는 오른쪽 반만 보이도록 왼쪽 쪽은 표지 뒤에 숨는다 */
.booklet { --w: min(300px, 44vw); --h: calc(var(--w) * 1.38); position: relative; width: calc(var(--w) * 2); height: var(--h);
  perspective: 1800px; animation: pop .6s cubic-bezier(.2, 1.4, .4, 1) both, center 1s .55s cubic-bezier(.6, .05, .3, 1) both, shake .32s 2.35s linear; }
.page { position: absolute; top: 0; width: var(--w); height: 100%; padding: calc(var(--w) * .07); background:
  repeating-radial-gradient(circle at 30% 20%, #e9eef5 0 1px, transparent 1px 7px), #f8f6ef; color: #2b3a55;
  box-shadow: inset 0 0 0 1px #d8d3c4; overflow: hidden; }
.right { left: var(--w); border-radius: 0 12px 12px 0; box-shadow: inset 14px 0 18px -14px #0004, inset 0 0 0 1px #d8d3c4; }
.page-head { font-size: 11px; font-weight: 800; letter-spacing: .12em; color: #6a7a93; }
.photo { width: 38%; aspect-ratio: 3 / 4; margin: 14px 0 12px; display: grid; place-items: center; background: #dfe5ee;
  border-radius: 6px; overflow: hidden; color: #9aa8bd; font-size: calc(var(--w) * .16); }
.photo img { width: 100%; height: 100%; object-fit: cover; }
.fields { margin: 0; font-size: 12px; }
.fields div + div { margin-top: 8px; }
.fields dt { font-weight: 500; color: #7b879a; font-size: 10px; }
.fields dd { margin: 0; font-weight: 800; font-size: 14px; overflow-wrap: anywhere; }
.mrz { position: absolute; left: 7%; right: 7%; bottom: 7%; font: 600 9px/1.5 ui-monospace, monospace; color: #8a94a5;
  letter-spacing: .06em; overflow: hidden; white-space: nowrap; }

.cover { position: absolute; top: 0; left: var(--w); width: var(--w); height: 100%; transform-origin: left center;
  transform-style: preserve-3d; animation: open 1s .55s cubic-bezier(.6, .05, .3, 1) both; z-index: 2; }
.cover-front, .cover-back { position: absolute; inset: 0; border-radius: 0 12px 12px 0; backface-visibility: hidden; }
.cover-front { display: grid; align-content: center; justify-items: center; gap: 6px; color: #e6c773;
  background: radial-gradient(circle at 30% 20%, #2c3d63, #172240 70%); box-shadow: inset 0 0 0 1px #0006, 0 18px 40px #0007; }
.cover-back { transform: rotateY(180deg); border-radius: 12px 0 0 12px; width: auto; box-shadow: inset -14px 0 18px -14px #0004, inset 0 0 0 1px #d8d3c4; }
.emblem { width: calc(var(--w) * .34); aspect-ratio: 1; display: grid; place-items: center; border: 2px solid currentColor;
  border-radius: 50%; font-size: calc(var(--w) * .17); margin-bottom: 10px; }
.cover-title { font-size: calc(var(--w) * .1); font-weight: 850; letter-spacing: .08em; }
.cover-sub { font-size: calc(var(--w) * .05); font-weight: 700; letter-spacing: .4em; }
.cover-brand { position: absolute; bottom: 9%; font-size: 12px; font-weight: 700; opacity: .8; }

/* 도장 */
.seal-wrap { position: absolute; inset: 0; display: grid; place-items: center; }
.seal { width: calc(var(--w) * .62); aspect-ratio: 1; display: grid; align-content: center; justify-items: center; gap: 2px;
  color: #c0392b; border: 5px double; border-radius: 50%; text-align: center; transform: rotate(-9deg);
  background: none; padding: 0; font: inherit; cursor: pointer; mix-blend-mode: multiply; animation: inked .08s 2.32s both; }
.seal:focus-visible { outline: 3px solid var(--mm-coral); outline-offset: 4px; }
.seal.square { border-radius: 22px; transform: rotate(7deg); aspect-ratio: auto; min-height: calc(var(--w) * .52); color: #1f5fa8; }
.seal .country { font-size: 13px; font-weight: 800; }
.seal i { font-size: 18px; }
.seal .city { font-size: clamp(18px, calc(var(--w) * .095), 28px); font-weight: 900; line-height: 1.15; padding: 3px 8px;
  border-block: 1.5px solid; max-width: 90%; overflow-wrap: anywhere; }
.seal .date { font-size: 12px; font-weight: 750; margin-top: 3px; }
.ink { position: absolute; width: calc(var(--w) * .8); aspect-ratio: 1; border-radius: 50%; pointer-events: none;
  background: radial-gradient(circle, #c0392b33, transparent 65%); animation: splash .5s 2.32s ease-out both; }
.rubber { position: absolute; left: calc(var(--w) * 1.5); top: 50%; width: calc(var(--w) * .5); translate: -50% -50%;
  display: grid; justify-items: center; z-index: 3; animation: slam 1.05s 1.45s both; pointer-events: none; }
.rubber .handle { width: 34%; height: calc(var(--w) * .3); border-radius: 40% 40% 12px 12px; background: linear-gradient(90deg, #6b3f22, #a8693d 45%, #6b3f22); }
.rubber .base { width: 100%; height: calc(var(--w) * .1); margin-top: -4px; border-radius: 8px; background: linear-gradient(#3b3b3b, #1d1d1d);
  box-shadow: 0 6px 0 #9b2a1f; }

.caption { text-align: center; color: white; animation: rise .4s 2.6s both; }
.caption h2 { font-size: 24px; font-weight: 850; margin: 0 0 4px; }
.caption p { margin: 0 0 16px; opacity: .85; }
.hint { font-size: 13px; }

/* 접혀 있을 때는 표지(오른쪽 반)가 가운데 오도록 왼쪽으로 옮겨 두고, 펼치면서 제자리로 온다 */
@keyframes pop { from { transform: translateY(40vh) scale(.4) rotate(-8deg); opacity: 0; } to { transform: none; opacity: 1; } }
@keyframes center { from { translate: calc(var(--w) * -.5) 0; } to { translate: 0 0; } }
@keyframes open { from { transform: rotateY(0); } to { transform: rotateY(-180deg); } }
@keyframes slam {
  0% { transform: translateY(-75vh) rotate(-14deg); opacity: 0; }
  40% { transform: translateY(-38%) rotate(-6deg); opacity: 1; }
  78% { transform: translateY(-38%) rotate(-6deg); }
  84% { transform: translateY(2%) scale(1.04, .94); }
  92% { transform: translateY(-14%); opacity: 1; }
  100% { transform: translateY(-80vh); opacity: 0; }
}
@keyframes inked { from { opacity: 0; transform: rotate(-9deg) scale(1.25); } }
.seal.square { animation-name: inked-sq; }
@keyframes inked-sq { from { opacity: 0; transform: rotate(7deg) scale(1.25); } }
@keyframes splash { from { transform: scale(.4); opacity: 1; } to { transform: scale(1.4); opacity: 0; } }
@keyframes shake { 25% { translate: 0 5px; } 50% { translate: -3px -2px; } 75% { translate: 2px 2px; } }
@keyframes rise { from { opacity: 0; transform: translateY(12px); } }

@media (max-width: 560px) {
  .booklet { --w: 44vw; }
  .page { padding: 10px; }
  .fields { display: none; }
  .mrz { font-size: 7px; }
}
@media (prefers-reduced-motion: reduce) {
  .booklet, .cover, .seal, .ink, .caption { animation: none !important; }
  .cover { transform: rotateY(-180deg); }
  .rubber, .ink { display: none; }
}
</style>
