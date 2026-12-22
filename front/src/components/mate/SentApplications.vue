<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import ConfirmModal from '@/components/ConfirmModal.vue'
import MemberChip from '@/components/MemberChip.vue'
import { applicationApi } from '@/api/mate'
import { useToastStore } from '@/stores/toast'
import { applicationStatusLabel } from '@/utils/codes'
import { formatUtc } from '@/utils/trip'

/** 동행 관리(S07)의 보낸 요청 탭 (D2, D3). 대기 중인 요청은 취소할 수 있다. */
const toast = useToastStore()
const FILTERS = [
  { value: 'PENDING', label: '대기 중' },
  { value: '', label: '전체' },
]
const SIZE = 10
const list = reactive({ status: 'PENDING', page: 1, total: 0, items: [], loading: true, error: '' })
const pageCount = computed(() => Math.max(1, Math.ceil(list.total / SIZE)))

async function load() {
  list.loading = true
  list.error = ''
  try {
    const res = await applicationApi.sent({ page: list.page, size: SIZE, ...(list.status ? { status: list.status } : {}) })
    list.items = res.items
    list.total = res.total
  } catch (e) {
    list.error = e.message
  } finally {
    list.loading = false
  }
}
onMounted(load)
function setFilter(v) {
  list.status = v
  list.page = 1
  load()
}
function goPage(n) {
  list.page = n
  load()
}

const confirm = ref(null)
const busyId = ref(null)
function askCancel(a) {
  confirm.value = {
    message: `"${a.postTitle}"에 보낸 요청을 취소할까요?\n취소하면 되돌릴 수 없어요.`,
    run: async () => {
      busyId.value = a.applicationId
      try {
        await applicationApi.cancel(a.applicationId)
        toast.ok('요청을 취소했어요')
      } catch (e) {
        toast.error(e.message)
      } finally {
        confirm.value = null
        busyId.value = null
        load()
      }
    },
  }
}
const statusClass = (s) => (s === 'ACCEPTED' || s === 'COMPLETED' ? 'badge-ok' : s === 'PENDING' ? 'badge-soft' : 'badge-ink')
</script>

<template>
  <div>
    <div class="d-flex flex-wrap gap-2 mb-4" role="group" aria-label="상태로 거르기">
      <button v-for="f in FILTERS" :key="f.value" type="button" class="btn btn-sm rounded-pill"
        :class="list.status === f.value ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="list.status === f.value" @click="setFilter(f.value)">{{ f.label }}</button>
    </div>

    <div v-if="list.loading && !list.items.length" aria-busy="true" aria-label="목록을 불러오는 중">
      <div v-for="n in 3" :key="n" class="mm-card p-4 mb-3"><div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line w-75"></div></div>
    </div>
    <div v-else-if="list.error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i><p>{{ list.error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>
    <div v-else-if="!list.items.length" class="mm-empty">
      <i class="bi bi-send" aria-hidden="true"></i>
      <p>{{ list.status ? '기다리는 요청이 없어요.' : '아직 보낸 요청이 없어요.' }}<br />모집글에서 함께할 일정을 골라 요청해 보세요.</p>
      <RouterLink :to="{ name: 'mates' }" class="btn mm-btn-quiet">모집글 둘러보기</RouterLink>
    </div>
    <ul v-else class="list-unstyled m-0">
      <li v-for="a in list.items" :key="a.applicationId" class="mm-card p-4 mb-3">
        <div class="d-flex align-items-start justify-content-between gap-3 mb-3">
          <MemberChip :member="a.counterpart" />
          <span class="badge rounded-pill flex-shrink-0" :class="statusClass(a.status)">{{ applicationStatusLabel(a.status) }}</span>
        </div>
        <RouterLink :to="{ name: 'mate-detail', params: { postId: a.postId } }" class="post-title">{{ a.postTitle }}</RouterLink>
        <div class="meta">
          <span>고른 일정 {{ a.planItemIds.length }}개</span>
          <span>{{ formatUtc(a.createdAt) }} 요청</span>
          <span v-if="a.match && a.match.scoreFinal != null">추천에서 보냄 · 취향 일치 {{ Math.round(a.match.scoreFinal * 100) }}점</span>
          <span v-else-if="a.match">추천에서 보냄</span>
        </div>
        <div v-if="a.status === 'PENDING'" class="actions">
          <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="busyId === a.applicationId" @click="askCancel(a)">요청 취소</button>
        </div>
      </li>
    </ul>

    <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page <= 1" @click="goPage(list.page - 1)">이전</button>
      <span class="small text-secondary">{{ list.page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page >= pageCount" @click="goPage(list.page + 1)">다음</button>
    </nav>

    <ConfirmModal v-if="confirm" title="요청 취소" :message="confirm.message" confirm-label="요청 취소하기" :busy="busyId !== null"
      @close="confirm = null" @confirm="confirm.run()" />
  </div>
</template>

<style scoped>
.post-title { display: block; font-weight: 600; color: var(--mm-text); margin-bottom: var(--mm-sp-2); text-decoration: none; }
.post-title:hover { text-decoration: underline; }
.meta { display: flex; flex-wrap: wrap; gap: var(--mm-sp-1) var(--mm-sp-4); font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.actions { display: flex; justify-content: flex-end; margin-top: var(--mm-sp-4); }
</style>
