<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const props = defineProps({ id: { type: String, required: true } }) // 라우트 params 를 props 로 받는다
const auth = useAuthStore()
const router = useRouter()
const post = ref(null)
const error = ref('')
const comment = ref('')

const canEdit = computed(() => post.value && (auth.member?.id === post.value.memberId || auth.isAdmin))
const listRoute = computed(() => ({ name: 'board', query: { type: post.value?.type || 'NOTICE' } }))

async function load() {
  error.value = ''
  post.value = null
  try {
    post.value = await http.get(`/boards/${props.id}`)
  } catch (e) {
    error.value = e.message
  }
}
watch(() => props.id, load, { immediate: true })

// 목록에서 들어왔으면 뒤로 가기(보던 페이지 유지), 주소로 바로 들어왔으면 해당 게시판 목록으로
function back() {
  const prev = window.history.state?.back || ''
  if (prev === '/board' || prev.startsWith('/board?')) router.back()
  else router.push(listRoute.value)
}

async function remove() {
  if (!confirm('게시글을 삭제할까요?')) return
  try {
    await http.delete(`/boards/${post.value.id}`)
    router.replace(listRoute.value)
  } catch (e) {
    alert(e.message)
  }
}
async function addComment() {
  if (!comment.value.trim()) return
  try {
    post.value = await http.post(`/boards/${post.value.id}/comments`, { content: comment.value })
    comment.value = ''
  } catch (e) {
    alert(e.message)
  }
}
async function removeComment(c) {
  if (!confirm('댓글을 삭제할까요?')) return
  try {
    await http.delete(`/boards/comments/${c.id}`)
    post.value.comments = post.value.comments.filter((x) => x.id !== c.id)
  } catch (e) {
    alert(e.message)
  }
}
</script>

<template>
  <div class="mm-page">
    <h1 class="h3 mm-title mb-3">커뮤니티</h1>
    <div v-if="error" class="mm-card mm-empty"><i class="bi bi-exclamation-circle"></i>{{ error }}<br /><RouterLink :to="{ name: 'board' }" class="btn btn-sm btn-light mt-2">목록으로</RouterLink></div>
    <div v-else-if="!post" class="mm-card p-4" role="status" aria-busy="true" aria-label="게시글을 불러오는 중"><div v-for="n in 4" :key="n" class="mm-skel mm-skel-line my-3" aria-hidden="true"></div></div>
    <article v-else class="mm-card p-4">
      <button class="btn btn-sm btn-light mb-3" @click="back"><i class="bi bi-arrow-left" aria-hidden="true"></i> 목록</button>
      <h2 class="h4 mm-title">{{ post.title }}</h2>
      <p class="small text-secondary border-bottom pb-3">{{ post.writerName }} · {{ post.createdAt }} · 조회 {{ post.hit }}</p>
      <div class="pre-line mb-4 content">{{ post.content }}</div>
      <div v-if="canEdit" class="d-flex gap-2 mb-4">
        <RouterLink :to="{ name: 'board-edit', params: { id: post.id } }" class="btn btn-sm btn-outline-coral">수정</RouterLink>
        <button class="btn btn-sm btn-light text-danger" @click="remove">삭제</button>
      </div>
      <h3 class="h6 fw-bold">댓글 {{ post.comments?.length || 0 }}</h3>
      <div v-for="c in post.comments" :key="c.id" class="border-top py-2 d-flex gap-2">
        <div class="flex-grow-1"><div class="small"><strong>{{ c.writerName }}</strong> <span class="text-secondary">{{ c.createdAt }}</span></div><div class="pre-line">{{ c.content }}</div></div>
        <button v-if="auth.member?.id === c.memberId || auth.isAdmin" class="btn btn-sm btn-light align-self-start" aria-label="댓글 삭제" @click="removeComment(c)"><i class="bi bi-x-lg" aria-hidden="true"></i></button>
      </div>
      <form v-if="auth.isLogin" class="input-group mt-2" @submit.prevent="addComment">
        <input v-model="comment" class="form-control" maxlength="1000" placeholder="댓글을 남겨 보세요" aria-label="댓글 입력" />
        <button class="btn btn-coral" :disabled="!comment.trim()">등록</button>
      </form>
      <p v-else class="small text-secondary mt-2 mb-0"><RouterLink :to="{ name: 'login', query: { redirect: `/board/${post.id}` } }">로그인</RouterLink>하면 댓글을 쓸 수 있습니다.</p>
    </article>
  </div>
</template>

<style scoped>
.content { min-height: 120px; line-height: 1.7; }
</style>
