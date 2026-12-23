<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import ConfirmModal from '@/components/ConfirmModal.vue'
import MemberChip from '@/components/MemberChip.vue'
import ReportModal from '@/components/ReportModal.vue'
import ReviewModal from '@/components/ReviewModal.vue'
import { companionApi, memberApi } from '@/api'
import { useToastStore } from '@/stores/toast'
import { applicationStatusLabel } from '@/utils/codes'
import { formatDate, formatRange, zoneCity } from '@/utils/format'
import SentApplications from '@/components/mate/SentApplications.vue'

/** 동행 관리 (S07): 받은 요청(D4, D5), 보낸 요청(D2, D3), 확정 동행(D6~D8). */
const toast = useToastStore()

const tab = ref(useRoute().query.tab === 'sent' ? 'sent' : 'received')
const TABS = [
  { key: 'received', label: '받은 요청' },
  { key: 'sent', label: '보낸 요청' },
  { key: 'companions', label: '확정 동행' },
]
const FILTERS = {
  received: [
    { value: 'PENDING', label: '대기 중' },
    { value: '', label: '전체' },
  ],
  companions: [
    { value: 'ACCEPTED', label: '진행 중' },
    { value: 'COMPLETED', label: '완료' },
    { value: '', label: '전체' },
  ],
}
const SIZE = 10

const lists = reactive({
  received: { status: 'PENDING', page: 1, total: 0, items: [], loading: true, error: '' },
  companions: { status: 'ACCEPTED', page: 1, total: 0, items: [], loading: true, error: '' },
})
const current = computed(() => lists[tab.value])
const pageCount = computed(() => Math.max(1, Math.ceil(current.value.total / SIZE)))

async function load(key = tab.value) {
  const list = lists[key]
  list.loading = true
  list.error = ''
  try {
    const params = { page: list.page, size: SIZE, ...(list.status ? { status: list.status } : {}) }
    const res = key === 'received' ? await companionApi.received(params) : await companionApi.list(params)
    list.items = res.items
    list.total = res.total
  } catch (e) {
    list.error = e.message
  } finally {
    list.loading = false
  }
}
onMounted(() => {
  load('received')
  load('companions')
})
watch(tab, () => tab.value !== 'sent' && load())

function setFilter(value) {
  current.value.status = value
  current.value.page = 1
  load()
}
function goPage(page) {
  current.value.page = page
  load()
}

// 한 번에 하나만 처리한다. 누른 버튼만 잠근다.
const busyId = ref(null)
const confirm = ref(null) // { title, message, confirmLabel, run }
const reportTarget = ref(null) // { member, applicationId, canBlock, reviewId }. reviewId 가 있으면 받은 평가 신고다

/** 평가 창의 신고 링크: 평가 창을 닫고 같은 동행의 신고 창을 연다 */
function reportFromReview() {
  const c = reviewTarget.value
  reviewTarget.value = null
  reportTarget.value = { member: c.counterpart, applicationId: c.applicationId, canBlock: !c.blocked }
}
const reviewTarget = ref(null) // 평가할 동행

function reviewed(res) {
  toast.ok(res.published ? '평가를 남겼어요. 서로의 평가가 공개됐어요' : '평가를 남겼어요. 상대도 쓰면 서로 볼 수 있어요')
  reviewTarget.value = null
  load('companions')
}

async function run(applicationId, action, done) {
  busyId.value = applicationId
  try {
    const res = await action()
    toast.ok(typeof done === 'function' ? done(res) : done)
    confirm.value = null
    await Promise.all([load('received'), load('companions')])
  } catch (e) {
    // 그사이 상태가 바뀐 경우(409)가 많다. 이유를 알리고 목록을 새로 읽는다.
    toast.error(e.message)
    confirm.value = null
    load()
  } finally {
    busyId.value = null
  }
}

const accept = (a) => run(a.applicationId, () => companionApi.accept(a.applicationId), `${a.counterpart.nickname}님과 동행이 확정됐어요`)

