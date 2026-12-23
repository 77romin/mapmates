<script>
// 추천 결과에서 여행자 프로필(S12)을 보고 돌아오면 조건과 결과를 되살린다. 다른 화면으로 떠나면 버린다.
let kept = null
const KEEP_MS = 10 * 60 * 1000
</script>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import MemberChip from '@/components/MemberChip.vue'
import MatePostPopup from '@/components/mate/MatePostPopup.vue'
import { matchAiApi, matchResultApi } from '@/api/mate'
import PostCover from '@/components/mate/PostCover.vue'
import { todayLocal } from '@/utils/trip'
import { matchApi, memberApi } from '@/api'
import { COUNTRIES, GENDERS, INTERESTS, REASONS } from '@/utils/codes'
import { formatMinutes, formatRange, zoneCity, zonedMidnight } from '@/utils/format'

/** 동행 찾기 (S02, S03): 조건을 확인하고 검색하면 취향이 가까운 모집글부터 보여 준다 (E2). */
const form = reactive({
  countryCode: 'KR',
  from: '',
  to: '',
  maxBudgetKrw: '',
  genders: [],
  interests: [],
})
const error = ref('')
const needsProfile = ref(false)
const sending = ref(false)
const result = ref(null) // 마지막 검색 결과

const restored = !!kept && Date.now() - kept.at < KEEP_MS
const restoring = restored ? kept : null
if (restored) {
  Object.assign(form, kept.form)
  result.value = kept.result
}
kept = null

// ---- 말로 찾기 (E1) ----
const queryText = ref('')
const extracting = ref(false)
const extractError = ref('')
const extracted = ref(null) // 문장에서 뽑은 조건. 폼에 채우고, 폼에 없는 조건(도시·목적 등)은 검색할 때 그대로 보낸다
const FIELD_LABELS = {
  destinations: '여행지', dates: '날짜', declaredPurpose: '동행 목적', budget: '예산', 'hard.minSharedMinutes': '최소 동행 시간',
  'hard.allowedPartnerGenders': '동행 성별', 'hard.allowedPartnerPurposes': '상대 목적', 'hard.requiredPartnerInterests': '꼭 맞아야 할 관심사',
  'soft.preferredPace': '바라는 여행 속도', 'soft.preferredInterests': '바라는 관심사', 'soft.preferredStartTime': '바라는 시작 시간',
}
const fieldLabel = (f) => FIELD_LABELS[f] || f

/** 현지 시각 "2026-12-28T00:00:00+09:00" 의 날짜. 끝 시각이 자정이면 그 전날까지다. */
function localDate(iso, isEnd) {
  const day = iso.slice(0, 10)
  if (!isEnd || !iso.slice(11, 16).startsWith('00:00')) return day
  const d = new Date(`${day}T00:00:00Z`)
  d.setUTCDate(d.getUTCDate() - 1)
  return d.toISOString().slice(0, 10)
}

async function extract() {
  extractError.value = ''
  if (!queryText.value.trim()) {
    extractError.value = '찾는 동행을 문장으로 적어 주세요'
    return
  }
  extracting.value = true
  // 앞 문장에서 채운 값과 숨은 조건·runId 를 먼저 버린다. 새 문장에 없는 조건이 남지 않게 한다
  clearExtracted()
  try {
    const res = await matchAiApi.criteria(queryText.value.trim())
    extracted.value = res
    const c = res.criteria
    const country = c.destinations[0]?.countryCode
    if (country && COUNTRIES.some((x) => x.code === country)) fillFromAi('countryCode', country)
    if (c.availableWindows.length) {
      fillFromAi('from', localDate(c.availableWindows[0].start, false))
      fillFromAi('to', localDate(c.availableWindows[c.availableWindows.length - 1].end, true))
    }
    if (c.hardConstraints.maxBudgetKrw != null) fillFromAi('maxBudgetKrw', c.hardConstraints.maxBudgetKrw)
    if (c.hardConstraints.allowedPartnerGenders.length) fillFromAi('genders', [...c.hardConstraints.allowedPartnerGenders])
    if (c.softPreferences.preferredInterests.length) fillFromAi('interests', [...c.softPreferences.preferredInterests])
  } catch (e) {
    extractError.value = e.code === 'LLM_UNAVAILABLE' ? '말로 찾기를 지금 못 써요. 아래에서 조건을 직접 골라 주세요.' : e.message
  } finally {
    extracting.value = false
  }
}

