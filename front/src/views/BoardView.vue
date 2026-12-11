<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

// 커뮤니티 목록. 상세·글쓰기는 views/board/ 의 별도 라우트로 나뉘어 있다.
// 목록 상태(게시판 종류·페이지·검색어)는 주소의 query 에 둔다. 상세에서 뒤로 가면 보던 페이지로 돌아온다.
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const size = 10

const type = computed(() => (route.query.type === 'FREE' ? 'FREE' : 'NOTICE'))
const page = computed(() => Math.max(1, Number(route.query.page) || 1))
const keyword = ref(route.query.keyword || '')
const items = ref([])
const total = ref(0)
const loading = ref(false)
const error = ref('')

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))
const canWrite = computed(() => type.value === 'FREE' || auth.isAdmin)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await http.get('/boards', { params: { type: type.value, keyword: route.query.keyword || undefined, page: page.value, size } })
    items.value = res.items
    total.value = res.total
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
watch(() => [route.query.type, route.query.page, route.query.keyword], load, { immediate: true })

const go = (q) => router.push({ name: 'board', query: { type: type.value, ...q } })
const setType = (t) => {
  keyword.value = ''
  router.push({ name: 'board', query: { type: t } })
}
const search = () => go({ keyword: keyword.value || undefined, page: undefined })
const open = (id) => router.push({ name: 'board-detail', params: { id } })
const write = () => router.push({ name: 'board-write', query: { type: type.value } })
</script>

<template>
  <div class="mm-page">
    <h1 class="h3 mm-title mb-3">커뮤니티</h1>
    <ul class="nav nav-pills mb-3" role="tablist">
      <li class="nav-item"><button class="nav-link" :class="{ active: type === 'NOTICE' }" role="tab" :aria-selected="type === 'NOTICE'" @click="setType('NOTICE')">공지사항</button></li>
      <li class="nav-item"><button class="nav-link" :class="{ active: type === 'FREE' }" role="tab" :aria-selected="type === 'FREE'" @click="setType('FREE')">공유 게시판</button></li>
    </ul>

    <div class="mm-card">
      <div class="p-3 d-flex gap-2 border-bottom">
        <form class="input-group input-group-sm search" @submit.prevent="search">
          <input v-model.trim="keyword" class="form-control" placeholder="제목·내용 검색" aria-label="검색어" />
          <button class="btn btn-light border" aria-label="검색"><i class="bi bi-search" aria-hidden="true"></i></button>
        </form>
        <button v-if="canWrite" class="btn btn-sm btn-coral ms-auto flex-shrink-0" @click="write"><i class="bi bi-pencil me-1" aria-hidden="true"></i>글쓰기</button>
      </div>
      <div v-if="loading" class="p-3" role="status" aria-busy="true" aria-label="게시글을 불러오는 중"><div v-for="n in 6" :key="n" class="mm-skel mm-skel-line board-skel" aria-hidden="true"></div></div>
      <div v-else-if="error" class="mm-empty"><i class="bi bi-wifi-off"></i>{{ error }}</div>
      <div v-else-if="!items.length" class="mm-empty"><i class="bi bi-chat-square-text"></i>{{ route.query.keyword ? '검색 결과가 없습니다.' : '아직 게시글이 없습니다.' }}</div>
      <div v-else class="table-responsive">
        <table class="table table-hover align-middle mb-0">
          <thead class="small text-secondary"><tr><th scope="col" class="ps-3 num">번호</th><th scope="col">제목</th><th scope="col" class="d-none d-md-table-cell">작성자</th><th scope="col" class="d-none d-md-table-cell">작성일</th><th scope="col" class="num">조회</th></tr></thead>
          <tbody>
            <tr v-for="b in items" :key="b.id" role="button" tabindex="0" @click="open(b.id)" @keyup.enter="open(b.id)">
              <td class="ps-3 text-secondary">{{ b.id }}</td>
              <td><RouterLink :to="{ name: 'board-detail', params: { id: b.id } }" class="board-title" @click.stop>{{ b.title }}</RouterLink> <span v-if="b.commentCount" class="badge badge-soft ms-1"><i class="bi bi-chat me-1" aria-hidden="true"></i>{{ b.commentCount }}</span></td>
              <td class="d-none d-md-table-cell small">{{ b.writerName }}</td>
              <td class="d-none d-md-table-cell small text-secondary">{{ b.createdAt?.slice(0, 10) }}</td>
              <td class="small text-secondary">{{ b.hit }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <nav v-if="totalPages > 1" class="d-flex justify-content-center align-items-center gap-2 p-3" aria-label="페이지">
        <button class="btn btn-sm btn-light" :disabled="page <= 1" @click="go({ keyword: route.query.keyword, page: page - 1 })">이전</button>
        <span class="small">{{ page }} / {{ totalPages }}</span>
        <button class="btn btn-sm btn-light" :disabled="page >= totalPages" @click="go({ keyword: route.query.keyword, page: page + 1 })">다음</button>
      </nav>
    </div>
  </div>
</template>

<style scoped>
.search { max-width: 320px; }
.num { width: 70px; }
.board-title { font-weight: 600; color: var(--mm-ink); text-decoration: none; }
.board-title:hover { text-decoration: underline; }
.board-skel { height: 20px; margin: var(--mm-sp-4) 0; }
.table { --bs-table-hover-bg: var(--mm-surface); --bs-table-border-color: var(--mm-line); }
.table > :not(caption) > * > * { padding: var(--mm-sp-4) var(--mm-sp-3); }
.table thead th { font-weight: 600; }
</style>
