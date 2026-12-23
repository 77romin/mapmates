<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { hasSeen, markSeen } from '@/utils/tutorial'

const emit = defineEmits(['browse'])
const key = 'mm_home_tour_v1'
const steps = [
  { title: '너랑 갈지도에 오신 걸 환영해요!', text: '여행 내내 같이 다니지 않아도 괜찮아요. 한 끼, 한 번의 산책을 함께할 동행을 찾는 법을 알려드릴게요.' },
  { target: 'browse', title: '어떤 여행이 끌리세요?', text: '동행 둘러보기를 누르면 지금 모집 중인 글이 보여요. 마음에 드는 글을 열고 함께할 일정만 고르세요.' },
  { target: 'match', title: '원하는 여행을 말해 보세요', text: '“부산에서 토요일 저녁에 회 먹을 사람을 찾고 있어.” 로그인하고 이렇게 말하면 AI가 조건에 맞는 동행을 추천해요.' },
  { target: 'map', title: '여행지 근처에서 찾아보세요', text: '지도를 옮기면 그 지역의 모집글이 보여요. 번호가 적힌 핀을 누르면 같은 번호의 글을 찾을 수 있어요.' },
  { target: 'write', title: '내 여행에 초대해 보세요', text: '로그인 후 내 일정에서 여행을 만들고, 함께하고 싶은 일정을 골라 모집글을 올릴 수 있어요.' },
  { title: '이제 함께 떠나볼까요?', text: '모집글을 둘러보며 첫 동행을 찾아보세요. 이 안내는 홈 배너의 사용법에서 다시 볼 수 있어요.' },
]
const dialog = ref(null)
const card = ref(null)
const nextButton = ref(null)
const index = ref(0)
const step = computed(() => steps[index.value])
const last = computed(() => index.value === steps.length - 1)
const ring = ref(null)
const position = ref({})
let origin = 0
let observer
const px = n => Math.round(n) + 'px'

function place() {
  if (!dialog.value?.open) return
  const { clientWidth: w, clientHeight: h } = dialog.value
  const target = step.value.target && [...document.querySelectorAll('[data-tour="' + step.value.target + '"]')]
    .find(el => el.getClientRects().length)
  if (!target) {
    ring.value = null
    position.value = {}
    return
  }
  const nav = document.querySelector('.mm-nav')
  const rect = target.getBoundingClientRect()
  const height = card.value.scrollHeight
  const safeTop = (nav?.offsetHeight || 0) + 18
  // 작은 화면에서는 강조할 버튼을 위쪽으로 옮겨 설명과 다음 버튼의 공간을 확보한다.
  if (!nav?.contains(target) && (rect.top < safeTop || rect.bottom > h - 12 ||
      Math.max(rect.top, h - rect.bottom) < height + 40)) {
    window.scrollBy({ top: rect.top - safeTop, behavior: 'instant' })
  }
  const r = target.getBoundingClientRect()
  ring.value = { top: px(r.top - 6), left: px(r.left - 6), width: px(r.width + 12), height: px(r.height + 12) }
  const width = card.value.offsetWidth
  const below = h - r.bottom >= height + 40 || h - r.bottom > r.top
  const space = (below ? h - r.bottom : r.top) - 36
  const top = below ? r.bottom + 22 : r.top - 22 - Math.min(height, space)
  position.value = {
    top: px(top), left: px(Math.max(12, Math.min(w - width - 12, r.left + r.width / 2 - width / 2))),
    maxHeight: px(Math.max(110, space)),
  }
}

async function move(n) {
  index.value = n
  ring.value = step.value.target ? {} : null
  position.value = {}
  await nextTick()
  if (!dialog.value?.open) return
  if (!step.value.target) window.scrollTo({ top: origin, behavior: 'instant' })
  place()
  await nextTick()
  if (!dialog.value?.open) return
  card.value.scrollTop = 0
  nextButton.value.focus({ preventScroll: true })
}
function start() {
  origin = window.scrollY
  dialog.value.showModal()
  observer = new ResizeObserver(place)
  observer.observe(dialog.value)
  observer.observe(document.querySelector('.home'))
  move(0)
}
function finish(browse = false) {
  observer?.disconnect()
  markSeen(key)
  dialog.value.close()
  window.scrollTo({ top: origin, behavior: 'instant' })
  if (browse) emit('browse')
}
function forward() {
  if (last.value) finish(true)
  else move(index.value + 1)
}
onMounted(() => {
  if (!hasSeen(key)) start()
})
onBeforeUnmount(() => {
  observer?.disconnect()
  dialog.value?.close()
})
</script>

