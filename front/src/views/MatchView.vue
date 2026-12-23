<script>
// 추천 결과에서 여행자 프로필(S12)을 보고 돌아오면 조건과 결과를 되살린다. 다른 화면으로 떠나면 버린다.
let kept = null
const KEEP_MS = 10 * 60 * 1000
</script>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import MemberChip from '@/components/MemberChip.vue'
import MoneyInput from '@/components/MoneyInput.vue'
import MatePostPopup from '@/components/mate/MatePostPopup.vue'
import { matchAiApi, matchResultApi } from '@/api/mate'
import PostCover from '@/components/mate/PostCover.vue'
import { todayLocal } from '@/utils/trip'
import { matchApi, memberApi } from '@/api'
import { GENDERS, INTERESTS, REASONS } from '@/utils/codes'
import { useCountries } from '@/utils/countries'
import { formatMinutes, formatRange, zoneCity, zonedMidnight } from '@/utils/format'

/** 동행 찾기 (S02, S03): 조건을 확인하고 검색하면 취향이 가까운 모집글부터 보여 준다 (E2). */
const countries = useCountries()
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
const queryInput = ref(null)
const resultTitle = ref(null)
const examples = [
  { label: '부산 맛집', text: '다음 주 토요일 부산에서 저녁에 회를 같이 먹을 동행을 찾아요. 예산은 5만 원이에요.' },
  { label: '교토 사진 산책', text: '다음 달 첫 주말에 교토에서 천천히 골목을 걸으며 사진 찍을 분을 찾아요.' },
  { label: '제주 카페', text: '이번 주말 제주에서 바다가 보이는 카페에 함께 가고 싶어요. 예산은 3만 원이에요.' },
]
function useExample(text) {
  clearExtracted()
  queryText.value = text
  queryInput.value.focus()
}

const extracting = ref(false)
const extractError = ref('')
const extracted = ref(null) // 문장에서 뽑은 조건. 폼에 채우고, 폼에 없는 조건(도시·목적 등)은 검색할 때 그대로 보낸다
const FIELD_LABELS = {
  destinations: '여행지', dates: '날짜', declaredPurpose: '동행 목적', budget: '예산', 'hard.minSharedMinutes': '최소 동행 시간',
  'hard.allowedPartnerGenders': '동행 성별', 'hard.allowedPartnerPurposes': '상대 목적', 'hard.requiredPartnerInterests': '꼭 맞아야 할 관심사',
  'soft.preferredPace': '바라는 여행 속도', 'soft.preferredInterests': '관심사', 'soft.preferredStartTime': '바라는 시작 시간',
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
  error.value = ''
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
    if (country && countries.value.some((x) => x.code === country)) fillFromAi('countryCode', country)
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
  aiFilled[key].ai = Array.isArray(value) ? [...value] : value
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
    error.value = '종료일이 시작일보다 빨라요'
    return
  }
  const country = countries.value.find((c) => c.code === form.countryCode)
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
    await nextTick()
    resultTitle.value?.focus({ preventScroll: true })
    resultTitle.value?.scrollIntoView({ block: 'start' })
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
  <div class="finder">
    <div v-if="needsProfile" class="notice mb-4" role="status">
      <i class="bi bi-compass" aria-hidden="true"></i>
      <span>나의 여행 성향을 먼저 저장해야 검색할 수 있어요. <RouterLink :to="{ name: 'mypage', query: { setup: '1' } }">여행 성향 입력하기</RouterLink></span>
    </div>

    <form class="natural" novalidate @submit.prevent="extract">
      <div class="hero">
        <h1>어떤 동행을 찾고 있나요?</h1>
        <p>여행 계획을 한 문장으로 적으면 AI가 검색 조건을 채워 드려요.</p>
        <div class="composer">
          <label for="match-query" class="visually-hidden">말로 찾기</label>
          <textarea ref="queryInput" id="match-query" v-model="queryText" rows="2" maxlength="500" :readonly="extracting"
            placeholder="이번 주말 부산에서 바다를 보며 같이 산책할 사람을 찾아요."></textarea>
          <button type="submit" class="btn btn-coral" :disabled="extracting || sending">
            <i class="bi bi-stars" aria-hidden="true"></i> {{ extracting ? '조건 읽는 중…' : '조건으로 바꾸기' }}
          </button>
        </div>
        <div class="examples">
          <span>예시</span>
          <button v-for="example in examples" :key="example.label" type="button" :disabled="extracting || sending"
            @click="useExample(example.text)">{{ example.label }}</button>
        </div>
      </div>
      <p v-if="extractError" class="text-danger small mt-2 mb-0" role="alert">{{ extractError }}</p>
      <div v-if="extracted" class="understood mt-3" aria-live="polite">
        <div v-if="extracted.fieldSources.length">
          <div class="small text-secondary mb-1">AI가 찾은 조건</div>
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
          <span class="small text-secondary">도시와 동행 목적도 검색에 반영돼요. 조건을 지우면 직접 수정한 값은 남고 AI가 채운 값은 이전으로 돌아가요.</span>
          <button type="button" class="btn btn-link btn-sm p-0" @click="clearExtracted">말로 찾은 조건 지우기</button>
        </div>
      </div>
    </form>

    <form class="criteria" novalidate @submit.prevent="search">
      <h2>여행 조건</h2>
      <p class="hint">{{ extracted ? '채워진 조건을 확인하고 원하는 대로 수정하세요.' : '문장을 입력하지 않아도 직접 조건을 골라 찾을 수 있어요.' }}</p>
      <div class="row g-3 mb-3">
        <div class="col-sm-4">
          <label class="form-label" for="match-country">여행지</label>
          <select id="match-country" v-model="form.countryCode" class="form-select">
            <option v-for="c in countries" :key="c.code" :value="c.code">{{ c.label }}</option>
          </select>
        </div>
        <div class="col-6 col-sm-4">
          <label class="form-label" for="match-from">시작일</label>
          <input id="match-from" v-model="form.from" type="date" class="form-control" :min="today" />
        </div>
        <div class="col-6 col-sm-4">
          <label class="form-label" for="match-to">종료일</label>
          <input id="match-to" v-model="form.to" type="date" class="form-control" :min="form.from || today" />
        </div>
      </div>

      <fieldset class="mb-3">
        <legend class="form-label fs-6">관심사 <span class="text-secondary">(선택)</span></legend>
        <div class="d-flex flex-wrap gap-2">
          <button v-for="i in INTERESTS" :key="i.code" type="button" class="btn btn-sm rounded-pill"
            :class="form.interests.includes(i.code) ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="form.interests.includes(i.code)"
            @click="toggle(form.interests, i.code)">{{ i.label }}</button>
        </div>
      </fieldset>

      <div class="row g-3 mb-3">
        <div class="col-sm-6">
          <label class="form-label" for="match-budget">최대 예산 <span class="text-secondary">(선택, 원)</span></label>
          <MoneyInput id="match-budget" v-model="form.maxBudgetKrw" class="form-control" placeholder="예: 100,000" aria-describedby="match-budget-help" />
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
      <button type="submit" class="btn search" :disabled="sending || extracting"><i class="bi bi-search" aria-hidden="true"></i> {{ sending ? '찾는 중…' : '이 조건으로 찾기' }}</button>
    </form>

    <section v-if="result" aria-live="polite" aria-labelledby="match-result-title">
      <h2 ref="resultTitle" tabindex="-1" id="match-result-title">추천 동행 <span>{{ result.results.length }}개</span></h2>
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
        <li v-for="r in result.results" :key="r.resultId" class="recommendation">
          <div class="cover"><PostCover :url="r.coverImageUrl" :category="r.category" /><span class="rank">{{ r.rank }}위</span></div>
          <div class="description">
            <div class="d-flex align-items-start justify-content-between gap-3 mb-3">
              <MemberChip :member="r.host" link />
              <div class="text-end flex-shrink-0">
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
              <div v-if="explanations[r.resultId].source === 'LLM'" class="ai-note">AI가 근거를 바탕으로 쓴 설명이에요.</div>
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

