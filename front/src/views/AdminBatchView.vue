<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { adminBatchApi } from '@/api/account'
import { useToastStore } from '@/stores/toast'

/** 관리자 배치 관리 (S24): 배치 목록(H3), 실행 이력(H4), 직접 실행(H5). */
const toast = useToastStore()
const SIZE = 20

const jobs = reactive({ items: [], loading: true, error: '' })
const runs = reactive({ jobName: '', page: 1, total: 0, items: [], loading: true, error: '' })
const running = ref('') // 직접 실행을 누른 배치 이름
const pageCount = computed(() => Math.max(1, Math.ceil(runs.total / SIZE)))

const STATUS = { COMPLETED: '완료', FAILED: '실패' }
const TRIGGER = { SCHEDULED: '자동', MANUAL: '직접' }

/** 서버 시각(UTC)을 한국 시각으로: 12월 22일 09:10:05 */
const KST = new Intl.DateTimeFormat('ko-KR', { timeZone: 'Asia/Seoul', month: 'long', day: 'numeric', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false })
function formatKst(utc) {
  return utc ? KST.format(new Date(utc)) : ''
}
function formatDuration(ms) {
  if (ms == null) return ''
  return ms < 1000 ? `${ms}ms` : `${(ms / 1000).toFixed(1)}초`
}

async function loadJobs() {
  jobs.error = ''
  try {
    jobs.items = await adminBatchApi.jobs()
  } catch (e) {
    jobs.error = e.message
  } finally {
    jobs.loading = false
  }
}

async function loadRuns() {
  runs.loading = true
  runs.error = ''
  try {
    const res = await adminBatchApi.executions({ page: runs.page, size: SIZE, ...(runs.jobName ? { jobName: runs.jobName } : {}) })
    runs.items = res.items
    runs.total = res.total
  } catch (e) {
    runs.error = e.message
  } finally {
    runs.loading = false
  }
}

onMounted(() => {
  loadJobs()
  loadRuns()
})

function filter(jobName) {
  runs.jobName = jobName
  runs.page = 1
  loadRuns()
}
function goPage(page) {
  runs.page = page
  loadRuns()
}

async function run(job) {
  running.value = job.name
  try {
    const res = await adminBatchApi.run(job.name)
    if (res.status === 'FAILED') toast.error(`${job.description} 실패: ${res.errorMessage || '이유를 알 수 없어요'}`)
    else toast.ok(`실행했어요 · ${res.summary}`)
  } catch (e) {
    toast.error(e.message)
  } finally {
    running.value = ''
    loadJobs()
    loadRuns()
  }
}
</script>

