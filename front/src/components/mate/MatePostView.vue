<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import ConfirmModal from '@/components/ConfirmModal.vue'
import MemberChip from '@/components/MemberChip.vue'
import GeoMap from '@/components/map/GeoMap.vue'
import MateComments from '@/components/mate/MateComments.vue'
import { imageUrl } from '@/api/http'
import { applicationApi, mateApi } from '@/api/mate'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { COUNTRIES, applicationStatusLabel } from '@/utils/codes'
import { formatRange, zoneCity } from '@/utils/format'
import { CURRENCY_BY_COUNTRY, categoryLabel, formatDay, formatMoney, formatUtc, postStatusLabel, purposeLabel } from '@/utils/trip'

/**
 * 모집글 내용과 동행 요청, 댓글 (C2, C5, C6, C10~C12, D1, D3).
 * 모집글 상세(S04)와 추천 결과 팝업(S21)이 같이 쓴다. 팝업에서는 compact 로 본문을 줄인다.
 * matchResultId 는 추천 결과에서 열었을 때만 넘긴다. 요청에 함께 실어 보낸다 (D1).
 */
const props = defineProps({
  postId: { type: Number, required: true },
  matchResultId: { type: Number, default: null },
  compact: { type: Boolean, default: false },
})
const emit = defineEmits(['loaded'])
const auth = useAuthStore()
const toast = useToastStore()
const router = useRouter()

const post = ref(null)
const loading = ref(true)
const error = ref('')
const picked = ref([])
const message = ref('')
const sending = ref(false)
const sendError = ref('')
const needsProfile = ref(false)
const coverBroken = ref(false)

async function load() {
  loading.value = true
  error.value = ''
  try {
    post.value = await mateApi.get(props.postId)
    picked.value = []
    emit('loaded', post.value)
  } catch (e) {
    error.value = e.code === 'POST_NOT_FOUND' ? '없거나 지워진 모집글이에요' : e.message
  } finally {
    loading.value = false
  }
}
onMounted(load)
watch(() => props.postId, load)

const currency = computed(() => {
  const c = COUNTRIES.find((x) => x.timeZone === post.value?.timeZone)
  return CURRENCY_BY_COUNTRY[c?.code] || 'KRW'
})
const days = computed(() => {
  const by = {}
  for (const it of post.value?.route || []) (by[it.startAt.slice(0, 10)] ||= []).push(it)
  return Object.entries(by).sort(([a], [b]) => a.localeCompare(b))
})
const mapPoints = computed(() =>
  (post.value?.route || []).map((it, i) => ({
    id: it.planItemId, lat: it.lat, lng: it.lng, label: i + 1, title: it.name,
    tone: picked.value.includes(it.planItemId) ? 'pick' : it.isOpen ? 'main' : 'muted',
  })))
const pickedItems = computed(() => (post.value?.route || []).filter((it) => picked.value.includes(it.planItemId)))
const pickedCost = computed(() => pickedItems.value.filter((it) => it.costKnown).reduce((s, it) => s + it.cost, 0))
const mine = computed(() => post.value?.mine)
const myApp = computed(() => post.value?.myApplication)
/** 모바일에서는 요청 칸이 댓글 아래에 있어서, 아래에 고정한 줄로 바로 가게 한다 (M03) */
function toRequest() {
  document.getElementById(`apply-${post.value.postId}`)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}
const canApply = computed(() => post.value?.status === 'OPEN' && !mine.value && (!myApp.value || !['PENDING', 'ACCEPTED'].includes(myApp.value.status)))

function toggle(it) {
  if (!it.isOpen || !canApply.value) return
  const i = picked.value.indexOf(it.planItemId)
  if (i >= 0) picked.value.splice(i, 1)
  else picked.value.push(it.planItemId)
}

async function apply() {
  sendError.value = ''
  if (!auth.isLogin) {
    router.push({ name: 'login', query: { next: `/mates/${props.postId}` } })
    return
  }
  if (!picked.value.length) {
    sendError.value = '함께할 일정을 하나 이상 골라 주세요'
    return
  }
  sending.value = true
  try {
    await applicationApi.apply(props.postId, { planItemIds: picked.value, matchResultId: props.matchResultId, message: message.value.trim() || null })
    toast.ok('동행 요청을 보냈어요. 모집자가 수락하면 동행 관리에서 확인할 수 있어요')
    message.value = ''
    await load()
  } catch (e) {
    sendError.value = e.message
    needsProfile.value = e.code === 'TRAVEL_PROFILE_REQUIRED'
    if (e.status === 409) load()
  } finally {
    sending.value = false
  }
}