function askReject(a) {
  confirm.value = {
    title: '요청 거절',
    message: `${a.counterpart.nickname}님의 동행 요청을 거절할까요?\n거절하면 되돌릴 수 없어요.`,
    confirmLabel: '거절하기',
    run: () => run(a.applicationId, () => companionApi.reject(a.applicationId), '요청을 거절했어요'),
  }
}
function askCancel(c) {
  confirm.value = {
    title: '동행 취소',
    message: `${c.counterpart.nickname}님과의 동행을 취소할까요?\n취소하면 되돌릴 수 없고, 일정은 다시 모집할 수 있게 열려요.`,
    confirmLabel: '동행 취소하기',
    run: () => run(c.applicationId, () => companionApi.cancel(c.applicationId), '동행을 취소했어요'),
  }
}
const complete = (c) =>
  run(c.applicationId, () => companionApi.complete(c.applicationId), (res) =>
    res.status === 'COMPLETED' ? '동행을 완료했어요' : '완료를 눌렀어요. 상대도 누르면 완료돼요')

function askBlock(c) {
  confirm.value = {
    title: '회원 차단',
    message: `${c.counterpart.nickname}님을 차단할까요?\n서로의 추천과 모집글에서 보이지 않게 돼요. 이미 확정된 동행은 그대로 남아요.`,
    confirmLabel: '차단하기',
    run: () => run(c.applicationId, () => memberApi.block(c.counterpart.memberId), '차단했어요'),
  }
}

const myDone = (c) => (c.role === 'HOST' ? c.hostDone : c.mateDone)
const otherDone = (c) => (c.role === 'HOST' ? c.mateDone : c.hostDone)
const statusClass = (status) => (status === 'ACCEPTED' || status === 'COMPLETED' ? 'badge-ok' : status === 'PENDING' ? 'badge-soft' : 'badge-ink')
</script>

