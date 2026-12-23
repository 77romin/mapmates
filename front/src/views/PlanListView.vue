<script setup>
import { computed, onMounted, ref } from 'vue'
import ConfirmModal from '@/components/ConfirmModal.vue'
import { planApi } from '@/api/plan'
import { useToastStore } from '@/stores/toast'
import { formatDay, sidoLabel, todayLocal } from '@/utils/trip'

/** 내 일정 목록 (S22): 다가오는 일정과 지난 일정을 보고, 고치거나 지우거나 바로 동행을 모집한다 (B1, B5). */
const toast = useToastStore()

const SIZE = 50
const tab = ref('upcoming')
const items = ref([])
const total = ref(0)
const page = ref(1)
const loading = ref(true)
const error = ref('')
const today = todayLocal()

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await planApi.list({ page: page.value, size: SIZE })
    items.value = res.items
    total.value = res.total
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
onMounted(load)

// 끝나는 날이 오늘보다 앞이면 지난 일정이다. 날짜는 여행지 현지 날짜라 하루 정도 어긋날 수 있다.
const shown = computed(() => items.value.filter((p) => (tab.value === 'past' ? p.endDate < today : p.endDate >= today)))
const pageCount = computed(() => Math.max(1, Math.ceil(total.value / SIZE)))
const region = (p) => (p.areaCode ? sidoLabel(p.areaCode) : p.cityId ? '해외' : '')

function departure(p) {
  if (p.endDate < today) return '여행 완료'
  const days = (Date.parse(p.startDate) - Date.parse(today)) / 86400000
  return days > 0 ? `D-${days}` : days === 0 ? '오늘 출발' : '여행 중'
}

const confirm = ref(null)
const busy = ref(false)
function askDelete(p) {
  confirm.value = {
    title: '일정 지우기',
    message: `"${p.title}" 일정을 지울까요?\n지우면 되돌릴 수 없어요.`,
    run: async () => {
      busy.value = true
      try {
        await planApi.remove(p.planId)
        toast.ok('일정을 지웠어요')
        confirm.value = null
        load()
      } catch (e) {
        toast.error(e.message)
        confirm.value = null
      } finally {
        busy.value = false
      }
    },
  }
}
function goPage(n) {
  page.value = n
  load()
}
</script>