// ---- 확인이 필요한 동작 ----
const confirm = ref(null)
const busy = ref(false)
function ask(title, msg, label, action, done) {
  confirm.value = {
    title, message: msg, confirmLabel: label,
    run: async () => {
      busy.value = true
      try {
        await action()
        toast.ok(done)
        confirm.value = null
        if (title === '모집글 지우기') router.replace({ name: 'plans' })
        else load()
      } catch (e) {
        toast.error(e.message)
        confirm.value = null
        load()
      } finally {
        busy.value = false
      }
    },
  }
}
const askCancel = () => ask('요청 취소', '보낸 동행 요청을 취소할까요?\n취소하면 되돌릴 수 없어요.', '요청 취소하기', () => applicationApi.cancel(myApp.value.applicationId), '요청을 취소했어요')
const askClose = () => ask('모집 마감', '모집을 마감할까요?\n마감하면 새 요청을 받지 않아요. 이미 확정된 동행은 그대로예요.', '모집 마감하기', () => mateApi.close(props.postId), '모집을 마감했어요')
const askDelete = () => ask('모집글 지우기', '모집글을 지울까요?\n지우면 되돌릴 수 없어요. 요청을 받은 글은 지울 수 없고 마감만 할 수 있어요.', '지우기', () => mateApi.remove(props.postId), '모집글을 지웠어요')
</script>

