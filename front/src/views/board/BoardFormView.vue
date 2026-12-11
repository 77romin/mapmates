<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

// /board/write?type=FREE (새 글) 와 /board/:id/edit (수정) 이 함께 쓰는 화면
const props = defineProps({ id: { type: String, default: null } })
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const form = reactive({ type: route.query.type === 'NOTICE' ? 'NOTICE' : 'FREE', title: '', content: '' })
const error = ref('')
const saving = ref(false)
const ready = ref(!props.id)

const heading = computed(() => (props.id ? '게시글 수정' : form.type === 'NOTICE' ? '공지 작성' : '글쓰기'))

watch(
  () => props.id,
  async (id) => {
    if (!id) return
    try {
      const post = await http.get(`/boards/${id}`)
      if (auth.member?.id !== post.memberId && !auth.isAdmin) return router.replace({ name: 'board-detail', params: { id } })
      Object.assign(form, { type: post.type, title: post.title, content: post.content })
      ready.value = true
    } catch (e) {
      error.value = e.message
    }
  },
  { immediate: true },
)
// 공지는 관리자만 쓴다
if (!props.id && form.type === 'NOTICE' && !auth.isAdmin) form.type = 'FREE'

async function submit() {
  if (!form.title.trim() || !form.content.trim()) return (error.value = '제목과 내용을 모두 입력해 주세요.')
  saving.value = true
  try {
    const saved = props.id
      ? await http.put(`/boards/${props.id}`, { title: form.title, content: form.content })
      : await http.post('/boards', { type: form.type, title: form.title, content: form.content })
    router.replace({ name: 'board-detail', params: { id: saved.id } })
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
const cancel = () => router.back()
</script>

<template>
  <div class="mm-page">
    <h1 class="h3 mm-title mb-3">커뮤니티</h1>
    <form v-if="ready" class="mm-card p-4" novalidate @submit.prevent="submit">
      <h2 class="h5 mm-title mb-3">{{ heading }}</h2>
      <label class="form-label small fw-semibold" for="bTitle">제목</label>
      <input id="bTitle" v-model="form.title" class="form-control mb-3" maxlength="200" />
      <label class="form-label small fw-semibold" for="bContent">내용</label>
      <textarea id="bContent" v-model="form.content" class="form-control mb-3" rows="10"></textarea>
      <div v-if="error" class="alert alert-danger py-2 small" role="alert">{{ error }}</div>
      <div class="d-flex gap-2 justify-content-end">
        <button type="button" class="btn btn-light" @click="cancel">취소</button>
        <button class="btn btn-coral" :disabled="saving">{{ props.id ? '수정 완료' : '등록' }}</button>
      </div>
    </form>
    <div v-else-if="error" class="mm-card mm-empty"><i class="bi bi-exclamation-circle"></i>{{ error }}</div>
    <div v-else class="mm-card p-4" role="status" aria-busy="true" aria-label="불러오는 중"><div v-for="n in 3" :key="n" class="mm-skel mm-skel-line my-3" aria-hidden="true"></div></div>
  </div>
</template>