<template>
  <div class="mm-page narrow">
    <h1 class="mm-title mb-4">동행 관리</h1>

    <div class="mm-seg mb-3" role="tablist" aria-label="동행 관리 구분">
      <button v-for="t in TABS" :key="t.key" type="button" role="tab" :aria-selected="tab === t.key" :class="{ on: tab === t.key }" @click="tab = t.key">
        {{ t.label }}
      </button>
    </div>

    <SentApplications v-if="tab === 'sent'" />
    <template v-else>
    <div class="d-flex flex-wrap gap-2 mb-4" role="group" aria-label="상태로 거르기">
      <button v-for="f in FILTERS[tab]" :key="f.value" type="button" class="btn btn-sm rounded-pill"
        :class="current.status === f.value ? 'bg-ink' : 'mm-btn-quiet'" :aria-pressed="current.status === f.value" @click="setFilter(f.value)">
        {{ f.label }}
      </button>
    </div>

    <div v-if="current.loading && !current.items.length" aria-busy="true" aria-label="목록을 불러오는 중">
      <div v-for="n in 3" :key="n" class="mm-card p-4 mb-3">
        <div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line w-75"></div><div class="mm-skel mm-skel-line w-50"></div>
      </div>
    </div>

    <div v-else-if="current.error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ current.error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load()">다시 불러오기</button>
    </div>

    <div v-else-if="!current.items.length" class="mm-empty">
      <i :class="['bi', tab === 'received' ? 'bi-inbox' : 'bi-people']" aria-hidden="true"></i>
      <p v-if="tab === 'received'">{{ current.status ? '기다리는 요청이 없어요.' : '아직 받은 요청이 없어요.' }}<br />모집글에 요청이 오면 여기에서 수락하거나 거절할 수 있어요.</p>
      <p v-else>{{ current.status === 'COMPLETED' ? '완료한 동행이 없어요.' : current.status ? '진행 중인 동행이 없어요.' : '아직 확정된 동행이 없어요.' }}<br />요청을 수락하거나 내 요청이 수락되면 여기에 보여요.</p>
    </div>

    <!-- 받은 요청 -->
    <ul v-else-if="tab === 'received'" class="list-unstyled m-0">
      <li v-for="a in current.items" :key="a.applicationId" class="mm-card p-4 mb-3">
        <div class="d-flex align-items-start justify-content-between gap-3 mb-3">
          <MemberChip :member="a.counterpart" link />
          <span class="badge rounded-pill flex-shrink-0" :class="statusClass(a.status)">{{ applicationStatusLabel(a.status) }}</span>
        </div>
        <div class="post-title">{{ a.postTitle }}</div>
        <ul v-if="a.items?.length" class="schedule">
          <li v-for="it in a.items" :key="it.planItemId">
            <i class="bi bi-geo-alt" aria-hidden="true"></i>
            <div class="min-w-0">
              <div class="place">{{ it.placeName }}</div>
              <div class="when">{{ formatRange(it.startAt, it.endAt) }} <span v-if="it.timeZone">· {{ zoneCity(it.timeZone) }} 시각</span></div>
            </div>
          </li>
        </ul>
        <blockquote v-if="a.message" class="note">
          <div class="note-label">{{ a.counterpart.nickname }}님이 남긴 말</div>
          <div class="note-text">{{ a.message }}</div>
        </blockquote>
        <div class="meta">
          <span>고른 일정 {{ a.planItemIds.length }}개</span>
          <span>{{ formatDate(a.createdAt) }} 요청</span>
          <span v-if="a.match && a.match.scoreFinal != null" class="text-coral fw-bold">취향 일치 {{ Math.round(a.match.scoreFinal * 100) }}점</span>
          <span v-else-if="a.match">적합도 정보 부족</span>
        </div>
        <div v-if="a.status === 'PENDING'" class="actions">
          <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="busyId === a.applicationId" @click="askReject(a)">거절</button>
          <button type="button" class="btn btn-coral btn-sm" :disabled="busyId === a.applicationId" @click="accept(a)">수락</button>
        </div>
      </li>
    </ul>

    <!-- 확정 동행 -->
    <ul v-else class="list-unstyled m-0">
      <li v-for="c in current.items" :key="c.applicationId" class="mm-card p-4 mb-3">
        <div class="d-flex align-items-start justify-content-between gap-3 mb-3">
          <MemberChip :member="c.counterpart" link />
          <div class="d-flex flex-wrap justify-content-end gap-1 flex-shrink-0">
            <span class="badge rounded-pill badge-ink">{{ c.role === 'HOST' ? '내가 모집' : '내가 요청' }}</span>
            <span class="badge rounded-pill" :class="statusClass(c.status)">{{ applicationStatusLabel(c.status) }}</span>
          </div>
        </div>
        <div class="post-title">{{ c.postTitle }}</div>

        <ul class="schedule">
          <li v-for="it in c.items" :key="it.planItemId">
            <i class="bi bi-geo-alt" aria-hidden="true"></i>
            <div class="min-w-0">
              <div class="place">{{ it.placeName }}</div>
              <div class="when">{{ formatRange(it.startAt, it.endAt) }} <span v-if="it.timeZone">· {{ zoneCity(it.timeZone) }} 시각</span></div>
            </div>
          </li>
        </ul>

        <p v-if="c.blocked" class="state-line"><i class="bi bi-slash-circle" aria-hidden="true"></i> 차단한 사이예요. 오픈채팅 주소는 보이지 않아요.</p>
        <p v-else-if="c.openChatUrl" class="state-line">
          <i class="bi bi-chat-dots" aria-hidden="true"></i>
          <a :href="c.openChatUrl" target="_blank" rel="noopener noreferrer">오픈채팅으로 이야기하기</a>
        </p>

        <p v-if="c.status === 'ACCEPTED' && myDone(c)" class="state-line"><i class="bi bi-check2" aria-hidden="true"></i> 완료를 눌렀어요. 상대가 누르면 완료돼요.</p>
        <p v-else-if="c.status === 'ACCEPTED' && otherDone(c)" class="state-line"><i class="bi bi-check2" aria-hidden="true"></i> 상대가 완료를 눌렀어요. 나도 누르면 완료돼요.</p>
        <p v-else-if="c.status === 'ACCEPTED' && !c.canComplete" class="state-line"><i class="bi bi-clock" aria-hidden="true"></i> 일정이 끝나면 완료를 누를 수 있어요.</p>

        <p v-if="c.myReviewed && !c.receivedReview" class="state-line"><i class="bi bi-pencil" aria-hidden="true"></i> 평가를 남겼어요. 상대도 쓰거나 완료하고 7일이 지나면 공개돼요.</p>
        <p v-else-if="c.canReview" class="state-line"><i class="bi bi-star" aria-hidden="true"></i> 완료하고 7일 안에 서로를 평가할 수 있어요.</p>

        <blockquote v-if="c.receivedReview" class="review">
          <div class="fw-bold">받은 평가 {{ c.receivedReview.score }}점</div>
          <div v-if="c.receivedReview.comment">{{ c.receivedReview.comment }}</div>
          <button v-if="!c.counterpart.withdrawn && c.receivedReview.reviewId" type="button" class="btn btn-link btn-sm text-secondary px-0 py-2"
            @click="reportTarget = { member: c.counterpart, applicationId: c.applicationId, canBlock: false, reviewId: c.receivedReview.reviewId }">이 평가 신고</button>
        </blockquote>

        <div class="actions">
          <button v-if="!c.counterpart.withdrawn" type="button" class="btn btn-link btn-sm text-secondary" @click="reportTarget = { member: c.counterpart, applicationId: c.applicationId, canBlock: !c.blocked }">신고</button>
          <button v-if="!c.counterpart.withdrawn && !c.blocked" type="button" class="btn btn-link btn-sm text-secondary me-auto" :disabled="busyId === c.applicationId" @click="askBlock(c)">차단</button>
          <template v-if="c.status === 'ACCEPTED'">
            <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="busyId === c.applicationId" @click="askCancel(c)">동행 취소</button>
            <button v-if="c.canComplete && !myDone(c)" type="button" class="btn btn-coral btn-sm" :disabled="busyId === c.applicationId" @click="complete(c)">동행 완료</button>
          </template>
          <button v-if="c.canReview" type="button" class="btn btn-coral btn-sm" @click="reviewTarget = c">평가하기</button>
        </div>
      </li>
    </ul>

    <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="current.page <= 1" @click="goPage(current.page - 1)">이전</button>
      <span class="small text-secondary">{{ current.page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="current.page >= pageCount" @click="goPage(current.page + 1)">다음</button>
    </nav>
    </template>

    <ConfirmModal v-if="confirm" :title="confirm.title" :message="confirm.message" :confirm-label="confirm.confirmLabel" :busy="busyId !== null"
      @close="confirm = null" @confirm="confirm.run()" />
    <ReviewModal v-if="reviewTarget" :companion="reviewTarget" @close="reviewTarget = null" @done="reviewed" @report="reportFromReview" />
    <ReportModal v-if="reportTarget" :member="reportTarget.member" :application-id="reportTarget.applicationId" :can-block="reportTarget.canBlock" :review-id="reportTarget.reviewId"
      @close="reportTarget = null" @blocked="load('companions')" />
  </div>
</template>

<style scoped>
.narrow { max-width: 720px; }
.post-title { font-weight: 600; color: var(--mm-text); margin-bottom: var(--mm-sp-2); }
.meta { display: flex; flex-wrap: wrap; gap: var(--mm-sp-1) var(--mm-sp-4); font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.actions { display: flex; flex-wrap: wrap; justify-content: flex-end; align-items: center; gap: var(--mm-sp-2); margin-top: var(--mm-sp-4); }
.actions .btn-link { text-decoration: none; padding-inline: var(--mm-sp-1); }
.actions .btn-link:hover { color: var(--mm-ink) !important; text-decoration: underline; }
.schedule { list-style: none; padding: 0; margin: var(--mm-sp-3) 0; display: grid; gap: var(--mm-sp-2); }
.schedule li { display: flex; gap: var(--mm-sp-2); background: var(--mm-surface); border-radius: var(--mm-r-sm); padding: var(--mm-sp-2) var(--mm-sp-3); }
.schedule i { color: var(--mm-route); }
.place { font-weight: 600; color: var(--mm-ink); }
.when { font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.state-line { display: flex; align-items: baseline; gap: var(--mm-sp-2); font-size: var(--mm-fs-sm); color: var(--mm-muted); margin: var(--mm-sp-2) 0 0; }
.note { margin: var(--mm-sp-3) 0; padding: var(--mm-sp-3); border-left: 3px solid var(--mm-line); background: var(--mm-surface); border-radius: var(--mm-r-sm); font-size: var(--mm-fs-sm); }
.note-label { color: var(--mm-muted); margin-bottom: var(--mm-sp-1); }
.note-text { white-space: pre-line; overflow-wrap: anywhere; }
.review { margin: var(--mm-sp-3) 0 0; padding: var(--mm-sp-3); border-left: 3px solid var(--mm-route); background: var(--mm-route-tint); border-radius: var(--mm-r-sm); font-size: var(--mm-fs-sm); }
</style>
