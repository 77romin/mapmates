<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AdminTabs from '@/components/AdminTabs.vue'
import BaseModal from '@/components/BaseModal.vue'
import ConfirmModal from '@/components/ConfirmModal.vue'
import { adminApi } from '@/api'
import { useToastStore } from '@/stores/toast'
import { accountStatusLabel, reportReasonLabel, reportStatusLabel, reportTargetLabel } from '@/utils/codes'
import { formatLocal } from '@/utils/format'

/** 관리자 신고 관리 (S13): 목록(H1), 처리(H2), 신고당한 회원의 계정 정지·해제(H10). */
const toast = useToastStore()

const FILTERS = [
  { value: 'RECEIVED', label: '접수' },
  { value: 'DONE', label: '처리 완료' },
  { value: '', label: '전체' },
]
const SIZE = 20

const list = reactive({ status: 'RECEIVED', page: 1, total: 0, items: [], loading: true, error: '' })
const pageCount = computed(() => Math.max(1, Math.ceil(list.total / SIZE)))

async function load() {
  list.loading = true
  list.error = ''
  try {
    const res = await adminApi.reports({ page: list.page, size: SIZE, ...(list.status ? { status: list.status } : {}) })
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
  list.status = value
  list.page = 1
  load()
}
function goPage(page) {
  list.page = page
  load()
}

const editing = ref(null) // 처리 중인 신고
const form = reactive({ memo: '', error: '', sending: false })

function open(report) {
  editing.value = report
  form.memo = report.memo || ''
  form.error = ''
}

async function save(status) {
  form.error = ''
  form.sending = true
  try {
    await adminApi.handleReport(editing.value.reportId, { status, memo: form.memo })
    toast.ok(status === 'DONE' ? '처리 완료로 바꿨어요' : '접수 상태로 되돌렸어요')
    editing.value = null
    await load()
  } catch (e) {
    form.error = e.message
  } finally {
    form.sending = false
  }
}

// 계정 정지·해제. 정지하면 근거가 된 이 신고도 처리 완료가 된다.
const statusTarget = ref(null) // { report, status }
const statusBusy = ref(false)
const askStatus = (report, status) => (statusTarget.value = { report, status })

async function changeStatus() {
  const { report, status } = statusTarget.value
  statusBusy.value = true
  try {
    await adminApi.setMemberStatus(report.reported.memberId, { status, ...(status === 'SUSPENDED' ? { reportId: report.reportId } : {}) })
    toast.ok(status === 'SUSPENDED' ? `${report.reported.nickname}님 계정을 정지했어요` : `${report.reported.nickname}님 계정 정지를 풀었어요`)
    statusTarget.value = null
    await load()
  } catch (e) {
    toast.error(e.message)
    statusTarget.value = null
  } finally {
    statusBusy.value = false
  }
}
</script>

<template>
  <div class="mm-page">
    <h1 class="mm-title mb-3">관리자</h1>
    <AdminTabs />

    <div class="d-flex flex-wrap align-items-center gap-2 mb-4" role="group" aria-label="상태로 거르기">
      <button v-for="f in FILTERS" :key="f.value" type="button" class="btn btn-sm rounded-pill"
        :class="list.status === f.value ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="list.status === f.value" @click="setFilter(f.value)">
        {{ f.label }}
      </button>
      <span class="ms-auto small text-secondary">{{ list.total }}건</span>
    </div>

    <div v-if="list.loading && !list.items.length" aria-busy="true" aria-label="신고 목록을 불러오는 중">
      <div v-for="n in 3" :key="n" class="mm-card p-4 mb-3"><div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line w-75"></div></div>
    </div>

    <div v-else-if="list.error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ list.error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <div v-else-if="!list.items.length" class="mm-empty">
      <i class="bi bi-shield-check" aria-hidden="true"></i>
      <p>{{ list.status === 'RECEIVED' ? '처리를 기다리는 신고가 없어요.' : list.status === 'DONE' ? '처리한 신고가 없어요.' : '들어온 신고가 없어요.' }}</p>
    </div>

    <ul v-else class="list-unstyled m-0">
      <li v-for="r in list.items" :key="r.reportId" class="mm-card p-4 mb-3">
        <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
          <span class="badge rounded-pill" :class="r.status === 'DONE' ? 'badge-ok' : 'badge-soft'">{{ reportStatusLabel(r.status) }}</span>
          <span class="badge rounded-pill badge-ink">{{ reportTargetLabel(r.targetType) }} 신고</span>
          <span class="reason">{{ reportReasonLabel(r.reason) }}</span>
          <span class="ms-auto small text-secondary">#{{ r.reportId }} · {{ formatLocal(r.createdAt) }}</span>
        </div>

        <dl class="facts">
          <div>
            <dt>신고당한 회원</dt>
            <dd>
              {{ r.reported.nickname }}
              <span class="sub">계정 {{ accountStatusLabel(r.reported.accountStatus) }} · 누적 신고 {{ r.reported.reportCount }}건</span>
            </dd>
          </div>
          <div><dt>신고한 회원</dt><dd>{{ r.reporter.nickname }}</dd></div>
        </dl>

        <p v-if="r.detail" class="detail pre-line">{{ r.detail }}</p>
        <blockquote v-if="r.targetType === 'COMMENT'" class="quote">
          <div class="quote-label">신고된 댓글</div>
          <div class="pre-line">{{ r.commentContent || '지워진 댓글이에요.' }}</div>
        </blockquote>
        <p v-if="r.memo" class="memo"><i class="bi bi-pencil-square" aria-hidden="true"></i> {{ r.memo }}</p>
        <p v-if="r.handledAt" class="small text-secondary mb-0">{{ formatLocal(r.handledAt) }} 처리</p>

        <div class="d-flex flex-wrap justify-content-end gap-2 mt-3">
          <button v-if="r.reported.accountStatus === 'ACTIVE'" type="button" class="btn btn-outline-danger btn-sm" @click="askStatus(r, 'SUSPENDED')">계정 정지</button>
          <button v-else-if="r.reported.accountStatus === 'SUSPENDED'" type="button" class="btn mm-btn-quiet btn-sm" @click="askStatus(r, 'ACTIVE')">정지 풀기</button>
          <button type="button" class="btn mm-btn-quiet btn-sm" @click="open(r)">{{ r.status === 'DONE' ? '처리 내용 보기' : '처리하기' }}</button>
        </div>
      </li>
    </ul>

    <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page <= 1" @click="goPage(list.page - 1)">이전</button>
      <span class="small text-secondary">{{ list.page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page >= pageCount" @click="goPage(list.page + 1)">다음</button>
    </nav>

    <BaseModal v-if="editing" :title="`신고 #${editing.reportId} 처리`" @close="editing = null">
      <form novalidate @submit.prevent="save('DONE')">
        <label class="form-label" for="report-memo">처리 메모 <span class="text-secondary">(관리자만 봐요)</span></label>
        <textarea id="report-memo" v-model="form.memo" class="form-control" rows="4" maxlength="500" placeholder="확인한 내용과 조치를 적어 주세요"></textarea>
        <div class="form-text text-end mb-3">{{ form.memo.length }} / 500</div>
        <p v-if="form.error" class="text-danger small" role="alert">{{ form.error }}</p>
        <div class="d-flex flex-wrap justify-content-end gap-2">
          <button type="button" class="btn mm-btn-quiet" @click="editing = null">닫기</button>
          <button v-if="editing.status === 'DONE'" type="button" class="btn mm-btn-quiet" :disabled="form.sending" @click="save('RECEIVED')">접수로 되돌리기</button>
          <button type="submit" class="btn btn-coral" :disabled="form.sending">{{ editing.status === 'DONE' ? '메모 저장' : '처리 완료로 바꾸기' }}</button>
        </div>
      </form>
    </BaseModal>

    <ConfirmModal v-if="statusTarget" :busy="statusBusy"
      :title="statusTarget.status === 'SUSPENDED' ? '계정 정지' : '정지 풀기'"
      :message="statusTarget.status === 'SUSPENDED'
        ? `${statusTarget.report.reported.nickname}님의 계정을 정지할까요?\n정지하면 로그인할 수 없고, 이 신고는 처리 완료가 돼요.`
        : `${statusTarget.report.reported.nickname}님의 계정 정지를 풀까요?\n다시 로그인할 수 있게 돼요.`"
      :confirm-label="statusTarget.status === 'SUSPENDED' ? '계정 정지하기' : '정지 풀기'"
      @close="statusTarget = null" @confirm="changeStatus" />
  </div>
</template>

<style scoped>
.reason { font-weight: 700; color: var(--mm-ink); }
.facts { display: grid; gap: var(--mm-sp-3); margin: var(--mm-sp-3) 0; }
.facts dt { font-size: var(--mm-fs-xs); font-weight: 400; color: var(--mm-muted); }
.facts dd { margin: 0; font-weight: 600; color: var(--mm-ink); }
.sub { display: block; font-weight: 400; font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.detail { margin: 0 0 var(--mm-sp-3); }
.quote { margin: 0 0 var(--mm-sp-3); padding: var(--mm-sp-3); background: var(--mm-surface); border-radius: var(--mm-r-sm); font-size: var(--mm-fs-sm); }
.quote-label { font-size: var(--mm-fs-xs); color: var(--mm-muted); margin-bottom: var(--mm-sp-1); }
.memo { font-size: var(--mm-fs-sm); color: var(--mm-ink); margin-bottom: var(--mm-sp-2); }
@media (min-width: 768px) {
  .facts { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