<template>
  <div v-if="loading && !post" aria-busy="true" aria-label="모집글을 불러오는 중">
    <div class="mm-skel skel-cover mb-3"></div><div class="mm-skel mm-skel-line w-75"></div><div class="mm-skel mm-skel-line w-50"></div>
  </div>
  <div v-else-if="error" class="mm-empty">
    <i class="bi bi-exclamation-circle" aria-hidden="true"></i><p>{{ error }}</p>
    <RouterLink :to="{ name: 'mates' }" class="btn mm-btn-quiet">모집글 목록으로</RouterLink>
  </div>

  <div v-else-if="post" class="post" :class="{ compact }">
    <div class="main min-w-0">
      <div v-if="post.coverImageUrl && !post.coverImageUrl.endsWith('/default.png') && !coverBroken" class="cover"><img :src="imageUrl(post.coverImageUrl)" alt="" @error="coverBroken = true" /></div>
      <div class="chips">
        <span class="badge rounded-pill" :class="post.status === 'OPEN' ? 'badge-soft' : 'badge-ink'">{{ postStatusLabel(post.status) }}</span>
        <span v-if="post.cityName" class="badge rounded-pill badge-ink"><i class="bi bi-geo-alt" aria-hidden="true"></i> {{ post.cityName }}</span>
        <span v-if="post.category" class="badge rounded-pill badge-ink">{{ categoryLabel(post.category) }}</span>
        <span v-if="post.purpose" class="badge rounded-pill badge-ink">{{ purposeLabel(post.purpose) }}</span>
        <span class="badge rounded-pill badge-ink">{{ post.capacity === 1 ? '1:1' : `${post.capacity}명` }}</span>
        <span v-if="post.deadlineAt" class="badge rounded-pill badge-ink">{{ formatUtc(post.deadlineAt) }} 마감</span>
      </div>
      <component :is="compact ? 'h2' : 'h1'" class="post-title">{{ post.title }}</component>
      <MemberChip :member="post.host" class="mb-3" />
      <p v-if="post.content" class="content pre-line">{{ post.content }}</p>

      <h3 class="sub">여행 경로 <span class="text-secondary fw-normal">· {{ zoneCity(post.timeZone) }} 현지 시각</span></h3>
      <div class="map"><GeoMap :points="mapPoints" line @select="(id) => toggle(post.route.find((x) => x.planItemId === id))" /></div>
      <div class="legend"><span><i class="dot main"></i>함께할 수 있어요</span><span><i class="dot muted"></i>혼자 가요</span><span><i class="dot pick"></i>내가 고른 일정</span></div>

      <div v-for="([d, list]) in days" :key="d" class="day">
        <div class="day-label">{{ formatDay(d) }}</div>
        <ul class="list-unstyled m-0">
          <li v-for="it in list" :key="it.planItemId">
            <label class="stop" :class="{ off: !it.isOpen, on: picked.includes(it.planItemId) }">
              <input v-if="canApply" type="checkbox" class="form-check-input" :disabled="!it.isOpen" :checked="picked.includes(it.planItemId)" @change="toggle(it)" />
              <span class="min-w-0 flex-grow-1">
                <span class="name">{{ it.name }}</span>
                <span class="when">{{ formatRange(it.startAt, it.endAt) }}<template v-if="it.costKnown"> · {{ formatMoney(it.cost, currency) }}</template></span>
              </span>
              <span v-if="!it.isOpen" class="tag">혼자 가요</span>
            </label>
          </li>
        </ul>
      </div>
      <p class="small text-secondary mt-2">숙소와 연락처는 동행이 확정된 뒤에 오픈채팅으로 나눠요. 궁금한 점은 아래 댓글로 물어보세요.</p>

      <MateComments :post-id="post.postId" :compact="compact" @changed="(d) => (post.commentCount += d)" />
    </div>

    <aside :id="`apply-${post.postId}`" class="side" aria-label="동행 요청">
      <div class="mm-card p-4">
        <template v-if="mine">
          <h3 class="sub mb-2">내 모집글</h3>
          <p class="small text-secondary">받은 요청은 동행 관리에서 수락하거나 거절해요.</p>
          <div class="d-grid gap-2">
            <RouterLink :to="{ name: 'companions' }" class="btn btn-coral">받은 요청 보기</RouterLink>
            <RouterLink v-if="post.status === 'OPEN'" :to="{ name: 'mate-edit', params: { postId: post.postId } }" class="btn mm-btn-quiet">고치기</RouterLink>
            <button v-if="post.status === 'OPEN'" type="button" class="btn mm-btn-quiet" @click="askClose">모집 마감</button>
            <button type="button" class="btn btn-link btn-sm text-secondary" @click="askDelete">모집글 지우기</button>
          </div>
        </template>

        <template v-else-if="myApp && myApp.status === 'PENDING'">
          <h3 class="sub mb-2">요청을 보냈어요</h3>
          <p class="small text-secondary">고른 일정 {{ myApp.planItemIds.length }}개. 모집자가 수락하면 동행 관리에 확정 동행으로 나타나요.</p>
          <div class="d-grid gap-2">
            <RouterLink :to="{ name: 'companions', query: { tab: 'sent' } }" class="btn mm-btn-quiet">보낸 요청 보기</RouterLink>
            <button type="button" class="btn btn-link btn-sm text-secondary" @click="askCancel">요청 취소</button>
          </div>
        </template>

        <template v-else-if="myApp && myApp.status === 'ACCEPTED'">
          <h3 class="sub mb-2">동행이 확정됐어요</h3>
          <RouterLink :to="{ name: 'companions' }" class="btn btn-coral w-100">동행 관리에서 보기</RouterLink>
        </template>

        <template v-else-if="post.status !== 'OPEN'">
          <h3 class="sub mb-2">마감된 모집글이에요</h3>
          <p class="small text-secondary">새 요청을 받지 않아요. 비슷한 모집글을 찾아보세요.</p>
          <RouterLink :to="{ name: 'mates' }" class="btn mm-btn-quiet w-100">다른 모집글 보기</RouterLink>
        </template>

        <template v-else>
          <h3 class="sub mb-2">같이 갈 일정 고르기</h3>
          <p v-if="myApp" class="small text-secondary">지난 요청: {{ applicationStatusLabel(myApp.status) }}. 다시 보낼 수 있어요.</p>
          <p v-if="!pickedItems.length" class="small text-secondary">여행 경로에서 함께하고 싶은 일정을 골라 주세요.</p>
          <ul v-else class="picked list-unstyled">
            <li v-for="it in pickedItems" :key="it.planItemId"><i class="bi bi-check2" aria-hidden="true"></i> {{ it.name }}</li>
          </ul>
          <p v-if="pickedItems.length && pickedCost" class="small">예상 비용 {{ formatMoney(pickedCost, currency) }}</p>
          <label class="form-label small" :for="`msg-${post.postId}`">남길 말 <span class="text-secondary">(선택)</span></label>
          <textarea :id="`msg-${post.postId}`" v-model="message" class="form-control mb-2" rows="3" maxlength="500" placeholder="여행 스타일이나 하고 싶은 것을 적어 주세요. 연락처는 적지 마세요."></textarea>
          <p v-if="sendError" class="text-danger small" role="alert">{{ sendError }} <RouterLink v-if="needsProfile" :to="{ name: 'mypage', query: { setup: '1' } }">여행 성향 입력하기</RouterLink></p>
          <button type="button" class="btn btn-coral w-100" :disabled="sending" @click="apply">{{ !auth.isLogin ? '로그인하고 요청하기' : sending ? '보내는 중…' : '동행 요청 보내기' }}</button>
        </template>
      </div>
      <slot name="side-extra" />
    </aside>

    <div v-if="!compact && canApply" class="apply-bar">
      <span class="small">{{ pickedItems.length ? `고른 일정 ${pickedItems.length}개` : '함께할 일정을 골라 주세요' }}</span>
      <button type="button" class="btn btn-coral btn-sm" @click="toRequest">요청하러 가기</button>
    </div>

    <ConfirmModal v-if="confirm" :title="confirm.title" :message="confirm.message" :confirm-label="confirm.confirmLabel" :busy="busy"
      @close="confirm = null" @confirm="confirm.run()" />
  </div>
