<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import SuitcaseBuddy from '@/components/chat/SuitcaseBuddy.vue'
import MatePostPopup from '@/components/mate/MatePostPopup.vue'
import PostCover from '@/components/mate/PostCover.vue'
import { matchApi, memberApi } from '@/api'
import { matchAiApi, matchResultApi } from '@/api/mate'
import { useAuthStore } from '@/stores/auth'
import { COUNTRIES } from '@/utils/codes'
import { formatMinutes, formatRange } from '@/utils/format'

/**
 * 화면 아래를 돌아다니는 캐리어 챗봇. 어느 화면에 붙일지는 App.vue 가 정한다.
 * 누르면 대화창이 열리고, 문장으로 적은 조건을 E1 으로 바꿔 E2 로 찾은 모집글을 보여 준다.
 * 모집글을 누르면 팝업(S21)에서 지도·일정·댓글을 보고 바로 동행을 요청한다.
 * 여행지나 날짜가 빠지면 되묻고, 다음 답을 앞 문장에 이어 붙여 다시 뽑는다.
 * 한 번 찾은 뒤 "날짜만 다음 주로"처럼 일부만 말하면, 그 말에서 뽑힌 칸만 앞 조건에 덮어써 다시 찾는다.
 * 여행지와 날짜를 다 말하면 새 검색으로 본다.
 */
const auth = useAuthStore()
const route = useRoute()

const open = ref(false)
const input = ref('')
const busy = ref(false)
const messages = ref([])
const opened = ref(null) // 팝업으로 연 추천 결과
const log = ref(null)
const field = ref(null)
const launcher = ref(null)
let seq = 0
let pending = '' // 조건이 모자라 되물은 문장. 다음 답을 여기에 이어 붙인다
let last = null // 마지막으로 찾아본 조건. 일부만 바꾸는 다음 말은 여기에 덮어쓴다
let myInterests = null

const EXAMPLES = [
  '다음 주 토요일 부산에서 바다 보며 걸을 사람',
  '이번 주말 서울에서 고궁 산책하고 사진 찍을 분',
]
const TOP = 5

function say(msg) {
  messages.value.push({ id: ++seq, from: 'bot', ...msg })
  nextTick(() => log.value?.scrollTo({ top: log.value.scrollHeight, behavior: 'smooth' }))
}

async function toggle() {
  open.value = !open.value
  if (!open.value) return
  if (!messages.value.length) {
    say({ text: '안녕하세요! 어디로, 언제, 무엇을 하고 싶은지 편하게 적어 주세요. 맞는 동행을 찾아 드릴게요.' })
  }
  await nextTick()
  field.value?.focus()
}
function close() {
  open.value = false
  launcher.value?.focus()
}

/** 현지 시각 문자열에서 "12월 29일" 만 뽑는다. 끝이 자정이면 그 전날까지다. */
function dayLabel(iso, isEnd) {
  const d = new Date(`${iso.slice(0, 10)}T00:00:00Z`)
  if (isEnd && iso.slice(11, 16) === '00:00') d.setUTCDate(d.getUTCDate() - 1)
  return `${d.getUTCMonth() + 1}월 ${d.getUTCDate()}일`
}
function understood(c) {
  const country = COUNTRIES.find((x) => x.code === c.destinations[0].countryCode)
  const from = dayLabel(c.availableWindows[0].start, false)
  const to = dayLabel(c.availableWindows[c.availableWindows.length - 1].end, true)
  const parts = [country?.label || c.destinations[0].countryCode, from === to ? from : `${from} ~ ${to}`]
  if (c.hardConstraints.maxBudgetKrw != null) parts.push(`예산 ${c.hardConstraints.maxBudgetKrw.toLocaleString()}원 이하`)
  return parts.join(' · ')
}

function complete(c) {
  return c.destinations.length > 0 && c.availableWindows.length > 0
}

