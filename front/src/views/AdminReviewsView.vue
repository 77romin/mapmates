<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AdminTabs from '@/components/AdminTabs.vue'
import { adminApi } from '@/api'
import { useToastStore } from '@/stores/toast'
import { formatLocal } from '@/utils/format'

/** 관리자 평가 관리 (S25): 평가 목록(H6)과 숨김·다시 보이기(H7). */
const toast = useToastStore()

const FILTERS = [
  { value: true, label: '신고된 평가' },
  { value: false, label: '전체' },
]
const SIZE = 20
const list = reactive({ flagged: true, page: 1, total: 0, items: [], loading: true, error: '' })
const pageCount = computed(() => Math.max(1, Math.ceil(list.total / SIZE)))
const busyId = ref(null)

async function load() {
  list.loading = true
  list.error = ''
  try {
    const res = await adminApi.reviews({ page: list.page, size: SIZE, flagged: list.flagged })
    list.items = res.items
    list.total = res.total
  } catch (e) {
    list.error = e.message
  } finally {
    list.loading = false
  }
}
onMounted(load)

function setFilter(value) {
  list.flagged = value
  list.page = 1
  load()
}
function goPage(page) {
  list.page = page
  load()
}

async function setStatus(review, status) {
  busyId.value = review.reviewId
  try {
    await adminApi.setReviewStatus(review.reviewId, status)
    toast.ok(status === 'HIDDEN' ? '평가를 숨겼어요. 평점에서도 빠져요' : '평가를 다시 보이게 했어요')
    await load()
  } catch (e) {
    toast.error(e.message)
  } finally {
    busyId.value = null
  }
}

const SCORE_LABELS = [
  ['promise', '약속'], ['manner', '매너'], ['communication', '소통'], ['participation', '참여'], ['rejoin', '재동행'],
]
</script>

<template>
  <div class="mm-page">
    <h1 class="mm-title mb-3">관리자</h1>
    <AdminTabs />

    <div class="d-flex flex-wrap align-items-center gap-2 mb-4" role="group" aria-label="평가 거르기">
      <button v-for="f in FILTERS" :key="f.label" type="button" class="btn btn-sm rounded-pill"
        :class="list.flagged === f.value ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="list.flagged === f.value" @click="setFilter(f.value)">
        {{ f.label }}
      </button>
      <span class="ms-auto small text-secondary">{{ list.total }}건</span>
    </div>

    <div v-if="list.loading && !list.items.length" aria-busy="true" aria-label="평가 목록을 불러오는 중">
      <div v-for="n in 3" :key="n" class="mm-card p-4 mb-3"><div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line w-75"></div></div>
    </div>

    <div v-else-if="list.error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ list.error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <div v-else-if="!list.items.length" class="mm-empty">
      <i class="bi bi-chat-square-heart" aria-hidden="true"></i>
      <p>{{ list.flagged ? '신고된 평가가 없어요.' : '아직 쓰인 평가가 없어요.' }}</p>
    </div>

    <ul v-else class="list-unstyled m-0">
      <li v-for="r in list.items" :key="r.reviewId" class="mm-card p-4 mb-3">
        <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
          <span class="badge rounded-pill" :class="r.status === 'HIDDEN' ? 'badge-ink' : 'badge-ok'">{{ r.status === 'HIDDEN' ? '숨김' : '보임' }}</span>
          <span v-if="!r.published" class="badge rounded-pill badge-soft">공개 전</span>
          <span v-if="r.reportCount" class="badge rounded-pill badge-soft">신고 {{ r.reportCount }}건</span>
          <span class="score">{{ r.score }}점</span>
          <span class="ms-auto small text-secondary">#{{ r.reviewId }} · {{ formatLocal(r.createdAt) }}</span>
        </div>
        <p class="who">{{ r.reviewer.nickname }} <i class="bi bi-arrow-right" aria-label="님이 평가한 회원"></i> {{ r.reviewee.nickname }}</p>
        <ul class="scores">
          <li v-for="[key, label] in SCORE_LABELS" :key="key">{{ label }} {{ r.scores[key] }}</li>
        </ul>
        <p v-if="r.comment" class="comment pre-line">{{ r.comment }}</p>
        <div class="d-flex justify-content-end mt-3">
          <button v-if="r.status === 'VISIBLE'" type="button" class="btn mm-btn-quiet btn-sm" :disabled="busyId === r.reviewId" @click="setStatus(r, 'HIDDEN')">평가 숨기기</button>
          <button v-else type="button" class="btn mm-btn-quiet btn-sm" :disabled="busyId === r.reviewId" @click="setStatus(r, 'VISIBLE')">다시 보이기</button>
        </div>
      </li>
    </ul>

    <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page <= 1" @click="goPage(list.page - 1)">이전</button>
      <span class="small text-secondary">{{ list.page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page >= pageCount" @click="goPage(list.page + 1)">다음</button>
    </nav>
  </div>
</template>

<style scoped>
.score { font-weight: 700; color: var(--mm-ink); }
.who { font-weight: 600; color: var(--mm-ink); margin-bottom: var(--mm-sp-2); }
.who i { color: var(--mm-muted); margin-inline: var(--mm-sp-1); }
.scores { list-style: none; padding: 0; margin: 0 0 var(--mm-sp-2); display: flex; flex-wrap: wrap; gap: var(--mm-sp-1) var(--mm-sp-3); font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.comment { margin: 0; padding: var(--mm-sp-3); background: var(--mm-surface); border-radius: var(--mm-r-sm); font-size: var(--mm-fs-sm); }
</style>