// 말로 찾기가 폼에 채운 칸: 칸 이름 → { before: 채우기 전 값, ai: 채운 값 }
let aiFilled = {}
const same = (a, b) => JSON.stringify(a) === JSON.stringify(b)
function fillFromAi(key, value) {
  if (!(key in aiFilled)) aiFilled[key] = { before: JSON.parse(JSON.stringify(form[key])) }
  aiFilled[key].ai = value
  form[key] = value
}

/**
 * 말로 찾은 조건을 버린다. 숨은 조건(도시·목적 등)과 runId 는 다음 검색부터 빠진다.
 * 폼에 채운 칸은 채우기 전 값으로 돌린다. 그 뒤에 사용자가 직접 고친 칸은 그대로 둔다
 */
function clearExtracted() {
  for (const [key, v] of Object.entries(aiFilled)) {
    if (same(form[key], v.ai)) form[key] = v.before
  }
  aiFilled = {}
  extracted.value = null
  extractError.value = ''
}
// 문장을 다 지우면 그 문장에서 뽑은 조건도 같이 버린다
watch(queryText, (text) => {
  if (!text.trim() && extracted.value) clearExtracted()
})

// ---- 추천 이유 설명 (E3) ----
const explanations = ref({}) // resultId → 설명
const explaining = ref(new Set())
const explainingTop = ref(false) // 검색 직후 상위 3개 설명을 기다리는 중. 실패하면 "추천 이유 보기" 버튼으로 바뀐다

// 프로필을 보고 돌아오면 말로 찾기 문장·뽑은 조건·추천 이유도 되살린다
if (restoring) {
  queryText.value = restoring.queryText || ''
  extracted.value = restoring.extracted || null
  aiFilled = restoring.aiFilled || {}
  explanations.value = restoring.explanations || {}
}
onBeforeRouteLeave((to) => {
  kept = to.name === 'member-profile' && result.value
    ? JSON.parse(JSON.stringify({
        at: Date.now(), form, result: result.value,
        queryText: queryText.value, extracted: extracted.value, aiFilled, explanations: explanations.value,
      }))
    : null
})

async function explain(runId, resultIds) {
  const ids = resultIds || []
  if (!resultIds) explainingTop.value = true
  ids.forEach((id) => explaining.value.add(id))
  try {
    const res = await matchAiApi.explain(runId, resultIds)
    const next = { ...explanations.value }
    res.explanations.forEach((e) => { next[e.resultId] = e })
    explanations.value = next
  } catch {
    // 설명이 없어도 근거 배지는 보인다
  } finally {
    if (!resultIds) explainingTop.value = false
    ids.forEach((id) => explaining.value.delete(id))
    explaining.value = new Set(explaining.value)
  }
}
const POINT_ICONS = { MATCH: 'bi-check2', ADJUST: 'bi-chat-dots', UNKNOWN: 'bi-question-circle' }

const today = todayLocal()
const GENDER_CHOICES = GENDERS.filter((g) => g.code !== 'OTHER')

// 선호 관심사는 내 관심사로 채워 둔다. 고치지 않아도 바로 검색할 수 있다.
onMounted(async () => {
  try {
    const me = await memberApi.me()
    needsProfile.value = me.needsTravelProfile
    if (!restored) form.interests = [...(me.travelProfile?.interests || [])]
  } catch {
    // 못 불러와도 검색은 할 수 있다
  }
})

function toggle(list, code) {
  const i = list.indexOf(code)
  if (i >= 0) list.splice(i, 1)
  else list.push(code)
}