/** 이번 말에서 뽑힌 칸(fieldSources)만 앞 조건에 덮어쓴다. 바뀐 칸이 없으면 null */
function applyChange(prev, res) {
  const fields = new Set((res.fieldSources || []).map((f) => f.field))
  const c = res.criteria
  const next = structuredClone(prev)
  let changed = false
  const take = (field, fn) => {
    if (fields.has(field)) {
      fn()
      changed = true
    }
  }
  take('destinations', () => (next.destinations = c.destinations))
  take('dates', () => (next.availableWindows = c.availableWindows))
  take('declaredPurpose', () => (next.declaredPurpose = c.declaredPurpose))
  take('budget', () => {
    next.hardConstraints.maxBudgetKrw = c.hardConstraints.maxBudgetKrw
    next.softPreferences.preferredBudget = c.softPreferences.preferredBudget
  })
  for (const f of fields) {
    const [group, key] = f.split('.')
    if (group === 'hard' && key in c.hardConstraints) take(f, () => (next.hardConstraints[key] = c.hardConstraints[key]))
    if (group === 'soft' && key in c.softPreferences) take(f, () => (next.softPreferences[key] = c.softPreferences[key]))
  }
  return changed && complete(next) ? next : null
}

async function interests() {
  if (myInterests) return myInterests
  try {
    myInterests = (await memberApi.me()).travelProfile?.interests || []
  } catch {
    myInterests = []
  }
  return myInterests
}

async function send(text = input.value) {
  const typed = text.trim()
  if (!typed || busy.value) return
  input.value = ''
  messages.value.push({ id: ++seq, from: 'me', text: typed })
  const query = pending ? `${pending} ${typed}` : typed
  busy.value = true
  await nextTick()
  log.value?.scrollTo({ top: log.value.scrollHeight })
  try {
    const res = await matchAiApi.criteria(query)
    let c = res.criteria
    if (!pending && last && !complete(c)) {
      // 여행지·날짜를 다 말하지 않았으면 앞에서 찾은 조건을 바꾸는 말로 본다
      const next = applyChange(last, res)
      if (!next) {
        const ask = (res.questions || []).find((q) => !/^(어디로|언제) 가시나요/.test(q))
        say({ text: ask || '무엇을 바꿀지 잘 모르겠어요. 예) 날짜는 다음 주 토요일로, 부산 말고 강릉으로' })
        return
      }
      c = next
    }
    const missing = []
    if (!c.destinations.length) missing.push('어디로 가는지')
    if (!c.availableWindows.length) missing.push('언제 가는지')
    if (missing.length) {
      pending = query
      say({ text: `${missing.join(', ')} 알려 주시면 바로 찾아볼게요. 예) ${missing.length === 2 ? '다음 주 토요일 부산' : !c.destinations.length ? '부산' : '다음 주 토요일'}` })
      return
    }
    pending = ''
    last = c
    const mine = c.softPreferences.preferredInterests.length ? c.softPreferences.preferredInterests : await interests()
    const run = await matchApi.run({
      runId: res.runId,
      criteria: { ...c, softPreferences: { ...c.softPreferences, preferredInterests: mine }, unresolvedFields: [], confirmed: true },
    })
    const head = `${understood(c)} 조건으로 찾아봤어요.`
    if (!run.results.length) {
      say({
        text: run.candidateCount
          ? `${head} 모집 중인 글 ${run.candidateCount}개가 있지만 기간·예산 같은 조건에 맞는 글이 없어요. 날짜를 넓혀서 다시 적어 보세요.`
          : `${head} 그 여행지에서 모집 중인 글이 아직 없어요. 다른 여행지나 날짜로 다시 적어 보세요.`,
        link: { to: { name: 'mates' }, label: '모집글 둘러보기' },
      })
      return
    }
    say({
      text: `${head} 잘 맞는 순서로 ${Math.min(run.results.length, TOP)}개를 골랐어요. 눌러서 자세히 보고 합류할지 정해 보세요.`,
      results: run.results.slice(0, TOP),
      link: run.results.length > TOP ? { to: { name: 'match' }, label: `조건으로 찾기에서 ${run.results.length}개 모두 보기` } : null,
    })
  } catch (e) {
    if (e.code === 'LLM_UNAVAILABLE') {
      say({ text: '지금은 문장을 알아듣지 못해요. 조건을 직접 골라서 찾아 주세요.', link: { to: { name: 'match' }, label: '조건으로 찾기' } })
    } else if (e.code === 'TRAVEL_PROFILE_REQUIRED') {
      pending = query
      say({ text: '나의 여행 성향을 먼저 저장해야 동행을 찾을 수 있어요.', link: { to: { name: 'mypage', query: { setup: '1' } }, label: '여행 성향 입력하기' } })
    } else {
      say({ text: `${e.message || '찾는 중에 문제가 생겼어요.'} 조건을 직접 골라서 찾을 수도 있어요.`, link: { to: { name: 'match' }, label: '조건으로 찾기' } })
    }
  } finally {
    busy.value = false
    nextTick(() => field.value?.focus())
  }
}

