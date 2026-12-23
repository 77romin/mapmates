<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import MatePostView from '@/components/mate/MatePostView.vue'

/** 모집글 상세 (S04). 추천 결과에서 왔으면 주소의 resultId 를 요청에 함께 싣는다. */
const route = useRoute()
const postId = computed(() => Number(route.params.postId))
const resultId = computed(() => (route.query.resultId ? Number(route.query.resultId) : null))
</script>

<template>
  <div class="detail">
    <RouterLink :to="{ name: 'mates' }" class="back"><i class="bi bi-arrow-left" aria-hidden="true"></i> 동행 모집</RouterLink>
    <MatePostView :post-id="postId" :match-result-id="resultId" />
  </div>
</template>

<style scoped>
.detail { width: min(1200px, 92%); margin: 0 auto 64px; }
.back { display: inline-flex; align-items: center; gap: 8px; padding: 18px 0; color: var(--mm-muted); text-decoration: none; font-size: 15px; font-weight: 650; }
.back:hover { color: var(--mm-ink); }
</style>
