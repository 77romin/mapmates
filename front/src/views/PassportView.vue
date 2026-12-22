<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { memberApi } from '@/api'
import { COUNTRIES, gradeLabel } from '@/utils/codes'
import { formatDate } from '@/utils/format'

/** 여행 여권 (S10): 등급·평점·마일리지(F2), 마일리지 이력(F3), 탐험률(F4). 지도 그림은 여행 지도(S11, TravelMapView)가 맡는다. */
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

const countryName = (code) => COUNTRIES.find((c) => c.code === code)?.label || code
/** 2026-12-28 → 2026. 12. 28. */
const stampDate = (date) => (date ? `${date.split('-').map(Number).join('. ')}.` : '')
const percent = (rate) => `${(rate * 100).toFixed(1)}%`
const signed = (amount) => `${amount > 0 ? '+' : ''}${amount.toLocaleString()}`
const ledgerLabel = (row) => (row.eventType === 'EARN' ? '동행 완료 적립' : row.reason || '운영자 정정')
</script>

<template>
  <div class="mm-page narrow">
    <h1 class="mm-title mb-4">여행 여권</h1>

    <div v-if="loading && !passport" aria-busy="true" aria-label="여권을 불러오는 중">
      <div class="mm-card p-4 mb-4"><div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line w-75"></div></div>
    </div>

    <div v-else-if="error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <template v-else-if="passport">
      <section class="mm-card p-4 mb-4" aria-label="등급과 평점">
        <div class="grade">{{ gradeLabel(passport.grade) }}</div>
        <dl class="stats">
          <div><dt>평점</dt><dd>{{ passport.adjustedScore != null ? passport.adjustedScore.toFixed(1) : '–' }}<span v-if="passport.adjustedScore != null" class="unit">점</span></dd></div>
          <div><dt>받은 평가</dt><dd>{{ passport.reviewCount }}<span class="unit">건</span></dd></div>
          <div><dt>마일리지</dt><dd>{{ passport.totalMileage.toLocaleString() }}<span class="unit">miles</span></dd></div>
        </dl>
        <p v-if="passport.adjustedScore == null" class="small text-secondary mb-0">아직 공개된 평가가 없어요. 동행을 완료하고 서로 평가하면 평점이 생겨요.</p>
      </section>

      <section class="mm-card p-4 mb-4" aria-labelledby="sec-explore">
        <div class="d-flex align-items-baseline justify-content-between gap-2 mb-3">
          <h2 id="sec-explore" class="mm-title fs-5 m-0">탐험 기록</h2>
          <RouterLink to="/passport/map" class="small">여행 지도 보기</RouterLink>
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

      <section class="mm-card p-4 mb-4" aria-labelledby="sec-stamps">
        <h2 id="sec-stamps" class="mm-title fs-5 mb-3">스탬프</h2>
        <p v-if="!passport.stamps.length" class="small text-secondary mb-0">동행을 완료하면 다녀온 곳의 스탬프가 찍혀요.</p>
        <ul v-else class="stamps">
          <li v-for="s in passport.stamps" :key="s.applicationId">
            <i class="bi bi-geo-alt-fill" aria-hidden="true"></i>
            <div class="city">{{ s.cityName || '여행지 미정' }}</div>
            <div class="where">{{ s.countryCode ? countryName(s.countryCode) : '' }}</div>
            <div class="where">{{ stampDate(s.date) }}</div>
          </li>
        </ul>
      </section>
    </template>

    <section class="mm-card p-4" aria-labelledby="sec-mileage">
      <h2 id="sec-mileage" class="mm-title fs-5 mb-3">마일리지 이력</h2>
      <div v-if="ledger.loading && !ledger.items.length" aria-busy="true"><div class="mm-skel mm-skel-line w-75"></div></div>
      <p v-else-if="ledger.error" class="small text-danger mb-0" role="alert">{{ ledger.error }} <button type="button" class="btn btn-link btn-sm p-0" @click="loadLedger">다시 불러오기</button></p>
      <p v-else-if="!ledger.items.length" class="small text-secondary mb-0">아직 쌓인 마일리지가 없어요. 동행을 완료하면 100 miles 가 쌓여요.</p>
      <ul v-else class="list-unstyled m-0">
        <li v-for="row in ledger.items" :key="row.ledgerId" class="ledger">
          <div class="min-w-0 me-auto">
            <div class="what">{{ ledgerLabel(row) }}</div>
            <div class="where">{{ formatDate(row.createdAt) }}</div>
          </div>
          <div class="amount" :class="{ minus: row.amount < 0 }">{{ signed(row.amount) }}</div>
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
.narrow { max-width: 720px; }
.grade { font-family: var(--mm-font-display); font-size: var(--mm-fs-xl); font-weight: 700; color: var(--mm-ink); margin-bottom: var(--mm-sp-3); }
.stats { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: var(--mm-sp-3); margin: 0 0 var(--mm-sp-3); }
.stats dt { font-size: var(--mm-fs-xs); font-weight: 400; color: var(--mm-muted); }
.stats dd { margin: 0; font-size: var(--mm-fs-lg); font-weight: 700; color: var(--mm-ink); font-variant-numeric: tabular-nums; }
.unit { font-size: var(--mm-fs-xs); font-weight: 400; color: var(--mm-muted); margin-left: 3px; }
.rate { margin-top: var(--mm-sp-3); }
.rate-head { display: flex; justify-content: space-between; gap: var(--mm-sp-2); font-size: var(--mm-fs-sm); color: var(--mm-text); margin-bottom: var(--mm-sp-1); }
.rate-head span:last-child { color: var(--mm-muted); font-variant-numeric: tabular-nums; }
.bar { height: 8px; background: var(--mm-surface); border-radius: var(--mm-r-pill); overflow: hidden; }
.bar div { height: 100%; min-width: 2px; background: var(--mm-route); border-radius: var(--mm-r-pill); }
.stamps { list-style: none; padding: 0; margin: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(130px, 1fr)); gap: var(--mm-sp-3); }
.stamps li { border: 1px dashed var(--mm-line-strong); border-radius: var(--mm-r-md); padding: var(--mm-sp-3); text-align: center; }
.stamps i { color: var(--mm-coral); }
.city { font-weight: 700; color: var(--mm-ink); }
.where { font-size: var(--mm-fs-xs); color: var(--mm-muted); }
.ledger { display: flex; align-items: center; gap: var(--mm-sp-3); padding: var(--mm-sp-2) 0; border-top: 1px solid var(--mm-line); }
.ledger:first-child { border-top: 0; }
.what { font-weight: 600; color: var(--mm-ink); }
.amount { font-weight: 700; color: var(--mm-success-dark); font-variant-numeric: tabular-nums; }
.amount.minus { color: var(--mm-danger); }
</style>
