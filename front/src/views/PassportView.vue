<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { memberApi } from '@/api'
import { COUNTRIES, gradeLabel } from '@/utils/codes'
import { formatDate } from '@/utils/format'
import StampCeremony from '@/components/passport/StampCeremony.vue'
import TripsModal from '@/components/passport/TripsModal.vue'

/** 여행 여권 (S10): 등급·평점·마일리지(F2), 마일리지 이력(F3), 탐험률(F4). 지도 그림은 여행 지도(S11, TravelMapView)가 맡는다. */
const auth = useAuthStore()
const passport = ref(null)
const atlas = ref(null)
const loading = ref(true)
const error = ref('')

const SIZE = 10
const ledger = reactive({ page: 1, total: 0, items: [], loading: true, error: '' })
const pageCount = computed(() => Math.max(1, Math.ceil(ledger.total / SIZE)))

async function load() {
  loading.value = true
  error.value = ''
  try {
    ;[passport.value, atlas.value] = await Promise.all([memberApi.passport(), memberApi.atlas()])
    showNewStamps()
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
async function loadLedger() {
  ledger.loading = true
  ledger.error = ''
  try {
    const res = await memberApi.mileage({ page: ledger.page, size: SIZE })
    ledger.items = res.items
    ledger.total = res.total
  } catch (e) {
    ledger.error = e.message
  } finally {
    ledger.loading = false
  }
}
onMounted(() => {
  load()
  loadLedger()
})
function goPage(page) {
  ledger.page = page
  loadLedger()
}

const names = typeof Intl.DisplayNames === 'function' && new Intl.DisplayNames(['ko'], { type: 'region' })
const countryName = (code) => COUNTRIES.find((c) => c.code === code)?.label || (names && /^[A-Z]{2}$/.test(code) ? names.of(code) : code)
/** 2026-12-28 → 2026. 12. 28. */
const stampDate = (date) => (date ? `${date.split('-').map(Number).join('. ')}.` : '')
const percent = (rate) => `${(rate * 100).toFixed(1)}%`
const signed = (amount) => `${amount > 0 ? '+' : ''}${amount.toLocaleString()}`
/** 스탬프 연출(StampCeremony)에 넘길 모양 */
const ceremonyStamp = (s) => ({
  applicationId: s.applicationId,
  country: s.countryCode ? countryName(s.countryCode) : '여행 기록',
  city: s.cityName || '여행지 미정',
  date: stampDate(s.date),
  icon: s.countryCode === 'KR' ? 'bi-train-front-fill' : 'bi-airplane-fill',
})
// 새로 생긴 스탬프는 여권이 펼쳐지며 도장이 찍히는 연출로 보여 준다. 본 스탬프는 이 브라우저에 회원별로 기억한다.
const ceremony = ref([])
const memory = ref(null) // 도장을 눌러 연 동행
const seenKey = () => `mm_stamps_seen_${auth.member?.id}`
function showNewStamps() {
  const stamps = passport.value?.stamps || []
  const seen = new Set(JSON.parse(localStorage.getItem(seenKey()) || '[]'))
  const fresh = stamps.filter((s) => !seen.has(s.applicationId))
  localStorage.setItem(seenKey(), JSON.stringify(stamps.map((s) => s.applicationId)))
  if (fresh.length) ceremony.value = fresh.slice().reverse().map(ceremonyStamp) // 오래된 것부터 찍는다
}
const replay = (s) => (ceremony.value = [ceremonyStamp(s)])

const ledgerLabel = (row) => (row.eventType === 'EARN' ? '동행 완료 적립' : row.reason || '운영자 정정')
</script>

<template>
  <div class="mm-page narrow">
    <h1 class="visually-hidden">여행 여권</h1>

    <div v-if="loading && !passport" aria-busy="true" aria-label="여권을 불러오는 중">
      <div class="mm-card p-4 mb-4"><div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line w-75"></div></div>
    </div>

    <div v-else-if="error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <template v-else-if="passport">
      <div class="ticket">
        <section class="cover" aria-label="등급과 평점">
          <div class="owner">{{ auth.member?.nickname || '여행자' }}님의<br />여행 여권</div>
          <div class="grade"><i class="bi bi-compass" aria-hidden="true"></i> {{ gradeLabel(passport.grade) }}</div>
          <dl class="stats">
            <div><dt>평점</dt><dd>{{ passport.adjustedScore != null ? passport.adjustedScore.toFixed(1) : '–' }}<span v-if="passport.adjustedScore != null" class="unit">점</span></dd></div>
            <div><dt>받은 평가</dt><dd>{{ passport.reviewCount }}<span class="unit">건</span></dd></div>
            <div><dt>마일리지</dt><dd>{{ passport.totalMileage.toLocaleString() }}<span class="unit">miles</span></dd></div>
          </dl>
          <p v-if="passport.adjustedScore == null" class="small mb-0 mt-2">동행을 마치고 서로 평가하면 평점이 생겨요.</p>
        </section>

        <section class="explore" aria-labelledby="sec-explore">
          <div class="d-flex align-items-baseline justify-content-between gap-2 mb-3">
            <h2 id="sec-explore" class="mm-title fs-5 m-0">탐험 기록</h2>
            <RouterLink to="/passport/map" class="map-link"><i class="bi bi-globe2"></i> 내 여행지도</RouterLink>
          </div>
          <dl class="stats">
            <div><dt>완료한 동행</dt><dd>{{ passport.stats.completedCount }}<span class="unit">번</span></dd></div>
            <div><dt>다녀온 도시</dt><dd>{{ passport.stats.cityCount }}<span class="unit">곳</span></dd></div>
            <div><dt>다녀온 나라</dt><dd>{{ passport.stats.countryCount }}<span class="unit">개국</span></dd></div>
          </dl>
          <template v-if="atlas">
            <div class="rate">
              <div class="rate-head"><span>세계 탐험률</span><span>{{ atlas.countries.length }} / 195개국 · {{ percent(atlas.worldRate) }}</span></div>
              <div class="bar" role="img" :aria-label="`세계 탐험률 ${percent(atlas.worldRate)}`"><div :style="{ width: percent(atlas.worldRate) }"></div></div>
            </div>
            <div class="rate">
              <div class="rate-head"><span>국내 탐험률</span><span>{{ atlas.krSidos.length }} / 17개 시도 · {{ percent(atlas.krRate) }}</span></div>
              <div class="bar" role="img" :aria-label="`국내 탐험률 ${percent(atlas.krRate)}`"><div :style="{ width: percent(atlas.krRate) }"></div></div>
            </div>
          </template>
        </section>

      </div>

      <section class="collection" aria-labelledby="sec-stamps">
        <h2 id="sec-stamps" class="mm-title fs-5 mb-3">여행 스탬프 <span>{{ passport.stamps.length }}</span></h2>
        <p v-if="!passport.stamps.length" class="empty-stamps small text-secondary mb-0">첫 동행을 마치면 이곳에 여행지 도장이 찍혀요. <RouterLink to="/mates">동행 찾기</RouterLink></p>
        <ul v-else class="stamps">
          <li v-for="s in passport.stamps" :key="s.applicationId">
            <button type="button" class="seal" :aria-label="`${s.cityName || '여행지 미정'} 도장 다시 찍어 보기`" @click="replay(s)">
              <div class="country">{{ s.countryCode ? countryName(s.countryCode) : '여행 기록' }}</div>
              <i class="bi" :class="s.countryCode === 'KR' ? 'bi-train-front-fill' : 'bi-airplane-fill'" aria-hidden="true"></i>
              <div class="city">{{ s.cityName || '여행지 미정' }}</div>
              <div class="date">{{ stampDate(s.date) }}</div>
            </button>
          </li>
        </ul>
      </section>
    </template>

    <StampCeremony v-if="ceremony.length" :stamps="ceremony" :owner="auth.member?.nickname || '여행자'" :photo="auth.member?.profileImageUrl"
      :paused="!!memory" @open="memory = $event" @close="ceremony = []" />
    <TripsModal v-if="memory" :title="`${memory.city} 그날의 동행`" :ids="[memory.applicationId]" @close="memory = null" />

    <section class="history" aria-labelledby="sec-mileage">
      <h2 id="sec-mileage" class="mm-title fs-5 mb-3">마일리지 내역</h2>
      <div v-if="ledger.loading && !ledger.items.length" aria-busy="true"><div class="mm-skel mm-skel-line w-75"></div></div>
      <p v-else-if="ledger.error" class="small text-danger mb-0" role="alert">{{ ledger.error }} <button type="button" class="btn btn-link btn-sm p-0" @click="loadLedger">다시 불러오기</button></p>
      <p v-else-if="!ledger.items.length" class="small text-secondary mb-0">아직 쌓인 마일리지가 없어요. 동행을 완료하면 100마일이 쌓여요.</p>
      <ul v-else class="list-unstyled m-0">
        <li v-for="row in ledger.items" :key="row.ledgerId" class="ledger">
          <div class="min-w-0 me-auto">
            <div class="what">{{ ledgerLabel(row) }}</div>
            <div class="where">{{ formatDate(row.createdAt) }}</div>
          </div>
          <div class="amount" :class="{ minus: row.amount < 0 }">{{ signed(row.amount) }} miles</div>
        </li>
      </ul>
      <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-3" aria-label="쪽 이동">
        <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="ledger.page <= 1" @click="goPage(ledger.page - 1)">이전</button>
        <span class="small text-secondary">{{ ledger.page }} / {{ pageCount }}</span>
        <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="ledger.page >= pageCount" @click="goPage(ledger.page + 1)">다음</button>
      </nav>
    </section>
  </div>
</template>

<style scoped>
.narrow { max-width: 1110px; color: var(--mm-ink); }
.ticket { display: grid; grid-template-columns: 1.22fr 1fr; border-radius: 26px; overflow: hidden; box-shadow: 0 8px 32px #122d4512; }
.cover, .explore { padding: clamp(24px, 3.2vw, 44px); min-width: 0; }
.cover { color: white; display: flex; flex-direction: column; background: linear-gradient(90deg,#061b36cb,transparent 95%),linear-gradient(0deg,#03182bde,transparent 55%),url('/gwangalli-dusk.webp') center 58% / cover; }
.owner { font-size: clamp(36px, 4vw, 54px); font-weight: 850; letter-spacing: -.045em; line-height: 1.09; overflow-wrap: anywhere; }
.grade { margin: 14px 0 36px; font-weight: 600; }
.grade i { color: #ff997d; margin-right: 4px; }
.stats { display: flex; justify-content: space-between; gap: 6px; margin: auto 0 0; }
.cover .stats { border-top: 1px solid #ffffff63; padding-top: 16px; }
.stats dt { font-size: 14px; font-weight: 500; opacity: .86; }
.stats dd { margin: 0; font-size: 26px; font-weight: 750; line-height: 1.35; }
.unit { font-size: 13px; font-weight: 500; margin-left: 3px; }
.explore { background: #f5f8fb; border-left: 2px dashed #bdcbd7; display: flex; flex-direction: column; position: relative; }
.explore::before, .explore::after { content: ''; position: absolute; left: -13px; top: -12px; width: 24px; height: 24px; border-radius: 50%; background: white; }
.explore::after { top: auto; bottom: -12px; }
.map-link { color: white; background: var(--mm-ink); padding: 9px 15px; font-size: 14px; font-weight: 650; border-radius: 24px; text-decoration: none; }
.map-link:hover { background: #375373; }
.rate { margin-top: 24px; }
.rate-head { display: flex; justify-content: space-between; font-size: 14px; font-weight: 600; margin-bottom: 7px; }
.rate-head span:last-child, .where { color: var(--mm-muted); font-size: 13px; font-weight: 400; }
.bar { height: 7px; background: #e0e7ee; border-radius: 8px; overflow: hidden; }
.bar div { height: 100%; background: var(--mm-coral); border-radius: inherit; }
.rate:last-child .bar div { background: #188983; }
.empty-stamps { padding: 28px 20px; background: #f5f8fb; border-radius: 16px; text-align: center; word-break: keep-all; }
.collection, .history { margin: 42px 0; }
h2.mm-title { font: 750 23px/1.4 var(--bs-body-font-family) !important; letter-spacing: -.035em; }
h2 span { color: var(--mm-coral-dark); margin-left: 4px; }
.stamps { display: grid; grid-template-columns: repeat(auto-fill,minmax(158px,1fr)); list-style: none; margin: 0; padding: 22px 8px; gap: 24px 8px; background: radial-gradient(#ced7df70 .8px, transparent 1px) 0 0 / 10px 10px, #fafbfc; border-radius: 20px; }
.stamps li { display: grid; place-items: center; color: #bf4736; }
.seal { appearance: none; background: none; color: inherit; font: inherit; cursor: pointer; width: 136px; min-height: 136px; padding: 13px 9px; display: grid; align-content: center; justify-items: center; border: 4px double; border-radius: 50%; transform: rotate(-7deg); text-align: center; transition: transform .18s; }
.stamps li:nth-child(3n+2) { color: #146d74; }
.stamps li:nth-child(3n) { color: #36568c; }
.stamps li:nth-child(even) .seal { transform: rotate(6deg); border-radius: 22px; min-height: 116px; }
.stamps li .seal:hover { transform: rotate(0); }
.seal:focus-visible { outline: 3px solid var(--mm-coral); outline-offset: 4px; }
.country { font-size: 12px; font-weight: 700; }
.city { font-size: 20px; font-weight: 850; line-height: 1.2; padding: 3px 5px; border-block: 1px solid; overflow-wrap: anywhere; max-width: 112px; }
.date { margin-top: 5px; font-size: 12px; font-weight: 650; }
.ledger { display: flex; align-items: center; gap: 12px; padding: 16px 0; border-top: 1px solid var(--mm-line); }
.ledger::before { content: '✈'; border-radius: 50%; background: #eef4f7; width: 42px; line-height: 42px; text-align: center; transform: rotate(-30deg); }
.what, .amount { font-weight: 700; }
.amount { color: var(--mm-success-dark); white-space: nowrap; }
.amount.minus { color: var(--mm-danger); }
@media(max-width: 800px) {
  .ticket { grid-template-columns: 1fr; }
  .explore { border-left: 0; border-top: 2px dashed #bdcbd7; }
  .explore::after { top: -12px; left: auto; right: -12px; }
  .stats dd { font-size: 22px; }
  .stats dt, .rate-head { font-size: 13px; }
  .stamps { grid-template-columns: repeat(auto-fit,minmax(136px,1fr)); padding-inline: 0; }
  .collection, .history { margin: 30px 0; }
  .map-link { padding: 8px 10px; font-size: 13px; }
}
</style>
