<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { companionApi } from '@/api'
import BaseModal from '@/components/BaseModal.vue'

/** 완료한 동행 가운데 ids(applicationId)에 든 것을 보여 주는 팝업. 여행 지도와 여권 도장에서 쓴다. */
const props = defineProps({ title: { type: String, required: true }, ids: { type: Array, required: true } })
const emit = defineEmits(['close'])

const trips = ref(null)
const error = ref('')
const shown = computed(() => (trips.value || []).filter((t) => props.ids.includes(t.applicationId)))

async function load() {
  error.value = ''
  try {
    const all = []
    for (let page = 1; ; page++) {
      const res = await companionApi.list({ status: 'COMPLETED', page, size: 50 })
      all.push(...res.items)
      if (!res.items.length || all.length >= res.total) break
    }
    trips.value = all
  } catch (e) {
    error.value = e.message
  }
}
onMounted(load)

const tripDate = (t) => t.items.map((i) => i.startAt).filter(Boolean).sort()[0]?.slice(0, 10).replaceAll('-', '.') || ''
</script>

<template>
  <BaseModal class="trips-modal" :title="title" @close="emit('close')">
    <div v-if="error" role="alert">
      <p class="small">{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>
    <div v-else-if="!trips" class="mm-skel mm-skel-line" aria-busy="true"></div>
    <p v-else-if="!shown.length" class="small text-secondary mb-0">보여 줄 동행 기록이 없어요.</p>
    <ul v-else class="trips">
      <li v-for="t in shown" :key="t.applicationId">
        <RouterLink :to="{ name: 'mate-detail', params: { postId: t.postId } }">
          <span class="name">{{ t.postTitle }}</span>
          <span class="meta">{{ tripDate(t) }} · {{ t.counterpart.nickname }}님과 함께</span>
          <span class="meta">{{ t.items.map((i) => i.placeName).join(', ') }}</span>
        </RouterLink>
      </li>
    </ul>
  </BaseModal>
</template>

<style scoped>
.trips-modal { z-index: 2100; } /* 여권 연출(2000) 위에 뜬다 */
.trips { list-style: none; padding: 0; margin: 0; display: grid; gap: var(--mm-sp-2); max-height: 60vh; overflow-y: auto; }
.trips a { display: grid; gap: 2px; border: 1px solid var(--mm-line); border-radius: var(--mm-r-md); padding: var(--mm-sp-2) var(--mm-sp-3); text-decoration: none; }
.name { font-weight: 600; color: var(--mm-ink); }
.meta { font-size: var(--mm-fs-xs); color: var(--mm-muted); }
</style>