async function search() {
  error.value = ''
  if (!form.from || !form.to) {
    error.value = '여행 기간을 골라 주세요'
    return
  }
  if (form.to < form.from) {
    error.value = '끝나는 날이 시작하는 날보다 빨라요'
    return
  }
  const country = COUNTRIES.find((c) => c.code === form.countryCode)
  // 문장에서 뽑은 조건 가운데 폼에 없는 것(도시·목적·꼭 맞아야 할 관심사 등)은 그대로 쓴다. 나라를 바꿨으면 도시는 버린다
  const ex = extracted.value?.criteria
  const places = ex?.destinations.filter((d) => d.countryCode === country.code) || []
  sending.value = true
  explanations.value = {}
  try {
    result.value = await matchApi.run({
      runId: extracted.value?.runId,
      criteria: {
        destinations: places.length ? places : [{ countryCode: country.code }],
        declaredPurpose: ex?.declaredPurpose ?? null,
        availableWindows: [{
          start: zonedMidnight(form.from, country.timeZone),
          end: zonedMidnight(form.to, country.timeZone, 1),
          timeZone: country.timeZone,
        }],
        hardConstraints: {
          maxBudgetKrw: form.maxBudgetKrw === '' ? null : Number(form.maxBudgetKrw),
          allowedPartnerGenders: form.genders,
          minSharedMinutes: ex?.hardConstraints.minSharedMinutes ?? null,
          allowedPartnerPurposes: ex?.hardConstraints.allowedPartnerPurposes || [],
          requiredPartnerInterests: ex?.hardConstraints.requiredPartnerInterests || [],
        },
        softPreferences: {
          preferredInterests: form.interests,
          preferredPace: ex?.softPreferences.preferredPace ?? null,
          preferredBudget: ex?.softPreferences.preferredBudget ?? null,
          preferredStartTime: ex?.softPreferences.preferredStartTime ?? null,
        },
        unresolvedFields: [],
        confirmed: true,
      },
    })
    // 상위 3개는 바로 설명을 부른다. 기다리는 동안에도 결과는 보인다
    if (result.value.results.length) explain(result.value.runId)
  } catch (e) {
    result.value = null
    if (e.code === 'TRAVEL_PROFILE_REQUIRED') needsProfile.value = true
    else error.value = e.message
  } finally {
    sending.value = false
  }
}

/** 근거를 "내 기준"과 "모집자 기준"으로 나눈다. 모르는 항목은 뺀다. */
function reasons(r, direction) {
  return r.evidence.filter((e) => e.direction === direction && REASONS[e.reasonCode]).map((e) => REASONS[e.reasonCode])
}
const score = (r) => (r.scoreFinal == null ? null : Math.round(r.scoreFinal * 100))

/** 점수가 없는 까닭 (S03-1). 한쪽 방향만 점수가 나와도 최종 점수는 없으므로, 어느 쪽 정보가 모자란지 알려 준다. */
function noScoreText(r) {
  const ask = '궁금한 점은 모집글 댓글로 물어보세요.'
  if (r.scoreAb != null && r.scoreBa == null) return `모집자가 바라는 조건을 적게 남겨서 점수를 내지 못했어요. ${ask}`
  if (r.scoreAb == null && r.scoreBa != null) return `내가 넣은 조건이 적어서 점수를 내지 못했어요. 예산이나 바라는 관심사를 넣으면 점수가 나와요. ${ask}`
  return `서로 비교할 정보가 모자라 점수를 내지 못했어요. 예산이나 바라는 관심사를 넣어 보세요. ${ask}`
}
// 추천 모집글 팝업 (S21). 연 것을 클릭으로 기록한다 (E4). 기록이 실패해도 팝업은 연다.
const opened = ref(null)
function openPost(r) {
  opened.value = r
  matchResultApi.click(r.resultId).catch(() => {})
}
const rejected = computed(() => (result.value ? result.value.candidateCount - result.value.eligibleCount : 0))
</script>