<template>
  <button class="help" type="button" @click="start"><i class="bi bi-question-circle" aria-hidden="true"></i> 사용법</button>
  <Teleport to="body">
    <dialog class="tour-open" ref="dialog" aria-labelledby="tour-title" aria-describedby="tour-copy" :class="{ centered: !ring }"
      @cancel.prevent="finish()" @keydown.left.prevent="index && move(index - 1)" @keydown.right.prevent="!last && forward()">
      <div v-if="ring" class="spot" :style="ring" aria-hidden="true"></div>
      <section ref="card" :style="position">
        <div class="tools">
          <span>{{ index + 1 }} <span class="total">/ {{ steps.length }}</span></span>
          <button class="quiet" type="button" @click="finish()">{{ last ? '닫기' : '건너뛰기' }}</button>
        </div>
        <div :key="index" class="story" aria-live="polite" aria-atomic="true">
          <div class="scene" aria-hidden="true">
            <svg v-if="!step.target" viewBox="0 0 340 100" class="trail" fill="none">
              <circle cx="256" cy="40" r="22" fill="#ffe1c0"/>
              <path d="M10 81C38 14 84 38 78 55S43 49 73 35Q106 18 149 62M198 62Q242 99 288 38" stroke="#e78661" stroke-width="2" stroke-linecap="round" stroke-dasharray="4 7"/>
              <path d="M285 34l31-14-13 31-5-13z" fill="#1f2a44"/><path d="M298 38l18-18" stroke="white"/>
              <path d="M3 88 Q48 83 81 88T151 88M204 88h82m10 0h28" stroke="#96cecb" stroke-width="3" stroke-linecap="round"/>
            </svg>
            <svg class="buddy" viewBox="0 0 120 112" fill="none" stroke-linecap="round" stroke-linejoin="round">
              <ellipse cx="59" cy="103" rx="41" ry="5" fill="#173852" opacity=".13"/>
              <g stroke="#14334a" stroke-width="4">
                <path d="M43 30V10h31v20"/>
                <path d="M45 10h27" stroke-width="9"/>
                <path d="M36 91v7m46-7v7" stroke-width="11"/>
                <path d="M23 68Q8 68 7 51M96 66q14-2 16-20" stroke-width="6"/>
                <rect x="24" y="25" width="77" height="67" rx="15" fill="#126471"/>
                <rect x="18" y="25" width="75" height="67" rx="15" fill="#48cec0"/>
              </g>
              <path d="M26 42q0-10 11-10h24" stroke="#abf6df" stroke-width="4"/>
              <path d="M21 73q0 16 13 16h44q11 0 12-16z" fill="#199e9e"/>
              <path d="M22 73h67" stroke="#14334a" stroke-width="3"/>
              <path d="M33 73v7" stroke="#ffda6e" stroke-width="5"/>
              <g stroke="#123449" stroke-width="5">
                <path :d="last ? 'M33 52q5-9 10 0' : 'M39 47v6'"/>
                <path :d="index === 1 || last ? 'M65 52q5-9 10 0' : 'M70 47v6'"/>
                <path v-if="index === 2" d="M53 58v3" stroke-width="7"/>
                <path v-else d="M48 57q6 9 13 0" stroke-width="3.5"/>
              </g>
              <path d="M29 59h6m39 0h6" stroke="#ffad87" stroke-width="5"/>
              <g transform="rotate(-14 79 81)">
                <rect x="66" y="71" width="26" height="19" rx="4" fill="#fff5d9"/>
                <circle cx="83" cy="77" r="4" fill="#ff7957"/>
                <path d="M68 87l8-10 6 7 4-3 4 6" fill="#164862"/>
              </g>
              <g :transform="'rotate(' + (index % 2 ? -12 : 12) + ' 74 13)'">
                <path d="M74 10l14 9" stroke="#14334a" stroke-width="3"/>
                <path d="M85 13h12l10 10-15 15-10-10V16z" fill="#ffcd55" stroke="#14334a" stroke-width="2.5"/>
                <circle cx="88" cy="19" r="2" fill="#14334a"/>
                <path d="M90 28l7-7" stroke="#dd603f" stroke-width="3"/>
              </g>
              <path v-if="index === 3 || last" d="M11 14v15M4 21h14M109 4v10m-5-5h10" stroke="#f19436" stroke-width="4"/>
            </svg>
          </div>
          <h2 id="tour-title">{{ step.title }}</h2>
          <p id="tour-copy">{{ step.text }}</p>
        </div>
        <div class="tools bottom">
          <div class="progress-dots" aria-hidden="true"><span v-for="(_, i) in steps" :key="i" :class="{ current: i === index }"></span></div>
          <button v-if="index" class="quiet" type="button" @click="move(index - 1)">이전</button>
          <button ref="nextButton" class="next" type="button" autofocus @click="forward">
            {{ last ? '동행 둘러보기' : index ? '다음' : '시작하기' }} <i class="bi bi-arrow-right" aria-hidden="true"></i>
          </button>
        </div>
      </section>
    </dialog>
  </Teleport>
