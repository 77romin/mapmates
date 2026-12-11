<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import http from '@/api/http'

const jobs = ref([])
const executions = ref([])
const filter = ref('') // '' 이면 전체
const loading = ref(true)
const error = ref('')
const notice = ref('')
const starting = ref('') // 실행 요청 중인 작업 이름

const STATUS = {
  COMPLETED: { label: '성공', cls: 'st-ok' },
  FAILED: { label: '실패', cls: 'st-fail' },
  STARTED: { label: '실행 중', cls: 'st-run' },
  STARTING: { label: '시작 중', cls: 'st-run' },
  STOPPING: { label: '멈추는 중', cls: 'st-run' },
  STOPPED: { label: '멈춤', cls: 'st-fail' },
  ABANDONED: { label: '중단', cls: 'st-fail' },
  UNKNOWN: { label: '알 수 없음', cls: 'st-fail' },
}
const status = (s) => STATUS[s] || { label: s, cls: '' }
const TRIGGER = { SCHEDULE: '자동', MANUAL: '수동' }
const jobLabel = (name) => jobs.value.find((j) => j.name === name)?.title || name

const anyRunning = computed(() => jobs.value.some((j) => j.running) || executions.value.some((e) => ['STARTED', 'STARTING'].includes(e.status)))

async function load() {
  error.value = ''
  try {
    const [j, e] = await Promise.all([
      http.get('/admin/batch/jobs'),
      http.get('/admin/batch/executions', { params: { jobName: filter.value || undefined, size: 30 } }),
    ])
    jobs.value = j
    executions.value = e
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

async function run(job) {
  starting.value = job.name
  notice.value = ''
  try {
    await http.post(`/admin/batch/jobs/${job.name}/run`)
    notice.value = `'${job.title}' 실행을 시작했습니다.`
    job.running = true
    setTimeout(load, 800)
  } catch (e) {
    notice.value = e.message
  } finally {
    starting.value = ''
  }
}

function setFilter(name) {
  filter.value = name
  load()
}

// 실행 중인 작업이 있으면 3초마다 새로 고친다
let timer = null
onMounted(() => {
  load()
  timer = setInterval(() => anyRunning.value && load(), 3000)
})
onBeforeUnmount(() => clearInterval(timer))

const fmt = (t) => (t ? new Date(t).toLocaleString('ko-KR', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit', second: '2-digit' }) : '-')
function duration(e) {
  if (!e.startTime || !e.endTime) return ''
  const ms = new Date(e.endTime) - new Date(e.startTime)
  return ms < 1000 ? '1초 미만' : ms < 60000 ? `${Math.round(ms / 1000)}초` : `${Math.floor(ms / 60000)}분 ${Math.round((ms % 60000) / 1000)}초`
}
const counts = (e) => e.steps.map((s) => `${s.name.replace(/Step$/, '')} 읽음 ${s.readCount} · 처리 ${s.writeCount}`).join(' / ')
</script>

<template>
  <div>
    <div v-if="loading" class="mm-card mm-empty" role="status"><i class="bi bi-hourglass-split"></i>불러오는 중입니다.</div>
    <div v-else-if="error" class="mm-card mm-empty"><i class="bi bi-exclamation-circle"></i>{{ error }}<br /><button class="btn btn-sm btn-outline-coral mt-2" @click="load">다시 시도</button></div>
    <template v-else>
      <div v-if="notice" class="alert alert-light border py-2 small" role="status">{{ notice }}</div>

      <div class="row g-3 mb-4">
        <div v-for="j in jobs" :key="j.name" class="col-md-4">
          <div class="mm-card job h-100">
            <div class="d-flex align-items-start justify-content-between gap-2 mb-2">
              <div class="min-w-0">
                <div class="job-title">{{ j.title }}</div>
                <code class="job-name">{{ j.name }}</code>
              </div>
              <span v-if="j.running" class="st st-run">실행 중</span>
              <span v-else-if="j.lastExecution" class="st" :class="status(j.lastExecution.status).cls">{{ status(j.lastExecution.status).label }}</span>
            </div>
            <p class="job-desc">{{ j.description }}</p>
            <div class="mm-item-meta mb-3">
              <template v-if="j.lastExecution">마지막 실행 {{ fmt(j.lastExecution.startTime) }} · {{ TRIGGER[j.lastExecution.trigger] || '-' }}</template>
              <template v-else>아직 실행한 적이 없습니다.</template>
            </div>
            <button class="btn btn-sm btn-light border w-100" :disabled="j.running || starting === j.name" @click="run(j)">
              <span v-if="starting === j.name" class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>
              <i v-else class="bi bi-play-fill me-1" aria-hidden="true"></i>지금 실행
            </button>
          </div>
        </div>
      </div>

      <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-2">
        <h2 class="h6 mm-title mb-0">실행 이력</h2>
        <div class="d-flex flex-wrap gap-1" role="group" aria-label="작업별로 보기">
          <button class="btn btn-sm rounded-pill" :class="filter === '' ? 'bg-ink' : 'btn-light border'" @click="setFilter('')">전체</button>
          <button v-for="j in jobs" :key="j.name" class="btn btn-sm rounded-pill" :class="filter === j.name ? 'bg-ink' : 'btn-light border'" @click="setFilter(j.name)">{{ j.title }}</button>
        </div>
      </div>
      <div v-if="!executions.length" class="mm-card mm-empty"><i class="bi bi-clock-history"></i>실행 이력이 없습니다.</div>
      <div v-else class="mm-card table-responsive">
        <table class="table table-sm align-middle mb-0">
          <thead>
            <tr><th scope="col">#</th><th scope="col">작업</th><th scope="col">상태</th><th scope="col">방식</th><th scope="col">시작</th><th scope="col">걸린 시간</th><th scope="col">처리 건수</th></tr>
          </thead>
          <tbody>
            <tr v-for="e in executions" :key="e.id">
              <td class="text-secondary">{{ e.id }}</td>
              <td class="text-nowrap">{{ jobLabel(e.jobName) }}</td>
              <td><span class="st" :class="status(e.status).cls" :title="e.exitMessage || ''">{{ status(e.status).label }}</span></td>
              <td>{{ TRIGGER[e.trigger] || '-' }}</td>
              <td class="text-nowrap">{{ fmt(e.startTime) }}</td>
              <td class="text-nowrap">{{ duration(e) }}</td>
              <td class="small text-secondary">{{ counts(e) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>
  </div>
</template>

<style scoped>
.job { padding: var(--mm-sp-4); }
.job-title { font-weight: 700; color: var(--mm-ink); font-size: var(--mm-fs-md); }
.job-name { font-size: var(--mm-fs-xs); color: var(--mm-muted); }
.job-desc { font-size: var(--mm-fs-sm); color: var(--mm-text); margin-bottom: var(--mm-sp-2); }
.st { display: inline-block; font-size: var(--mm-fs-xs); font-weight: 600; padding: 2px 10px; border-radius: var(--mm-r-pill); white-space: nowrap; background: var(--mm-surface); color: var(--mm-muted); }
.st-ok { background: var(--mm-success-tint); color: var(--mm-success-dark); }
.st-fail { background: var(--mm-danger-bg); color: var(--mm-danger); }
.st-run { background: var(--mm-coral-tint); color: var(--mm-coral-dark); }
.table th { font-size: var(--mm-fs-xs); color: var(--mm-muted); font-weight: 600; border-bottom-color: var(--mm-line); padding: var(--mm-sp-3); }
.table td { padding: var(--mm-sp-3); border-bottom-color: var(--mm-line); }
.table tr:last-child td { border-bottom: 0; }
</style>
