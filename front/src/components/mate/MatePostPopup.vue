<script setup>
import { onBeforeUnmount, onMounted } from 'vue'
import MatePostView from '@/components/mate/MatePostView.vue'

/** 추천 결과에서 여는 모집글 팝업 (S21). 화면을 떠나지 않고 보고 바로 요청한다. 댓글은 전체 화면(S04)에서 본다. */
defineProps({
  postId: { type: Number, required: true },
  matchResultId: { type: Number, default: null },
})
const emit = defineEmits(['close'])
const onKey = (e) => e.key === 'Escape' && emit('close')
onMounted(() => document.addEventListener('keydown', onKey))
onBeforeUnmount(() => document.removeEventListener('keydown', onKey))
</script>

<template>
  <div class="mm-modal" @mousedown.self="emit('close')">
    <div class="mm-modal-body wide" role="dialog" aria-modal="true" aria-label="추천 모집글">
      <div class="d-flex justify-content-between align-items-center gap-3 mb-3">
        <RouterLink :to="{ name: 'mate-detail', params: { postId }, query: matchResultId ? { resultId: matchResultId } : {} }" class="small">
          모집글 전체 화면으로 보기 <i class="bi bi-box-arrow-up-right" aria-hidden="true"></i>
        </RouterLink>
        <button type="button" class="btn-close" aria-label="닫기" @click="emit('close')"></button>
      </div>
      <MatePostView :post-id="postId" :match-result-id="matchResultId" compact />
    </div>
  </div>
</template>

<style scoped>
.wide { max-width: 760px; }
</style>