<template>
  <div class="mm-page narrow">
    <h1 class="mm-title mb-2">동행 찾기</h1>
    <p class="text-secondary mb-4">여행지와 기간을 알려 주면, 일정이 그 안에 들어가는 모집글을 취향이 가까운 순서로 보여 줘요.</p>

    <div v-if="needsProfile" class="notice mb-4" role="status">
      <i class="bi bi-compass" aria-hidden="true"></i>
      <span>나의 여행 성향을 먼저 저장해야 검색할 수 있어요. <RouterLink :to="{ name: 'mypage', query: { setup: '1' } }">여행 성향 입력하기</RouterLink></span>
    </div>

    <form class="mm-card p-4 mb-3" novalidate @submit.prevent="extract">
      <label class="form-label" for="match-query">말로 찾기 <span class="text-secondary">(선택)</span></label>
      <textarea id="match-query" v-model="queryText" class="form-control mb-2" rows="2" maxlength="500"
        placeholder="예: 다음 주 토요일 교토에서 맛집 같이 돌 여자 동행 구해요. 예산은 10만 원 안으로요."></textarea>
      <div class="d-flex align-items-center gap-3 flex-wrap">
        <button type="submit" class="btn btn-outline-coral btn-sm" :disabled="extracting">{{ extracting ? '조건 읽는 중…' : '조건으로 바꾸기' }}</button>
        <span class="small text-secondary">AI 가 문장을 조건으로 바꿔요. 아래에서 확인하고 고친 뒤 찾아 주세요.</span>
      </div>
      <p v-if="extractError" class="text-danger small mt-2 mb-0" role="alert">{{ extractError }}</p>
      <div v-if="extracted" class="understood mt-3" aria-live="polite">
        <div v-if="extracted.fieldSources.length">
          <div class="small text-secondary mb-1">이렇게 이해했어요</div>
          <ul class="list-unstyled m-0 d-flex flex-wrap gap-2">
            <li v-for="s in extracted.fieldSources" :key="s.field + s.text" class="chip">“{{ s.text }}” → {{ fieldLabel(s.field) }}</li>
          </ul>
        </div>
        <p v-else class="small text-secondary mb-0">문장에서 조건을 찾지 못했어요. 아래에서 골라 주세요.</p>
        <p v-if="extracted.criteria.unresolvedFields.length" class="small text-danger mt-2 mb-0">
          정하지 못한 조건: {{ extracted.criteria.unresolvedFields.map(fieldLabel).join(', ') }}. 아래에서 직접 정해 주세요.
        </p>
        <ul v-if="extracted.questions.length" class="small mt-2 mb-0 ps-3">
          <li v-for="q in extracted.questions" :key="q">{{ q }}</li>
        </ul>
        <div class="d-flex align-items-center gap-2 flex-wrap mt-2">
          <span class="small text-secondary">아래 폼에 없는 조건(도시, 목적 등)도 찾을 때 같이 들어가요. 지우면 AI 가 채운 칸도 처음 값으로 돌아가요.</span>
          <button type="button" class="btn btn-link btn-sm p-0" @click="clearExtracted">말로 찾은 조건 지우기</button>
        </div>
      </div>
    </form>

    <form class="mm-card p-4 mb-4" novalidate @submit.prevent="search">
      <div class="row g-3 mb-3">
        <div class="col-sm-4">
          <label class="form-label" for="match-country">여행지</label>
          <select id="match-country" v-model="form.countryCode" class="form-select">
            <option v-for="c in COUNTRIES" :key="c.code" :value="c.code">{{ c.label }}</option>
          </select>
        </div>
        <div class="col-6 col-sm-4">
          <label class="form-label" for="match-from">시작하는 날</label>
          <input id="match-from" v-model="form.from" type="date" class="form-control" :min="today" />
        </div>
        <div class="col-6 col-sm-4">
          <label class="form-label" for="match-to">끝나는 날</label>
          <input id="match-to" v-model="form.to" type="date" class="form-control" :min="form.from || today" />
        </div>
      </div>

      <fieldset class="mb-3">
        <legend class="form-label fs-6">바라는 관심사 <span class="text-secondary">(선택)</span></legend>
        <div class="d-flex flex-wrap gap-2">
          <button v-for="i in INTERESTS" :key="i.code" type="button" class="btn btn-sm rounded-pill"
            :class="form.interests.includes(i.code) ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="form.interests.includes(i.code)"
            @click="toggle(form.interests, i.code)">{{ i.label }}</button>
        </div>
      </fieldset>

      <div class="row g-3 mb-3">
        <div class="col-sm-6">
          <label class="form-label" for="match-budget">최대 예산 <span class="text-secondary">(선택, 원)</span></label>
          <input id="match-budget" v-model="form.maxBudgetKrw" type="number" class="form-control" min="0" step="1000" placeholder="예: 100000" aria-describedby="match-budget-help" />
          <div id="match-budget-help" class="form-text">정하면 비용을 적지 않은 일정은 빠져요.</div>
        </div>
        <div class="col-sm-6">
          <fieldset>
            <legend class="form-label fs-6">동행 성별 <span class="text-secondary">(선택)</span></legend>
            <div class="d-flex flex-wrap gap-2">
              <button v-for="g in GENDER_CHOICES" :key="g.code" type="button" class="btn btn-sm rounded-pill"
                :class="form.genders.includes(g.code) ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="form.genders.includes(g.code)"
                @click="toggle(form.genders, g.code)">{{ g.label }}</button>
            </div>
            <div class="form-text">고르면 성별을 밝히지 않은 모집자는 빠져요.</div>
          </fieldset>
        </div>
      </div>

      <p v-if="error" class="text-danger small" role="alert">{{ error }}</p>
      <button type="submit" class="btn btn-coral" :disabled="sending">{{ sending ? '찾는 중…' : '이 조건으로 찾기' }}</button>
    </form>

    <section v-if="result" aria-live="polite" aria-labelledby="match-result-title">
      <h2 id="match-result-title" class="mm-title fs-5 mb-1">추천 {{ result.results.length }}건</h2>
      <p class="small text-secondary mb-3">
        모집 중인 글 {{ result.candidateCount }}개 가운데 조건을 통과한 글은 {{ result.eligibleCount }}개예요.
        <span v-if="result.results.length" class="d-block">점수는 취향이 얼마나 가까운지만 보여 줘요. 안전을 보장하지는 않으니 프로필과 댓글로 직접 확인해 주세요.</span>
      </p>

      <div v-if="!result.results.length" class="mm-empty">
        <i class="bi bi-binoculars" aria-hidden="true"></i>
        <p v-if="!result.candidateCount">이 여행지에서 모집 중인 글이 아직 없어요.</p>
        <p v-else>조건에 맞는 모집글이 없어요. {{ rejected }}개가 기간·예산·성별 같은 조건에서 빠졌어요.<br />기간을 넓히거나 선택 조건을 풀어 보세요.</p>
      </div>

      <ol v-else class="list-unstyled m-0">
        <li v-for="r in result.results" :key="r.resultId" class="mm-card mb-3 overflow-hidden">
          <div class="cover"><PostCover :url="r.coverImageUrl" :category="r.category" /></div>
          <div class="p-4">
            <div class="d-flex align-items-start justify-content-between gap-3 mb-3">
              <MemberChip :member="r.host" link />
              <div class="text-end flex-shrink-0">
                <div class="rank">{{ r.rank }}위</div>
                <div v-if="score(r) != null" class="score">취향 일치 {{ score(r) }}점</div>
                <div v-else class="score-none">점수 없음</div>
              </div>
            </div>
            <h3 class="post-title">{{ r.title }}</h3>

            <ul class="schedule">
              <li v-for="it in r.matchedItems" :key="it.planItemId">
                <i class="bi bi-geo-alt" aria-hidden="true"></i>
                <div class="min-w-0">
                  <div class="place">{{ it.placeName }}</div>
                  <div class="when">{{ formatRange(it.startAt, it.endAt) }} · {{ zoneCity(it.timeZone) }} 시각</div>
                </div>
              </li>
            </ul>

            <div class="meta">
              <span>함께하는 시간 {{ formatMinutes(r.matchedMinutes) }}</span>
              <span v-if="r.estimatedCostKrw != null">예상 비용 {{ r.estimatedCostKrw.toLocaleString() }}원</span>
              <span v-else>비용 정보 없음</span>
            </div>
            <p class="pass"><i class="bi bi-check2-circle" aria-hidden="true"></i> {{ r.hardPassText }}</p>

            <div v-if="explanations[r.resultId]" class="explain">
              <p v-if="explanations[r.resultId].summary" class="summary">{{ explanations[r.resultId].summary }}</p>
              <ul class="list-unstyled m-0">
                <li v-for="(p, i) in explanations[r.resultId].points" :key="i" :class="['point', p.kind.toLowerCase()]">
                  <i :class="['bi', POINT_ICONS[p.kind]]" aria-hidden="true"></i>
                  <span><span v-if="p.kind === 'ADJUST'" class="visually-hidden">미리 이야기할 점: </span>{{ p.text }}</span>
                </li>
              </ul>
              <div v-if="explanations[r.resultId].source === 'LLM'" class="ai-note">AI 가 근거를 바탕으로 쓴 설명이에요.</div>
            </div>
            <div v-else-if="r.rank <= 3 && explainingTop" class="small text-secondary mb-2">추천 이유를 쓰는 중이에요…</div>
            <button v-else type="button" class="btn btn-link btn-sm p-0 mb-2" :disabled="explaining.has(r.resultId)"
              @click="explain(result.runId, [r.resultId])">추천 이유 보기</button>

            <div v-if="score(r) == null" class="small text-secondary">{{ noScoreText(r) }}</div>
            <dl v-else class="reasons">
              <div v-if="reasons(r, 'A_TO_B').length">
                <dt>내가 바라는 조건</dt>
                <dd><span v-for="x in reasons(r, 'A_TO_B')" :key="x.label" class="reason" :class="x.kind">
                  <i :class="['bi', x.kind === 'match' ? 'bi-check2' : 'bi-arrow-left-right']" aria-hidden="true"></i>{{ x.label }}</span></dd>
              </div>
              <div v-if="reasons(r, 'B_TO_A').length">
                <dt>모집자가 바라는 조건</dt>
                <dd><span v-for="x in reasons(r, 'B_TO_A')" :key="x.label" class="reason" :class="x.kind">
                  <i :class="['bi', x.kind === 'match' ? 'bi-check2' : 'bi-arrow-left-right']" aria-hidden="true"></i>{{ x.label }}</span></dd>
              </div>
            </dl>
            <div class="text-end mt-3">
              <button type="button" class="btn btn-outline-coral btn-sm" @click="openPost(r)">모집글 보기</button>
            </div>
          </div>
        </li>
      </ol>
    </section>

    <MatePostPopup v-if="opened" :post-id="opened.postId" :match-result-id="opened.resultId" @close="opened = null" />
  </div>