</template>

<style scoped>
.post { display: grid; gap: var(--mm-sp-5); }
/* 요청하러 가기로 내려왔을 때 고정된 위 메뉴에 제목이 가리지 않게 */
.side { scroll-margin-top: calc(var(--mm-nav-h) + var(--mm-sp-3)); }
.apply-bar { display: none; }
@media (max-width: 991.98px) {
  .post:not(.compact) { padding-bottom: 64px; }
  .apply-bar { display: flex; position: fixed; left: 0; right: 0; bottom: 0; z-index: 1020; align-items: center; justify-content: space-between; gap: var(--mm-sp-3);
    background: var(--mm-bg); border-top: 1px solid var(--mm-line); padding: var(--mm-sp-3) var(--mm-sp-4) calc(var(--mm-sp-3) + env(safe-area-inset-bottom)); }
}
@media (min-width: 992px) { .post:not(.compact) { grid-template-columns: minmax(0, 1fr) 320px; } .post:not(.compact) .side { position: sticky; top: calc(var(--mm-nav-h) + var(--mm-sp-4)); align-self: start; } }
.cover { border-radius: var(--mm-r-md); overflow: hidden; aspect-ratio: 16 / 7; background: var(--mm-surface); margin-bottom: var(--mm-sp-4); }
.cover img { width: 100%; height: 100%; object-fit: cover; }
.compact .cover { aspect-ratio: 16 / 5; }
.chips { display: flex; flex-wrap: wrap; gap: var(--mm-sp-1); margin-bottom: var(--mm-sp-2); }
.post-title { font-size: var(--mm-fs-xl); font-weight: 700; color: var(--mm-ink); letter-spacing: -0.02em; margin-bottom: var(--mm-sp-3); }
.compact .post-title { font-size: var(--mm-fs-lg); }
.content { color: var(--mm-text); margin-bottom: var(--mm-sp-5); }
.compact .content { display: -webkit-box; -webkit-line-clamp: 4; -webkit-box-orient: vertical; overflow: hidden; }
.sub { font-size: var(--mm-fs-md); font-weight: 700; color: var(--mm-ink); }
.map { height: 280px; border-radius: var(--mm-r-md); overflow: hidden; border: 1px solid var(--mm-line); margin-top: var(--mm-sp-2); }
.legend { display: flex; flex-wrap: wrap; gap: var(--mm-sp-3); font-size: var(--mm-fs-xs); color: var(--mm-muted); margin: var(--mm-sp-2) 0 var(--mm-sp-3); }
.dot { display: inline-block; width: 10px; height: 10px; border-radius: 50%; margin-right: var(--mm-sp-1); border: 2px solid var(--mm-route); }
.dot.muted { border-color: var(--mm-placeholder); }
.dot.pick { border-color: var(--mm-coral); background: var(--mm-coral-dark); }
.day { margin-top: var(--mm-sp-3); }
.day-label { font-size: var(--mm-fs-sm); font-weight: 700; color: var(--mm-ink); margin-bottom: var(--mm-sp-1); }
.stop { display: flex; align-items: center; gap: var(--mm-sp-3); padding: var(--mm-sp-2) var(--mm-sp-3); border-radius: var(--mm-r-sm); background: var(--mm-surface); margin-bottom: var(--mm-sp-1); cursor: pointer; border: 1px solid transparent; }
.stop.on { background: var(--mm-coral-tint); border-color: var(--mm-coral); }
.stop.off { cursor: default; }
.stop .name { display: block; font-weight: 600; color: var(--mm-ink); }
.stop.off .name { color: var(--mm-muted); }
.stop .when { display: block; font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.tag { font-size: var(--mm-fs-xs); color: var(--mm-muted); flex-shrink: 0; }
.picked li { font-size: var(--mm-fs-sm); color: var(--mm-text); }
.picked i { color: var(--mm-coral-dark); }
.skel-cover { aspect-ratio: 16 / 7; border-radius: var(--mm-r-md); }
</style>
