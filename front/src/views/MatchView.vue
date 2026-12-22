<script>
// 추천 결과에서 여행자 프로필(S12)을 보고 돌아오면 조건과 결과를 되살린다. 다른 화면으로 떠나면 버린다.
let kept = null
const KEEP_MS = 10 * 60 * 1000
</script>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import MemberChip from '@/components/MemberChip.vue'
import MatePostPopup from '@/components/mate/MatePostPopup.vue'
import { matchResultApi } from '@/api/mate'
import { imageUrl } from '@/api/http'
import { matchApi, memberApi } from '@/api'
import { COUNTRIES, GENDERS, INTERESTS, REASONS } from '@/utils/codes'
import { formatMinutes, formatRange, zoneCity, zonedMidnight } from '@/utils/format'

/** 동행 찾기 (S02, S03): 조건을 확인하고 검색하면 취향이 가까운 모집글부터 보여 준다 (E2). */
const form = reactive({
  countryCode: 'JP',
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
if (restored) {
  Object.assign(form, kept.form)
  result.value = kept.result
}
kept = null
onBeforeRouteLeave((to) => {
  kept = to.name === 'member-profile' && result.value ? { at: Date.now(), form: JSON.parse(JSON.stringify(form)), result: result.value } : null
})

const today = new Date().toISOString().slice(0, 10)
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
  sending.value = true
  try {
    result.value = await matchApi.run({
      criteria: {
        destinations: [{ countryCode: country.code }],
        availableWindows: [{
          start: zonedMidnight(form.from, country.timeZone),
          end: zonedMidnight(form.to, country.timeZone, 1),
          timeZone: country.timeZone,
        }],
        hardConstraints: {
          maxBudgetKrw: form.maxBudgetKrw === '' ? null : Number(form.maxBudgetKrw),
          allowedPartnerGenders: form.genders,
        },
        softPreferences: { preferredInterests: form.interests },
        unresolvedFields: [],
        confirmed: true,
      },
    })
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
      </p>

      <div v-if="!result.results.length" class="mm-empty">
        <i class="bi bi-binoculars" aria-hidden="true"></i>
        <p v-if="!result.candidateCount">이 여행지에서 모집 중인 글이 아직 없어요.</p>
        <p v-else>조건에 맞는 모집글이 없어요. {{ rejected }}개가 기간·예산·성별 같은 조건에서 빠졌어요.<br />기간을 넓히거나 선택 조건을 풀어 보세요.</p>
      </div>

      <ol v-else class="list-unstyled m-0">
        <li v-for="r in result.results" :key="r.resultId" class="mm-card mb-3 overflow-hidden">
          <img v-if="r.coverImageUrl" :src="imageUrl(r.coverImageUrl)" alt="" class="cover" loading="lazy" />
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

            <div v-if="score(r) == null" class="small text-secondary">서로 비교할 정보가 모자라 점수를 내지 못했어요. 예산이나 바라는 관심사를 넣으면 점수가 나와요.</div>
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
.cover { display: block; width: 100%; aspect-ratio: 16 / 7; object-fit: cover; background: var(--mm-surface); }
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
</style>