.notice { background: var(--mm-coral-tint); color: var(--mm-coral-darker); border-radius: var(--mm-r-md); padding: var(--mm-sp-3) var(--mm-sp-4); font-size: var(--mm-fs-sm); display: flex; gap: var(--mm-sp-2); }

.score { font-weight: 700; color: var(--mm-coral-dark); }
.score-none { font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.post-title { font-size: 24px; font-weight: 750; color: var(--mm-ink); margin-bottom: var(--mm-sp-2); }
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

.explain { background: var(--mm-surface); border-radius: var(--mm-r-md); padding: var(--mm-sp-3) var(--mm-sp-4); margin-bottom: var(--mm-sp-3); }
.explain .summary { font-weight: 600; color: var(--mm-ink); margin-bottom: var(--mm-sp-2); }
.explain .point { display: flex; gap: var(--mm-sp-2); font-size: var(--mm-fs-sm); margin-bottom: var(--mm-sp-1); }
.explain .point.match i { color: var(--mm-success-dark); }
.explain .point.adjust i { color: var(--mm-coral-dark); }
.explain .point.unknown { color: var(--mm-muted); }
.explain .ai-note { font-size: var(--mm-fs-xs); color: var(--mm-muted); margin-top: var(--mm-sp-2); }
.finder { width: min(1200px, 92%); margin: 16px auto 80px; color: var(--mm-ink); letter-spacing: -.025em; word-break: keep-all; overflow-wrap: anywhere; }
.hero {
  padding: 42px 48px 36px; color: white; border-radius: 26px;
  background: linear-gradient(90deg, #06172cdb, #08183170 55%, transparent 88%), #12213a url('/gwangalli-dusk.webp') center 54% / cover;
}
h1, h2 { font-weight: 800; letter-spacing: -.045em; }
h1 { font-size: clamp(32px, 3.3vw, 48px); margin-bottom: 10px; }
.hero p { font-size: 17px; margin: 0 0 22px; }
.composer { max-width: 730px; display: flex; padding: 14px; border-radius: 19px; background: white; align-items: center; gap: 10px; }
.composer:focus-within { box-shadow: 0 0 0 3px var(--mm-coral); }
textarea { flex: 1; min-width: 0; background: transparent; border: none; color: var(--mm-ink); padding: 4px 8px; font-size: 17px; letter-spacing: -.02em; line-height: 1.55; resize: vertical; outline: none; }
textarea::placeholder { color: var(--mm-muted); }
.composer button, .search { padding: 14px 21px; border-radius: 13px; font-weight: 700; }
.composer button i, .search i { margin-right: 5px; }
.examples { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; margin-top: 16px; font-size: 14px; }
.examples span { margin-right: 4px; font-weight: 600; }
.examples button { color: white; background: #0e203a80; padding: 7px 14px; border-radius: 24px; border: 1px solid #ffffff75; }
.examples button:hover { background: white; color: var(--mm-ink); }
.understood { background: var(--mm-route-tint); padding: 20px; border-radius: 16px; }
.understood .chip { border-radius: var(--mm-r-pill); font-size: var(--mm-fs-sm); background: white; padding: 6px 12px; }
.criteria { margin: 34px 0 40px; }
h2 { font-size: clamp(23px, 2.2vw, 30px); margin-bottom: 6px; }
.hint { color: var(--mm-muted); margin-bottom: 22px; }
.criteria .form-label { font-weight: 700; }
.form-label span { font-weight: 450; font-size: 14px; }
.criteria .form-control, .criteria .form-select { min-height: 50px; border-radius: 12px; padding-left: 16px; color: var(--mm-ink); min-width: 0; }
.criteria .row, .criteria > fieldset { padding-bottom: 6px; }
.criteria .rounded-pill { padding: 9px 18px; font-size: 15px; border: none; font-weight: 600; }
.criteria .rounded-pill[aria-pressed=false] { background: var(--mm-surface); color: var(--mm-ink); }
.criteria .rounded-pill[aria-pressed=false]:hover { background: var(--mm-route-tint); }
.search { display: block; margin: 24px auto 0; min-width: 240px; background: var(--mm-ink); color: white; }
.search:hover, .search:focus-visible { background: var(--mm-coral-dark); color: white; }
#match-result-title { scroll-margin-top: calc(var(--mm-nav-h) + 22px); }
#match-result-title span { color: var(--mm-coral-dark); }
.recommendation { display: grid; grid-template-columns: 42% minmax(0,1fr); gap: 4%; border-top: 1px solid var(--mm-line); padding: 30px 0; }
.cover { position: relative; aspect-ratio: 1.45; border-radius: 20px; overflow: hidden; background: var(--mm-surface); align-self: start; }
.cover .post-cover { position: absolute; inset: 0; }
.rank { position: absolute; top: 16px; left: 16px; font-size: 15px; font-weight: 750; background: white; padding: 6px 14px; border-radius: 10px; box-shadow: var(--mm-shadow-1); }
.description .btn-outline-coral { background: var(--mm-coral-dark); color: white; padding: 10px 18px; border-radius: 12px; font-weight: 650; }
.description .btn-outline-coral:hover { background: var(--mm-coral-darker); }
@media (max-width: 990px) {
  .hero { padding: 30px; }
  .criteria .rounded-pill { padding: 8px 14px; }
}
@media (max-width: 720px) {
  .finder { margin-top: 6px; }
  .hero { padding: 24px 18px 20px; border-radius: 20px; background-position: 73% center; }
  h1 { font-size: clamp(22px, 6.8vw, 32px); }
  .hero p { font-size: 15px; margin-bottom: 16px; text-shadow: 0 1px 4px #071932; }
  .composer { display: block; padding: 12px; border-radius: 16px; }
  textarea { width: 100%; display: block; padding: 2px; font-size: 16px; min-height: 74px; resize: none; }
  .composer button { width: 100%; padding: 10px; font-size: 15px; }
  .examples { font-size: 13px; gap: 5px; margin-top: 12px; }
  .examples button { padding: 8px 10px; background: #0e203abd; }
  .examples span { display: none; }
  .criteria { margin-top: 24px; }
  .hint { font-size: 14px; margin-bottom: 16px; }
  .criteria .form-control, .criteria .form-select { padding-inline: 9px; min-height: 46px; }
  .criteria input[type=date] { font-size: 14px; }
  .criteria .rounded-pill { font-size: 14px; padding: 9px 14px; }
  .search { width: 100%; }
  .recommendation { display: block; padding: 20px 0; }
  .cover { aspect-ratio: 1.75; margin-bottom: 18px; }
  .description .btn-outline-coral { width: 100%; }
}
@media (prefers-reduced-motion: no-preference) {
  .examples button, .criteria .rounded-pill { transition: background-color .18s, color .18s; }
  .understood, .recommendation { animation: reveal .24s ease-out; }
  @keyframes reveal { from { opacity: .4; transform: translateY(6px); } }
}
</style>