const score = (r) => (r.scoreFinal == null ? null : Math.round(r.scoreFinal * 100))
function openPost(r) {
  opened.value = r
  matchResultApi.click(r.resultId).catch(() => {})
}

// 다른 화면으로 가면 대화창을 접는다. 대화 내용은 남는다
watch(() => route.path, () => { open.value = false; opened.value = null })

// 팝업이 떠 있을 때의 Esc 는 팝업이 받는다
const onKey = (e) => e.key === 'Escape' && open.value && !opened.value && close()
onMounted(() => document.addEventListener('keydown', onKey))
onBeforeUnmount(() => document.removeEventListener('keydown', onKey))
</script>

<template>
  <div class="buddy-layer" :class="{ open }">
    <div class="walker">
      <button ref="launcher" type="button" class="launcher" :aria-expanded="open" aria-controls="chat-buddy-panel" @click="toggle">
        <span v-if="!open" class="bubble">동행 찾아 줄까요?</span>
        <span class="flip"><SuitcaseBuddy class="figure" :happy="open" /></span>
        <span class="visually-hidden">{{ open ? '동행 찾기 챗봇 닫기' : '동행 찾기 챗봇 열기' }}</span>
      </button>
    </div>

    <section v-if="open" id="chat-buddy-panel" class="panel" role="dialog" aria-label="동행 찾기 챗봇">
      <header class="head">
        <SuitcaseBuddy class="face" happy />
        <div class="min-w-0">
          <div class="title">동행 찾기 도우미</div>
          <div class="sub">문장으로 적으면 맞는 모집글을 찾아 드려요</div>
        </div>
        <button type="button" class="btn-close ms-auto" aria-label="닫기" @click="close"></button>
      </header>

      <div v-if="!auth.isLogin" class="guest">
        <p>동행 찾기는 로그인한 뒤에 쓸 수 있어요.</p>
        <RouterLink class="btn btn-coral" :to="{ name: 'login', query: { next: route.fullPath } }">로그인하기</RouterLink>
        <RouterLink class="d-block small mt-2" :to="{ name: 'join' }">아직 회원이 아니라면 가입하기</RouterLink>
      </div>

      <template v-else>
        <div ref="log" class="log" aria-live="polite">
          <div v-for="m in messages" :key="m.id" class="msg" :class="m.from">
            <p class="text">{{ m.text }}</p>
            <ul v-if="m.results" class="cards list-unstyled">
              <li v-for="r in m.results" :key="r.resultId">
                <button type="button" class="card-btn" @click="openPost(r)">
                  <span class="thumb"><PostCover :url="r.coverImageUrl" :category="r.category" /></span>
                  <span class="info">
                    <span class="name">{{ r.title }}</span>
                    <span class="line"><i class="bi bi-geo-alt" aria-hidden="true"></i> {{ r.matchedItems[0]?.placeName }}<template v-if="r.matchedItems.length > 1"> 외 {{ r.matchedItems.length - 1 }}곳</template></span>
                    <span v-if="r.matchedItems[0]" class="line">{{ formatRange(r.matchedItems[0].startAt, r.matchedItems[0].endAt) }}</span>
                    <span class="line">{{ r.host.nickname }} · 함께 {{ formatMinutes(r.matchedMinutes) }}<template v-if="r.estimatedCostKrw != null"> · {{ r.estimatedCostKrw.toLocaleString() }}원</template></span>
                  </span>
                  <span v-if="score(r) != null" class="score">{{ score(r) }}점</span>
                  <i v-else class="bi bi-chevron-right go" aria-hidden="true"></i>
                </button>
              </li>
            </ul>
            <RouterLink v-if="m.link" class="more" :to="m.link.to">{{ m.link.label }} <i class="bi bi-arrow-right" aria-hidden="true"></i></RouterLink>
          </div>
          <div v-if="busy" class="msg bot"><p class="text typing" aria-label="찾는 중"><span></span><span></span><span></span></p></div>
        </div>

        <div v-if="messages.length < 2" class="examples">
          <button v-for="x in EXAMPLES" :key="x" type="button" :disabled="busy" @click="send(x)">{{ x }}</button>
        </div>

        <form class="composer" @submit.prevent="send()">
          <label class="visually-hidden" for="chat-buddy-input">찾는 동행</label>
          <input id="chat-buddy-input" ref="field" v-model="input" type="text" maxlength="300" autocomplete="off"
            placeholder="예) 다음 주말 부산에서 맛집 갈 사람" :disabled="busy" />
          <button type="submit" class="btn btn-coral" :disabled="busy || !input.trim()" aria-label="보내기"><i class="bi bi-send-fill" aria-hidden="true"></i></button>
        </form>
      </template>
    </section>

    <!-- 이 층은 pointer-events: none 이라, 팝업을 안에 두면 클릭과 스크롤이 뒤 화면으로 빠진다. body 로 옮겨 그린다. -->
    <Teleport to="body">
      <MatePostPopup v-if="opened" :post-id="opened.postId" :match-result-id="opened.resultId" @close="opened = null" />
    </Teleport>
  </div>
