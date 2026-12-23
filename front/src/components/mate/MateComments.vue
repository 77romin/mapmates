<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AvatarImage from '@/components/AvatarImage.vue'
import ConfirmModal from '@/components/ConfirmModal.vue'
import ReportModal from '@/components/ReportModal.vue'
import { commentApi } from '@/api/mate'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { formatUtc } from '@/utils/trip'

/**
 * 모집글 댓글 (C10~C12). 모집글 상세(S04)는 전부, 추천 팝업(S21)은 compact 로 가장 최근 2개만 보여 준다.
 * 답글은 댓글 아래 한 단계만 있다. 지운 댓글은 "삭제된 댓글이에요"로 자리만 남는다.
 * 수락 전 질문은 댓글로 한다. 연락처는 동행이 확정된 뒤 오픈채팅으로 나눈다 (D27).
 */
const props = defineProps({
  postId: { type: Number, required: true },
  compact: { type: Boolean, default: false },
})
const emit = defineEmits(['changed'])
const auth = useAuthStore()
const toast = useToastStore()
const route = useRoute()

const SIZE = 20
const items = ref([])
const total = ref(0)
const page = ref(1)
const loading = ref(true)
const error = ref('')

const text = ref('')
const replyTo = ref(null) // 답글을 다는 댓글 ID
const replyText = ref('')
const sending = ref(false)
const sendError = ref('')

const confirm = ref(null)
const busy = ref(false)
const reportTarget = ref(null) // { member, commentId }

