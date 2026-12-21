<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AvatarImage from '@/components/AvatarImage.vue'
import { memberApi } from '@/api'
import { useToastStore } from '@/stores/toast'
import { formatDate } from '@/utils/format'

/** 차단 목록과 차단 해제 (S23, G3, G4). */
const toast = useToastStore()
const SIZE = 10
const list = reactive({ page: 1, total: 0, items: [], loading: true, error: '' })
const pageCount = computed(() => Math.max(1, Math.ceil(list.total / SIZE)))
const busyId = ref(null)

async function load() {
  list.loading = true
  list.error = ''
  try {
    const res = await memberApi.blocks({ page: list.page, size: SIZE })
    list.items = res.items
    list.total = res.total
    // 마지막 쪽의 마지막 한 명을 풀었으면 앞쪽으로 간다
    if (!res.items.length && list.page > 1) {
      list.page -= 1
      await load()
    }
  } catch (e) {
    list.error = e.message
  } finally {
    list.loading = false
  }
}
onMounted(load)

async function unblock(member) {
  busyId.value = member.memberId
  try {
    await memberApi.unblock(member.memberId)
    toast.ok(`${member.nickname}님 차단을 풀었어요`)
    await load()
  } catch (e) {
    toast.error(e.message)
  } finally {
    busyId.value = null
  }
}
function goPage(page) {
  list.page = page
  load()
}
</script>

<template>
  <section class="mm-card p-4 mb-4" aria-labelledby="sec-blocks">
    <h2 id="sec-blocks" class="mm-title fs-5 mb-2">차단한 회원</h2>
    <p class="text-secondary small">차단한 회원과는 서로의 추천과 모집글에서 보이지 않아요.</p>

    <div v-if="list.loading && !list.items.length" aria-busy="true"><div class="mm-skel mm-skel-line w-50"></div></div>
    <p v-else-if="list.error" class="small text-danger mb-0" role="alert">{{ list.error }} <button type="button" class="btn btn-link btn-sm p-0" @click="load">다시 불러오기</button></p>
    <p v-else-if="!list.items.length" class="small text-secondary mb-0">차단한 회원이 없어요.</p>

    <ul v-else class="list-unstyled m-0">
      <li v-for="m in list.items" :key="m.memberId" class="row-item">
        <AvatarImage :url="m.profileImageUrl || ''" :name="m.nickname" :size="36" :off="m.withdrawn" />
        <div class="min-w-0 me-auto">
          <div class="name text-truncate">{{ m.nickname }}</div>
          <div class="when">{{ formatDate(m.blockedAt) }} 차단</div>
        </div>
        <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="busyId === m.memberId" @click="unblock(m)">차단 풀기</button>
      </li>
    </ul>

    <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-3" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page <= 1" @click="goPage(list.page - 1)">이전</button>
      <span class="small text-secondary">{{ list.page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page >= pageCount" @click="goPage(list.page + 1)">다음</button>
    </nav>
  </section>
</template>

<style scoped>
.row-item { display: flex; align-items: center; gap: var(--mm-sp-3); padding: var(--mm-sp-2) 0; border-top: 1px solid var(--mm-line); }
.row-item:first-child { border-top: 0; }
.name { font-weight: 600; color: var(--mm-ink); }
.when { font-size: var(--mm-fs-xs); color: var(--mm-muted); }
</style>
