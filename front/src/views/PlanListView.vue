<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import ConfirmModal from '@/components/ConfirmModal.vue'
import { planApi } from '@/api/plan'
import { useToastStore } from '@/stores/toast'
import { formatDay, sidoLabel, todayLocal } from '@/utils/trip'

/** 내 일정 목록 (S22): 다가오는 일정과 지난 일정을 보고, 고치거나 지우거나 바로 동행을 모집한다 (B1, B5). */
const router = useRouter()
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
  <div class="mm-page">
    <div class="d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <h1 class="mm-title mb-0">내 일정</h1>
      <RouterLink :to="{ name: 'plan-new' }" class="btn btn-coral"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>새 일정 만들기</RouterLink>
    </div>

    <div class="mm-seg mb-4 tabs" role="tablist" aria-label="일정 구분">
      <button type="button" role="tab" :aria-selected="tab === 'upcoming'" :class="{ on: tab === 'upcoming' }" @click="tab = 'upcoming'">다가오는 일정</button>
      <button type="button" role="tab" :aria-selected="tab === 'past'" :class="{ on: tab === 'past' }" @click="tab = 'past'">지난 일정</button>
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

    <ul v-else class="grid list-unstyled m-0">
      <li v-for="p in shown" :key="p.planId" class="mm-card p-4 d-flex flex-column">
        <div class="d-flex align-items-start justify-content-between gap-2 mb-2">
          <RouterLink :to="{ name: 'plan-edit', params: { planId: p.planId } }" class="plan-title">{{ p.title }}</RouterLink>
          <span class="badge rounded-pill flex-shrink-0" :class="p.postId ? 'badge-soft' : 'badge-ink'">{{ p.postId ? '모집글 있음' : '모집 전' }}</span>
        </div>
        <div class="meta">
          <span><i class="bi bi-calendar3 me-1" aria-hidden="true"></i>{{ formatDay(p.startDate) }} ~ {{ formatDay(p.endDate) }}</span>
          <span v-if="region(p)"><i class="bi bi-geo-alt me-1" aria-hidden="true"></i>{{ region(p) }}</span>
          <span>장소 {{ p.itemCount }}곳</span>
        </div>
        <div class="actions mt-auto">
          <button v-if="!p.postId" type="button" class="btn btn-link btn-sm text-secondary me-auto" @click="askDelete(p)">지우기</button>
          <RouterLink v-if="p.postId" :to="{ name: 'mate-detail', params: { postId: p.postId } }" class="btn mm-btn-quiet btn-sm me-auto">모집글 보기</RouterLink>
          <RouterLink :to="{ name: 'plan-edit', params: { planId: p.planId } }" class="btn mm-btn-quiet btn-sm">일정 보기</RouterLink>
          <button v-if="!p.postId && tab === 'upcoming' && p.itemCount" type="button" class="btn btn-outline-coral btn-sm"
            @click="router.push({ name: 'mate-new', query: { planId: p.planId } })">이 일정으로 동행 모집하기</button>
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
.tabs { max-width: 360px; }
.grid { display: grid; gap: var(--mm-sp-4); }
@media (min-width: 768px) { .grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (min-width: 992px) { .grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } }
.plan-title { font-size: var(--mm-fs-md); font-weight: 700; color: var(--mm-ink); text-decoration: none; }
.plan-title:hover { text-decoration: underline; }
.meta { display: flex; flex-wrap: wrap; gap: var(--mm-sp-1) var(--mm-sp-4); font-size: var(--mm-fs-sm); color: var(--mm-muted); margin-bottom: var(--mm-sp-3); }
.actions { display: flex; flex-wrap: wrap; justify-content: flex-end; align-items: center; gap: var(--mm-sp-2); }
.actions .btn-link { text-decoration: none; padding-inline: var(--mm-sp-1); }
</style>