<template>
  <div class="plans">
    <header>
      <h1>내 일정</h1>
      <RouterLink :to="{ name: 'plan-new' }" class="btn btn-coral"><i class="bi bi-plus-lg" aria-hidden="true"></i> 새 일정 만들기</RouterLink>
    </header>
    <div class="tabs" role="group" aria-label="일정 구분">
      <button type="button" :aria-pressed="tab === 'upcoming'" @click="tab = 'upcoming'">다가오는 일정</button>
      <button type="button" :aria-pressed="tab === 'past'" @click="tab = 'past'">지난 일정</button>
    </div>

    <div v-if="loading && !items.length" class="grid" aria-busy="true" aria-label="일정을 불러오는 중">
      <div v-for="n in 3" :key="n" class="mm-card p-4"><div class="mm-skel mm-skel-line w-50"></div><div class="mm-skel mm-skel-line w-75"></div></div>
    </div>

    <div v-else-if="error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <div v-else-if="!shown.length" class="mm-empty">
      <i class="bi bi-calendar2-week" aria-hidden="true"></i>
      <p v-if="tab === 'upcoming'">다가오는 일정이 없어요.<br />날짜별로 갈 곳을 담고 지도에서 경로를 확인해 보세요.</p>
      <p v-else>지난 일정이 없어요.</p>
      <RouterLink v-if="tab === 'upcoming'" :to="{ name: 'plan-new' }" class="btn mm-btn-quiet">새 일정 만들기</RouterLink>
    </div>

    <ul v-else class="list-unstyled trips">
      <li v-for="p in shown" :key="p.planId" class="trip" :class="{ past: tab === 'past' }">
        <div class="calendar" aria-hidden="true">
          <span>{{ Number(p.startDate.slice(5, 7)) }}월</span>
          <strong>{{ p.startDate.slice(8, 10) }}</strong>
        </div>
        <div class="summary">
          <div class="meta">
            <strong>{{ departure(p) }}</strong>
            <span v-if="region(p)"><i class="bi bi-geo-alt" aria-hidden="true"></i> {{ region(p) }}</span>
            <span>장소 {{ p.itemCount }}곳</span>
          </div>
          <h2><RouterLink :to="{ name: 'plan-edit', params: { planId: p.planId } }">{{ p.title }}</RouterLink></h2>
          <div class="period">{{ p.startDate.slice(0, 4) }}년 {{ formatDay(p.startDate) }}<template v-if="p.startDate !== p.endDate"> – {{ p.startDate.slice(0, 4) !== p.endDate.slice(0, 4) ? p.endDate.slice(0, 4) + '년 ' : '' }}{{ formatDay(p.endDate) }}</template></div>
        </div>
        <div class="actions">
          <button v-if="!p.postId" type="button" class="remove" :aria-label="p.title + ' 지우기'" title="일정 지우기" @click="askDelete(p)">
            <i class="bi bi-trash3" aria-hidden="true"></i>
          </button>
          <RouterLink v-if="p.postId" :to="{ name: 'mate-detail', params: { postId: p.postId } }" class="recruit">모집글 보기</RouterLink>
          <RouterLink v-else-if="tab === 'upcoming' && p.itemCount" :to="{ name: 'mate-new', query: { planId: p.planId } }" class="recruit">동행 모집하기</RouterLink>
          <RouterLink :to="{ name: 'plan-edit', params: { planId: p.planId } }" class="view">일정 보기 <i class="bi bi-arrow-right" aria-hidden="true"></i></RouterLink>
        </div>
      </li>
    </ul>

    <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="page <= 1" @click="goPage(page - 1)">이전</button>
      <span class="small text-secondary">{{ page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="page >= pageCount" @click="goPage(page + 1)">다음</button>
    </nav>

    <ConfirmModal v-if="confirm" :title="confirm.title" :message="confirm.message" confirm-label="지우기" :busy="busy"
      @close="confirm = null" @confirm="confirm.run()" />
  </div>
</template>

<style scoped>
.plans { width: min(1200px, 92%); margin: 30px auto 80px; color: var(--mm-ink); letter-spacing: -.025em; }
header, .tabs, .trip, .meta, .actions { display: flex; align-items: center; }
header { justify-content: space-between; gap: 12px; margin-bottom: 22px; }
h1 { font-size: clamp(28px, 3vw, 40px); font-weight: 800; letter-spacing: -.045em; margin: 0; }
header .btn { padding: 12px 20px; font-weight: 700; border-radius: 14px; }
.tabs { gap: 24px; border-bottom: 1px solid var(--mm-line); margin-bottom: 12px; }
.tabs button, .remove { border: none; background: none; color: var(--mm-muted); }
.tabs button { font-size: 17px; font-weight: 650; border-bottom: 3px solid transparent; padding: 12px 3px; }
.tabs button[aria-pressed=true] { color: var(--mm-ink); border-color: var(--mm-coral); font-weight: 750; }
.trip { gap: 26px; padding: 24px 0; border-bottom: 1px solid var(--mm-line); }
.calendar { width: 96px; height: 108px; flex: none; display: grid; grid-template-rows: 34px 1fr; text-align: center; background: var(--mm-coral-tint); border-radius: 17px; overflow: hidden; }
.calendar span { background: var(--mm-coral-dark); color: white; font-weight: 700; line-height: 34px; }
.calendar strong { font-weight: 800; font-size: 39px; align-self: center; letter-spacing: -.04em; }
.past .calendar { background: var(--mm-surface); }
.past .calendar span { background: var(--mm-ink); }
.meta { color: #086e71; font-size: 15px; gap: 14px; font-weight: 600; flex-wrap: wrap; }
.meta strong { color: var(--mm-coral-dark); }
.past .meta strong, .period { color: var(--mm-muted); }
h2 { margin: 6px 0 9px; font-size: clamp(20px, 2vw, 26px); font-weight: 750; letter-spacing: -.035em; overflow-wrap: anywhere; }
.trip a { color: inherit; text-decoration: none; }
h2 a:hover { text-decoration: underline; }
.actions { margin-left: auto; gap: 10px; flex: none; }
.actions a, .remove { font-size: 15px; font-weight: 650; padding: 12px 18px; border-radius: 13px; }
.actions .view { background: var(--mm-ink); color: white; }
.view i { margin-left: 8px; }
.actions .recruit { background: var(--mm-surface); }
.remove { padding: 12px; }
.actions a:hover { background: var(--mm-coral-dark); color: white; }
.remove:hover { color: var(--mm-danger); }
@media (max-width: 820px) {
  .plans { margin-top: 22px; }
  header { margin-bottom: 14px; }
  header .btn { padding: 10px 14px; font-size: 14px; }
  .tabs { margin: 0; }
  .tabs button { font-size: 15px; }
  .trip { display: grid; grid-template-columns: 64px minmax(0,1fr); gap: 16px; padding: 20px 0; }
  .calendar { width: 64px; height: 80px; grid-template-rows: 25px 1fr; border-radius: 12px; }
  .calendar span { line-height: 25px; font-size: 13px; }
  .calendar strong { font-size: 29px; }
  .meta, .period { font-size: 13px; gap: 9px; }
  .actions { grid-column: 1 / -1; width: 100%; justify-content: end; gap: 6px; }
  .actions a { padding: 11px 13px; font-size: 14px; }
  .remove { margin-right: auto; }
}
@media (prefers-reduced-motion: no-preference) {
  .actions a, .tabs button { transition: color .2s, border-color .2s, background-color .2s; }
}
</style>