</template>

<style scoped>
.help { position: absolute; top: 20px; right: 24px; color: white; background: #0c1c35aa; border: 1px solid #ffffff66; padding: 8px 14px; border-radius: 24px; font-size: 14px; font-weight: 650; }
.help:hover { background: var(--mm-ink); }
:global(html:has(dialog.tour-open[open])) { overflow: hidden; }
dialog { position: fixed; inset: 0; width: 100%; height: 100%; max-width: none; max-height: none; margin: 0; padding: 0; border: none; background: transparent; color: var(--mm-ink); overflow: hidden; letter-spacing: -.025em; }
dialog::backdrop { background: transparent; }
dialog.centered { background: #08142aaa; }
.spot { position: absolute; border-radius: 17px; box-shadow: 0 0 0 3px #ff9878, 0 0 0 200vmax #08142aaa; }
section { position: absolute; width: min(362px, 100% - 24px); background: white; padding: 12px 24px 20px; border-radius: 22px; box-shadow: 0 16px 52px #0a173636; overflow: auto; }
.centered section { top: 50%; left: 50%; transform: translate(-50%, -50%); width: min(420px, 100% - 28px); max-height: calc(100% - 28px); }
.tools, .progress-dots { display: flex; align-items: center; }
.tools { justify-content: space-between; font-size: 14px; font-weight: 750; }
.total { color: var(--mm-muted); font-weight: 500; }
button { font-weight: 650; border: 0; }
.quiet { background: none; color: var(--mm-muted); padding: 10px 0; }
.quiet:hover { color: var(--mm-ink); text-decoration: underline; }
.story { display: grid; grid-template-columns: 58px 1fr; align-items: center; gap: 10px; }
.centered .story { display: block; text-align: center; }
.scene { position: relative; }
.trail { width: 100%; height: 104px; }
.buddy { display: block; width: 100%; }
.centered .buddy { width: 110px; position: absolute; left: calc(50% - 55px); top: 0; }
h2 { margin: 0; font-size: 21px; font-weight: 800; line-height: 1.3; letter-spacing: -.04em; word-break: keep-all; }
.centered h2 { margin: 12px 0 10px; font-size: 24px; }
p { grid-column: 1 / -1; color: #51596a; font-size: 16px; line-height: 1.6; word-break: keep-all; margin: 0; }
.bottom { margin-top: 22px; gap: 18px; }
.progress-dots { gap: 5px; margin-right: auto; }
.progress-dots span { width: 6px; height: 6px; border-radius: 5px; background: #dce0e8; }
.progress-dots .current { width: 20px; background: var(--mm-coral); }
.next { background: var(--mm-coral-dark); color: white; padding: 12px 18px; border-radius: 13px; font-size: 15px; }
.next:hover { background: var(--mm-coral-darker); }
.next i { margin-left: 6px; }
@media (max-width: 720px) {
  .help { top: 12px; right: 10px; font-size: 13px; padding: 8px 10px; }
  section { padding: 10px 18px 18px; }
  .centered h2 { font-size: 21px; }
  h2 { font-size: 19px; }
  p { font-size: 15px; }
  .bottom { gap: 10px; }
  .next { padding: 12px; font-size: 14px; }
  .progress-dots { gap: 3px; }
}
@media (prefers-reduced-motion: no-preference) {
  .story { animation: arrive .22s ease-out; }
  .buddy { animation: wave .55s ease-out; transform-origin: bottom center; }
  .progress-dots span { transition: width .2s; }
  @keyframes arrive { from { opacity: .35; transform: translateY(5px); } }
  @keyframes wave { 30% { transform: rotate(-9deg); } 65% { transform: rotate(6deg); } }
}
</style>
