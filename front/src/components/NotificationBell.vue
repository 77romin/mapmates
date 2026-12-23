<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { memberApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

/**
 * 머리 줄의 종 아이콘. 서버가 최근 댓글·동행 요청을 모아 주고(알림 테이블 없음),
 * 어디까지 봤는지는 이 브라우저에 회원별로 기억한다. 목록을 열면 모두 읽은 것으로 본다.
 */
const auth = useAuthStore()
const route = useRoute()

const items = ref([])
const open = ref(false)
const seenAt = ref('')
const root = ref(null)
const button = ref(null)
const POLL_MS = 60_000
let timer = null

const seenKey = computed(() => `mm_noti_seen_${auth.member?.id}`)
const unread = computed(() => items.value.filter((n) => n.createdAt > seenAt.value).length)

const TEXT = {
  COMMENT: (n) => `${n.actorNickname}님이 내 모집글에 댓글을 남겼어요.`,
  REPLY: (n) => `${n.actorNickname}님이 내 댓글에 답글을 남겼어요.`,
  REQUEST: (n) => `${n.actorNickname}님이 동행을 요청했어요.`,
  ACCEPTED: (n) => `${n.actorNickname}님이 동행 요청을 수락했어요.`,
  REJECTED: (n) => `${n.actorNickname}님이 동행 요청을 거절했어요.`,
}
const ICON = { COMMENT: 'bi-chat-dots', REPLY: 'bi-reply', REQUEST: 'bi-person-plus', ACCEPTED: 'bi-check-circle', REJECTED: 'bi-x-circle' }

function target(n) {
  if (n.type === 'REQUEST') return { name: 'companions' }
  if (n.type === 'ACCEPTED' || n.type === 'REJECTED') return { name: 'companions', query: { tab: 'sent' } }
  return { name: 'mate-detail', params: { postId: n.postId } }
}

function ago(iso) {
  const min = Math.floor((Date.now() - new Date(iso)) / 60000)
  if (min < 1) return '방금'
  if (min < 60) return `${min}분 전`
  if (min < 60 * 24) return `${Math.floor(min / 60)}시간 전`
  return `${Math.floor(min / 60 / 24)}일 전`
}

async function load() {
  if (!auth.isLogin || auth.needsSignup) return
  try {
    items.value = (await memberApi.notifications()).items
  } catch {
    // 알림은 보조 기능이라 실패해도 조용히 넘어간다
  }
}

function markRead() {
  const newest = items.value[0]?.createdAt
  if (newest && newest > seenAt.value) {
    seenAt.value = newest
    localStorage.setItem(seenKey.value, newest)
  }
}

async function toggle() {
  open.value = !open.value
  if (open.value) {
    await load()
    markRead()
  }
}
function close(focus = false) {
  if (!open.value) return
  open.value = false
  if (focus) button.value?.focus()
}
function onDocClick(e) {
  if (open.value && !root.value?.contains(e.target)) close()
}

watch(seenKey, (key) => (seenAt.value = localStorage.getItem(key) || ''), { immediate: true })
watch(() => route.fullPath, () => {
  close()
  load()
})
onMounted(() => {
  load()
  timer = setInterval(() => document.visibilityState === 'visible' && load(), POLL_MS)
  document.addEventListener('click', onDocClick)
})
onBeforeUnmount(() => {
  clearInterval(timer)
  document.removeEventListener('click', onDocClick)
})
</script>

<template>
  <div ref="root" class="bell" @keydown.esc="close(true)">
    <button ref="button" type="button" class="bell-btn" :aria-expanded="open" aria-controls="mm-noti"
      :aria-label="unread ? `알림 ${unread}개 새로 옴` : '알림'" @click="toggle">
      <i class="bi" :class="unread ? 'bi-bell-fill' : 'bi-bell'" aria-hidden="true"></i>
      <span v-if="unread" class="badge-count" aria-hidden="true">{{ unread > 9 ? '9+' : unread }}</span>
    </button>
    <section v-if="open" id="mm-noti" class="pop" aria-label="알림">
      <header class="pop-head">알림 <span>최근 14일</span></header>
      <p v-if="!items.length" class="empty">
        <i class="bi bi-bell-slash" aria-hidden="true"></i>
        아직 알림이 없어요.<br />내 모집글에 댓글이나 동행 요청이 오면 여기에 보여요.
      </p>
      <ul v-else class="list-unstyled m-0">
        <li v-for="n in items" :key="n.id">
          <RouterLink :to="target(n)" class="item" @click="close()">
            <i class="bi" :class="[ICON[n.type], n.type.toLowerCase()]" aria-hidden="true"></i>
            <span class="body">
              <span class="what">{{ TEXT[n.type](n) }}</span>
              <span v-if="n.preview" class="preview">“{{ n.preview }}”</span>
              <span class="meta"><span class="text-truncate">{{ n.postTitle }}</span> · {{ ago(n.createdAt) }}</span>
            </span>
          </RouterLink>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.bell { position: relative; }
.bell-btn { position: relative; display: grid; place-items: center; width: 40px; height: 40px; border-radius: 50%;
  color: var(--mm-ink); font-size: 20px; background: none; border: 0; }
.bell-btn:hover, .bell-btn[aria-expanded='true'] { background: var(--mm-surface); }
.bell-btn:focus-visible { outline: 3px solid var(--mm-coral); outline-offset: 2px; }
.badge-count { position: absolute; top: 3px; right: 1px; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px;
  background: var(--mm-coral); color: #fff; font-size: 11px; font-weight: 800; line-height: 18px; text-align: center;
  box-shadow: 0 0 0 2px var(--mm-bg); }
.pop { position: absolute; top: calc(100% + 10px); right: -8px; z-index: 1050; width: min(360px, calc(100vw - 24px));
  max-height: min(70vh, 480px); overflow-y: auto; background: var(--mm-bg); border-radius: var(--mm-r-lg);
  box-shadow: var(--mm-shadow-2); border: 1px solid var(--mm-line); white-space: normal; }
.pop-head { position: sticky; top: 0; padding: 14px 18px 10px; background: var(--mm-bg); font-weight: 800;
  border-bottom: 1px solid var(--mm-line); }
.pop-head span { margin-left: 6px; font-weight: 500; font-size: 12px; color: var(--mm-muted); }
.empty { margin: 0; padding: 28px 20px; text-align: center; color: var(--mm-muted); font-size: var(--mm-fs-sm); line-height: 1.6; }
.empty i { display: block; font-size: 26px; margin-bottom: 6px; }
.item { display: flex; gap: 12px; padding: 12px 18px; color: var(--mm-ink); text-decoration: none; }
.item:hover, .item:focus-visible { background: var(--mm-surface); }
li + li .item { border-top: 1px solid var(--mm-line); }
.item > i { flex: none; width: 32px; height: 32px; display: grid; place-items: center; border-radius: 50%;
  background: var(--mm-coral-tint); color: var(--mm-coral-dark); font-size: 15px; }
.item > i.accepted { background: #e5f6ee; color: #1b7a4b; }
.item > i.rejected { background: var(--mm-surface); color: var(--mm-muted); }
.body { min-width: 0; display: flex; flex-direction: column; gap: 3px; font-size: 14px; line-height: 1.45; }
.what { font-weight: 650; }
.preview { color: var(--mm-ink); opacity: .8; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.meta { display: flex; gap: 4px; color: var(--mm-muted); font-size: 12px; min-width: 0; white-space: nowrap; }
@media (max-width: 1199px) {
  .pop { position: fixed; top: calc(var(--mm-nav-h) + 6px); right: 12px; }
}
</style>