</template>

<style scoped>
.narrow { max-width: 720px; }
.notice { background: var(--mm-coral-tint); color: var(--mm-coral-darker); border-radius: var(--mm-r-md); padding: var(--mm-sp-3) var(--mm-sp-4); font-size: var(--mm-fs-sm); display: flex; gap: var(--mm-sp-2); }
.cover { width: 100%; aspect-ratio: 16 / 7; background: var(--mm-surface); overflow: hidden; }
.rank { font-size: var(--mm-fs-xs); color: var(--mm-muted); }
.score { font-weight: 700; color: var(--mm-coral-dark); }
.score-none { font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.post-title { font-size: var(--mm-fs-md); font-weight: 700; color: var(--mm-ink); margin-bottom: var(--mm-sp-2); }
.schedule { list-style: none; padding: 0; margin: var(--mm-sp-3) 0; display: grid; gap: var(--mm-sp-2); }
.schedule li { display: flex; gap: var(--mm-sp-2); background: var(--mm-surface); border-radius: var(--mm-r-sm); padding: var(--mm-sp-2) var(--mm-sp-3); }
.schedule i { color: var(--mm-route); }
.place { font-weight: 600; color: var(--mm-ink); }
.when { font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.meta { display: flex; flex-wrap: wrap; gap: var(--mm-sp-1) var(--mm-sp-4); font-size: var(--mm-fs-sm); color: var(--mm-text); }
.pass { display: flex; align-items: baseline; gap: var(--mm-sp-2); font-size: var(--mm-fs-sm); color: var(--mm-success-dark); margin: var(--mm-sp-2) 0 var(--mm-sp-3); }
.reasons { display: grid; gap: var(--mm-sp-3); margin: 0; }
.reasons dt { font-size: var(--mm-fs-xs); font-weight: 400; color: var(--mm-muted); margin-bottom: var(--mm-sp-1); }
.reasons dd { margin: 0; display: flex; flex-wrap: wrap; gap: var(--mm-sp-2); }
.reason { display: inline-flex; align-items: center; gap: var(--mm-sp-1); font-size: var(--mm-fs-sm); border-radius: var(--mm-r-pill); padding: 2px var(--mm-sp-3); }
.reason.match { background: var(--mm-success-tint); color: var(--mm-success-dark); }
.reason.diff { background: var(--mm-surface); color: var(--mm-text); }
.understood .chip { background: var(--mm-surface); border-radius: var(--mm-r-pill); padding: 2px var(--mm-sp-3); font-size: var(--mm-fs-sm); }
.explain { background: var(--mm-surface); border-radius: var(--mm-r-md); padding: var(--mm-sp-3) var(--mm-sp-4); margin-bottom: var(--mm-sp-3); }
.explain .summary { font-weight: 600; color: var(--mm-ink); margin-bottom: var(--mm-sp-2); }
.explain .point { display: flex; gap: var(--mm-sp-2); font-size: var(--mm-fs-sm); margin-bottom: var(--mm-sp-1); }
.explain .point.match i { color: var(--mm-success-dark); }
.explain .point.adjust i { color: var(--mm-coral-dark); }
.explain .point.unknown { color: var(--mm-muted); }
.explain .ai-note { font-size: var(--mm-fs-xs); color: var(--mm-muted); margin-top: var(--mm-sp-2); }
</style>