async function load(more = false) {
  loading.value = true
  error.value = ''
  try {
    if (props.compact) {
      await loadLatestTwo()
      return
    }
    const next = more ? page.value + 1 : 1
    const res = await commentApi.list(props.postId, { page: next, size: SIZE })
    items.value = more ? [...items.value, ...res.items] : res.items
    total.value = res.total
    page.value = next
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
onMounted(() => load())

/** C10 은 오래된 순으로 주니, 추천 팝업은 마지막 쪽을 불러 가장 최근 2개를 보여 준다. */
async function loadLatestTwo() {
  const first = await commentApi.list(props.postId, { size: 2 })
  total.value = first.total
  if (first.total <= 2) {
    items.value = first.items
    return
  }
  const last = Math.ceil(first.total / 2)
  const tail = await commentApi.list(props.postId, { page: last, size: 2 })
  let list = tail.items
  if (list.length < 2) {
    const before = await commentApi.list(props.postId, { page: last - 1, size: 2 })
    list = [...before.items.slice(-1), ...list]
  }
  items.value = list
}

/** 답글을 달거나 지운 뒤, "더 보기"로 펼쳐 둔 쪽까지 다시 불러와 접히지 않게 한다. */
async function reload() {
  const opened = page.value
  await load()
  while (!props.compact && page.value < opened && items.value.length < total.value) await load(true)
}

async function send(parentId = null) {
  const body = (parentId ? replyText.value : text.value).trim()
  if (!body) return
  sending.value = true
  sendError.value = ''
  try {
    await commentApi.create(props.postId, { content: body, parentId })
    if (parentId) {
      replyTo.value = null
      replyText.value = ''
    } else {
      text.value = ''
    }
    await reload()
    emit('changed', 1)
  } catch (e) {
    sendError.value = e.message
  } finally {
    sending.value = false
  }
}

function openReply(c) {
  replyTo.value = replyTo.value === c.commentId ? null : c.commentId
  replyText.value = ''
  sendError.value = ''
}

function askDelete(c) {
  confirm.value = {
    run: async () => {
      busy.value = true
      try {
        await commentApi.remove(props.postId, c.commentId)
        toast.ok('댓글을 지웠어요')
        confirm.value = null
        await reload()
        emit('changed', -1)
      } catch (e) {
        toast.error(e.message)
      } finally {
        busy.value = false
      }
    },
  }
}

const loginLink = () => ({ name: 'login', query: { next: route.fullPath } })
</script>

<template>
  <section class="comments" aria-labelledby="comments-title">
    <div class="d-flex align-items-baseline justify-content-between gap-2">
      <h3 id="comments-title" class="sub mb-0">댓글 <span class="text-secondary fw-normal">{{ total }}</span></h3>
      <RouterLink v-if="compact && total > items.length" :to="{ name: 'mate-detail', params: { postId } }" class="small">
        댓글 모두 보기 <i class="bi bi-chevron-right" aria-hidden="true"></i>
      </RouterLink>
    </div>
    <p class="small text-secondary mt-1 mb-3">궁금한 점을 물어보세요. 연락처는 동행이 확정된 뒤 오픈채팅으로 나눠요.</p>

    <form v-if="!compact && auth.isLogin" class="write mb-3" novalidate @submit.prevent="send()">
      <label for="comment-new" class="visually-hidden">댓글 쓰기</label>
      <textarea id="comment-new" v-model="text" class="form-control" rows="2" maxlength="500" placeholder="모집자에게 궁금한 점을 남겨 주세요"></textarea>
      <div class="d-flex align-items-center justify-content-between mt-2">
        <span class="small text-secondary">{{ text.length }}/500</span>
        <button type="submit" class="btn btn-sm btn-coral" :disabled="sending || !text.trim()">{{ sending && !replyTo ? '올리는 중…' : '댓글 달기' }}</button>
      </div>
    </form>
    <p v-else-if="!compact" class="small mb-3"><RouterLink :to="loginLink()">로그인</RouterLink>하면 댓글을 달 수 있어요.</p>
    <p v-if="sendError" class="text-danger small" role="alert">{{ sendError }}</p>

    <div v-if="loading && !items.length" aria-busy="true" aria-label="댓글을 불러오는 중">
      <div class="mm-skel mm-skel-line w-75"></div><div class="mm-skel mm-skel-line w-50"></div>
    </div>
    <p v-else-if="error" class="small text-danger">{{ error }} <button type="button" class="btn btn-link btn-sm p-0" @click="load()">다시 불러오기</button></p>
    <p v-else-if="!items.length" class="small text-secondary">아직 댓글이 없어요.</p>

    <ul v-else class="list-unstyled m-0">
      <li v-for="c in items" :key="c.commentId" class="thread">
        <article class="comment" :class="{ gone: c.deleted }">
          <template v-if="c.deleted"><p class="body text-secondary mb-0">삭제된 댓글이에요</p></template>
          <template v-else>
            <AvatarImage :url="c.author.withdrawn ? '' : c.author.profileImageUrl" :name="c.author.nickname" :off="c.author.withdrawn" :size="32" />
            <div class="min-w-0 flex-grow-1">
              <div class="meta">
                <RouterLink v-if="c.author.memberId && !c.author.withdrawn" :to="`/members/${c.author.memberId}`" class="author-link">{{ c.author.nickname }}</RouterLink>
                <strong v-else>{{ c.author.nickname }}</strong>
                <span v-if="c.isAuthor" class="badge rounded-pill badge-soft">모집자</span>
                <span class="text-secondary">{{ formatUtc(c.createdAt) }}</span>
              </div>
              <p class="body pre-line mb-1">{{ c.content }}</p>
              <div v-if="!compact && auth.isLogin" class="actions">
                <button type="button" class="btn btn-link btn-sm p-0" :aria-expanded="replyTo === c.commentId" @click="openReply(c)">답글</button>
                <button v-if="c.isMine" type="button" class="btn btn-link btn-sm p-0" @click="askDelete(c)">지우기</button>
                <button v-else-if="!c.author.withdrawn" type="button" class="btn btn-link btn-sm p-0" @click="reportTarget = { member: c.author, commentId: c.commentId }">신고</button>
              </div>
            </div>
          </template>
        </article>

        <ul v-if="c.replies.length" class="replies list-unstyled m-0">
          <li v-for="r in c.replies" :key="r.commentId">
            <article class="comment" :class="{ gone: r.deleted }">
              <i class="bi bi-arrow-return-right reply-mark" aria-hidden="true"></i>
              <template v-if="r.deleted"><p class="body text-secondary mb-0">삭제된 댓글이에요</p></template>
              <template v-else>
                <AvatarImage :url="r.author.withdrawn ? '' : r.author.profileImageUrl" :name="r.author.nickname" :off="r.author.withdrawn" :size="28" />
                <div class="min-w-0 flex-grow-1">
                  <div class="meta">
                    <RouterLink v-if="r.author.memberId && !r.author.withdrawn" :to="`/members/${r.author.memberId}`" class="author-link">{{ r.author.nickname }}</RouterLink>
                <strong v-else>{{ r.author.nickname }}</strong>
                    <span v-if="r.isAuthor" class="badge rounded-pill badge-soft">모집자</span>
                    <span class="text-secondary">{{ formatUtc(r.createdAt) }}</span>
                  </div>
                  <p class="body pre-line mb-1">{{ r.content }}</p>
                  <div v-if="!compact && auth.isLogin" class="actions">
                    <button v-if="r.isMine" type="button" class="btn btn-link btn-sm p-0" @click="askDelete(r)">지우기</button>
                    <button v-else-if="!r.author.withdrawn" type="button" class="btn btn-link btn-sm p-0" @click="reportTarget = { member: r.author, commentId: r.commentId }">신고</button>
                  </div>
                </div>
              </template>
            </article>
          </li>
        </ul>

        <form v-if="replyTo === c.commentId" class="write reply-form" novalidate @submit.prevent="send(c.commentId)">
          <label :for="`reply-${c.commentId}`" class="visually-hidden">답글 쓰기</label>
          <textarea :id="`reply-${c.commentId}`" v-model="replyText" class="form-control form-control-sm" rows="2" maxlength="500" placeholder="답글을 남겨 주세요"></textarea>
          <div class="d-flex justify-content-end gap-2 mt-2">
            <button type="button" class="btn btn-sm mm-btn-quiet" @click="replyTo = null">취소</button>
            <button type="submit" class="btn btn-sm btn-coral" :disabled="sending || !replyText.trim()">{{ sending ? '올리는 중…' : '답글 달기' }}</button>
          </div>
        </form>
      </li>
    </ul>

    <button v-if="!compact && items.length < total" type="button" class="btn mm-btn-quiet btn-sm w-100 mt-2" :disabled="loading" @click="load(true)">
      댓글 더 보기
    </button>

    <ConfirmModal v-if="confirm" title="댓글 지우기" message="댓글을 지울까요?&#10;지우면 되돌릴 수 없어요. 달린 답글은 그대로 남아요." confirm-label="지우기"
      :busy="busy" @close="confirm = null" @confirm="confirm.run()" />
    <ReportModal v-if="reportTarget" :member="reportTarget.member" :comment-id="reportTarget.commentId" @close="reportTarget = null" />
  </section>
</template>

<style scoped>
.comments { margin-top: var(--mm-sp-6); padding-top: var(--mm-sp-5); border-top: 1px solid var(--mm-line); }
.sub { font-size: var(--mm-fs-md); font-weight: 700; color: var(--mm-ink); }
.thread { padding: var(--mm-sp-3) 0; border-bottom: 1px solid var(--mm-line); }
.thread:last-child { border-bottom: 0; }
.comment { display: flex; gap: var(--mm-sp-3); align-items: flex-start; }
.meta { display: flex; flex-wrap: wrap; align-items: center; gap: var(--mm-sp-2); font-size: var(--mm-fs-sm); }
.meta strong, .author-link { color: var(--mm-ink); font-weight: 700; }
.author-link { text-decoration: none; }
.author-link:hover, .author-link:focus-visible { text-decoration: underline; }
.body { color: var(--mm-text); font-size: var(--mm-fs-sm); }
.gone .body { font-style: italic; }
.actions { display: flex; gap: var(--mm-sp-3); }
.actions .btn { font-size: var(--mm-fs-xs); color: var(--mm-muted); text-decoration: none; }
.actions .btn:hover { color: var(--mm-ink); }
.replies { margin: var(--mm-sp-2) 0 0 var(--mm-sp-5); padding-left: var(--mm-sp-3); border-left: 2px solid var(--mm-line); }
.replies li + li { margin-top: var(--mm-sp-2); }
.reply-mark { color: var(--mm-placeholder); margin-top: 6px; }
.reply-form { margin: var(--mm-sp-2) 0 0 var(--mm-sp-5); }
</style>