</template>

<style scoped>
/* 본문을 가리지 않게 층 자체는 클릭을 받지 않는다. 캐릭터와 대화창만 받는다. 모달(1050)보다 아래다. */
.buddy-layer { position: fixed; inset: auto 0 0 0; height: 0; z-index: 1040; pointer-events: none; }
.walker { position: absolute; bottom: 10px; left: 0; width: 84px; animation: stroll 36s linear infinite; }
.launcher { position: relative; display: block; width: 84px; padding: 0; border: 0; background: none; pointer-events: auto; cursor: pointer; }
.launcher:focus-visible { outline: 3px solid var(--mm-coral); outline-offset: 4px; border-radius: 18px; }
.flip { display: block; animation: turn 36s steps(1) infinite; }
.figure { display: block; width: 100%; animation: hop .5s ease-in-out infinite alternate; transform-origin: bottom center; filter: drop-shadow(0 4px 8px #1f2a4426); }
.bubble {
  position: absolute; bottom: 100%; left: 50%; transform: translateX(-50%); margin-bottom: 2px; padding: 6px 11px; white-space: nowrap;
  background: var(--mm-ink); color: #fff; font-size: 13px; font-weight: 650; border-radius: 13px; box-shadow: 0 4px 12px #1f2a4426;
}
.bubble::after { content: ''; position: absolute; top: 100%; left: 50%; margin-left: -5px; border: 5px solid transparent; border-top-color: var(--mm-ink); }
.walker:hover, .walker:hover .flip, .walker:focus-within, .walker:focus-within .flip { animation-play-state: paused; }
.walker:hover .figure { animation-duration: .22s; }

/* 대화창이 열리면 오른쪽 아래에 멈춰 선다 */
.open .walker { animation: none; left: auto; right: 18px; }
.open .flip, .open .figure { animation: none; }

/* 오른쪽 끝에서 출발해 왼쪽으로 갔다가 돌아온다 */
@keyframes stroll { 0%, 100% { transform: translateX(calc(100vw - 96px)); } 50% { transform: translateX(12px); } }
@keyframes turn { 0% { transform: scaleX(-1); } 50% { transform: scaleX(1); } }
@keyframes hop { from { transform: translateY(0) rotate(-3deg); } to { transform: translateY(-5px) rotate(3deg); } }

.panel {
  position: absolute; right: 18px; bottom: 104px; width: min(400px, calc(100vw - 24px)); height: min(580px, calc(100dvh - var(--mm-nav-h) - 124px));
  display: flex; flex-direction: column; overflow: hidden; pointer-events: auto;
  background: #fff; border: 1px solid var(--mm-line); border-radius: var(--mm-r-lg); box-shadow: 0 18px 48px #1f2a4433;
  animation: pop .18s ease-out;
}
@keyframes pop { from { opacity: 0; transform: translateY(10px) scale(.98); } }
.head { display: flex; align-items: center; gap: 10px; padding: 12px 14px; background: var(--mm-paper); border-bottom: 1px solid var(--mm-line); }
.face { width: 40px; flex: none; }
.title { font-weight: 750; color: var(--mm-ink); letter-spacing: -.02em; }
.sub { font-size: 12.5px; color: var(--mm-muted); }
.guest { margin: auto; padding: 24px; text-align: center; color: var(--mm-text); }

.log { flex: 1; overflow-y: auto; padding: 14px; display: flex; flex-direction: column; gap: 10px; background: var(--mm-surface); }
.msg { max-width: 92%; }
.msg.me { align-self: flex-end; }
.text { margin: 0; padding: 9px 13px; font-size: 14.5px; line-height: 1.55; border-radius: 16px; overflow-wrap: anywhere; white-space: pre-line; }
.bot .text { background: #fff; color: var(--mm-text); border: 1px solid var(--mm-line); border-top-left-radius: 5px; }
.me .text { background: var(--mm-ink); color: #fff; border-top-right-radius: 5px; }
.typing { display: inline-flex; gap: 4px; padding: 13px; }
.typing span { width: 7px; height: 7px; border-radius: 50%; background: var(--mm-placeholder); animation: blink 1s infinite; }
.typing span:nth-child(2) { animation-delay: .15s; }
.typing span:nth-child(3) { animation-delay: .3s; }
@keyframes blink { 50% { opacity: .3; transform: translateY(-2px); } }

.cards { margin: 8px 0 0; display: grid; gap: 7px; }
.card-btn {
  display: flex; align-items: center; gap: 10px; width: 100%; padding: 8px; text-align: left;
  background: #fff; border: 1px solid var(--mm-line); border-radius: var(--mm-r-md); cursor: pointer; transition: border-color .12s, box-shadow .12s;
}
.card-btn:hover, .card-btn:focus-visible { border-color: var(--mm-coral); box-shadow: 0 4px 14px #1f2a4414; outline: none; }
.thumb { flex: none; width: 62px; height: 62px; border-radius: 10px; overflow: hidden; }
.thumb :deep(.placeholder-cover span) { display: none; }
.thumb :deep(.placeholder-cover i) { font-size: 1.4rem; }
.info { flex: 1; min-width: 0; display: grid; gap: 1px; }
.name { font-weight: 700; color: var(--mm-ink); font-size: 14.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.line { font-size: 12.5px; color: var(--mm-muted); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.score { flex: none; padding: 3px 8px; font-size: 12.5px; font-weight: 750; color: var(--mm-coral-dark); background: var(--mm-coral-tint); border-radius: var(--mm-r-pill); }
.go { flex: none; color: var(--mm-placeholder); }
.more { display: inline-block; margin-top: 8px; font-size: 13.5px; font-weight: 650; color: var(--mm-coral-dark); text-decoration: none; }
.more:hover { text-decoration: underline; }

.examples { display: flex; flex-wrap: wrap; gap: 6px; padding: 0 14px 10px; background: var(--mm-surface); }
.examples button { padding: 6px 11px; font-size: 12.5px; color: var(--mm-ink); background: #fff; border: 1px solid var(--mm-line-strong); border-radius: var(--mm-r-pill); cursor: pointer; text-align: left; }
.examples button:hover:enabled { border-color: var(--mm-coral); }
.composer { display: flex; gap: 8px; padding: 10px 12px; border-top: 1px solid var(--mm-line); background: #fff; }
.composer input { flex: 1; min-width: 0; padding: 9px 13px; font-size: 14.5px; border: 1px solid var(--mm-line-strong); border-radius: var(--mm-r-pill); }
.composer input:focus { outline: none; border-color: var(--mm-coral); box-shadow: 0 0 0 3px var(--mm-coral-tint); }
.composer .btn { flex: none; width: 42px; height: 42px; padding: 0; border-radius: 50%; }

@media (max-width: 575px) {
  .walker, .launcher { width: 66px; }
  @keyframes stroll { 0%, 100% { transform: translateX(calc(100vw - 74px)); } 50% { transform: translateX(8px); } }
  .open .walker { display: none; }
  .panel { right: 12px; bottom: 12px; height: min(560px, calc(100dvh - var(--mm-nav-h) - 24px)); }
}
@media (prefers-reduced-motion: reduce) {
  .walker { animation: none; left: auto; right: 18px; }
  .flip, .figure, .panel, .typing span { animation: none; }
}
</style>