<template>
  <div class="mm-page">
    <div class="d-flex flex-wrap align-items-baseline gap-3 mb-4">
      <h1 class="mm-title m-0">배치 관리</h1>
      <RouterLink to="/admin/reports" class="small text-secondary">신고 관리로</RouterLink>
    </div>

    <section aria-labelledby="sec-jobs" class="mb-5">
      <h2 id="sec-jobs" class="visually-hidden">배치 목록</h2>
      <div v-if="jobs.loading" aria-busy="true" aria-label="배치 목록을 불러오는 중" class="mm-card p-4"><div class="mm-skel mm-skel-line w-50"></div><div class="mm-skel mm-skel-line"></div></div>
      <div v-else-if="jobs.error" class="mm-empty">
        <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
        <p>{{ jobs.error }}</p>
        <button type="button" class="btn mm-btn-quiet" @click="loadJobs">다시 불러오기</button>
      </div>
      <ul v-else class="list-unstyled m-0 job-grid">
        <li v-for="j in jobs.items" :key="j.name" class="mm-card p-4 d-flex flex-column">
          <div class="d-flex align-items-center gap-2 mb-1">
            <strong class="job-title">{{ j.description }}</strong>
            <span v-if="j.running" class="badge rounded-pill badge-soft">실행 중</span>
          </div>
          <code class="small text-secondary mb-3">{{ j.name }}</code>
          <dl class="facts">
            <div><dt>주기</dt><dd>{{ j.schedule }}</dd></div>
            <div>
              <dt>마지막 실행</dt>
              <dd v-if="j.lastExecution">
                <span :class="j.lastExecution.status === 'FAILED' ? 'text-danger' : ''">{{ STATUS[j.lastExecution.status] }}</span>
                · {{ formatKst(j.lastExecution.startedAt) }}
                <span class="sub">{{ j.lastExecution.status === 'FAILED' ? j.lastExecution.errorMessage : j.lastExecution.summary }}</span>
              </dd>
              <dd v-else class="text-secondary">서버를 켠 뒤 아직 없어요</dd>
            </div>
          </dl>
          <div class="d-flex gap-2 mt-auto">
            <button type="button" class="btn btn-coral btn-sm" :disabled="!!running || j.running" @click="run(j)">
              {{ running === j.name ? '실행 중…' : '지금 실행' }}
            </button>
            <button type="button" class="btn mm-btn-quiet btn-sm" @click="filter(j.name)">이력 보기</button>
          </div>
        </li>
      </ul>
    </section>

    <section aria-labelledby="sec-runs">
      <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
        <h2 id="sec-runs" class="mm-title fs-5 m-0 me-2">실행 이력</h2>
        <button type="button" class="btn btn-sm rounded-pill" :class="!runs.jobName ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="!runs.jobName" @click="filter('')">전체</button>
        <button v-for="j in jobs.items" :key="j.name" type="button" class="btn btn-sm rounded-pill"
          :class="runs.jobName === j.name ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="runs.jobName === j.name" @click="filter(j.name)">{{ j.description }}</button>
        <span class="ms-auto small text-secondary">{{ runs.total }}건</span>
      </div>
      <p class="small text-secondary">이력은 서버 메모리에 최근 200건만 남고, 서버를 다시 켜면 지워져요.</p>

      <div v-if="runs.error" class="mm-empty">
        <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
        <p>{{ runs.error }}</p>
        <button type="button" class="btn mm-btn-quiet" @click="loadRuns">다시 불러오기</button>
      </div>
      <div v-else-if="!runs.loading && !runs.items.length" class="mm-empty">
        <i class="bi bi-clock-history" aria-hidden="true"></i>
        <p>아직 실행한 기록이 없어요.</p>
      </div>
      <div v-else class="table-responsive mm-card">
        <table class="table align-middle mb-0" :aria-busy="runs.loading">
          <thead>
            <tr><th scope="col">#</th><th scope="col">배치</th><th scope="col">방식</th><th scope="col">결과</th><th scope="col">시작</th><th scope="col">걸린 시간</th><th scope="col">내용</th></tr>
          </thead>
          <tbody>
            <tr v-for="r in runs.items" :key="r.executionId">
              <td class="text-secondary">{{ r.executionId }}</td>
              <td>{{ jobs.items.find((j) => j.name === r.jobName)?.description || r.jobName }}</td>
              <td>{{ TRIGGER[r.trigger] }}</td>
              <td><span class="badge rounded-pill" :class="r.status === 'FAILED' ? 'text-bg-danger' : 'badge-ok'">{{ STATUS[r.status] }}</span></td>
              <td class="text-nowrap">{{ formatKst(r.startedAt) }}</td>
              <td>{{ formatDuration(r.durationMs) }}</td>
              <td class="small">{{ r.status === 'FAILED' ? r.errorMessage : r.summary }}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
        <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="runs.page <= 1" @click="goPage(runs.page - 1)">이전</button>
        <span class="small text-secondary">{{ runs.page }} / {{ pageCount }}</span>
        <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="runs.page >= pageCount" @click="goPage(runs.page + 1)">다음</button>
      </nav>
    </section>
  </div>
</template>

<style scoped>
.job-grid { display: grid; gap: var(--mm-sp-3); }
.job-title { color: var(--mm-ink); }
.facts { display: grid; gap: var(--mm-sp-2); margin-bottom: var(--mm-sp-3); }
.facts dt { font-size: var(--mm-fs-xs); font-weight: 400; color: var(--mm-muted); }
.facts dd { margin: 0; font-weight: 600; color: var(--mm-ink); }
.sub { display: block; font-weight: 400; font-size: var(--mm-fs-sm); color: var(--mm-muted); }
@media (min-width: 768px) {
  .job-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
</style>
