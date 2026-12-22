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
  <div class="mm-page">
    <RouterLink :to="{ name: 'mates' }" class="small text-secondary d-inline-block mb-3 text-decoration-none"><i class="bi bi-chevron-left" aria-hidden="true"></i> 동행 모집</RouterLink>
    <MatePostView :post-id="postId" :match-result-id="resultId" />
  </div>
</template>
