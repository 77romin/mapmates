<script setup>
import MemberChip from '@/components/MemberChip.vue'
import { ref } from 'vue'
import { imageUrl } from '@/api/http'
import { categoryLabel, formatDay, postStatusLabel, purposeLabel } from '@/utils/trip'

/** 모집글 카드 한 장 (C1 응답). 홈(S00)과 동행 모집(S01)이 같이 쓴다. 매칭 점수는 보이지 않는다 (D44). */
defineProps({ post: { type: Object, required: true } })
const broken = ref(false) // 사진을 못 불러오면 기본 그림을 보인다

function period(dates) {
  if (!dates?.length) return ''
  return dates.length === 1 ? formatDay(dates[0]) : `${formatDay(dates[0])} ~ ${formatDay(dates[dates.length - 1])}`
}
</script>

<template>
  <RouterLink :to="{ name: 'mate-detail', params: { postId: post.postId } }" class="mate-card mm-card">
    <div class="cover">
      <img v-if="post.coverImageUrl && !broken" :src="imageUrl(post.coverImageUrl)" alt="" loading="lazy" @error="broken = true" />
      <i v-else class="bi bi-map" aria-hidden="true"></i>
      <div class="pills">
        <span class="pill" :class="{ off: post.status !== 'OPEN' }">{{ postStatusLabel(post.status) }}</span>
        <span v-if="post.closingSoon && post.status === 'OPEN'" class="pill warn">마감 임박</span>
        <span v-if="post.partialAvailable" class="pill">부분 동행</span>
      </div>
    </div>
    <div class="body">
      <div class="kind">
        <span v-if="post.category">{{ categoryLabel(post.category) }}</span>
        <span v-if="post.purpose">{{ purposeLabel(post.purpose) }}</span>
      </div>
      <h3 class="title">{{ post.title }}</h3>
      <div class="meta">
        <span v-if="post.cityName"><i class="bi bi-geo-alt" aria-hidden="true"></i> {{ post.cityName }}</span>
        <span v-if="post.dates?.length"><i class="bi bi-calendar3" aria-hidden="true"></i> {{ period(post.dates) }}</span>
      </div>
      <div class="meta">
        <span>함께할 수 있는 일정 {{ post.openItemCount }}개</span>
        <span v-if="post.estimatedCostKrw != null">예상 {{ post.estimatedCostKrw.toLocaleString() }}원</span>
        <span v-if="post.commentCount"><i class="bi bi-chat" aria-hidden="true"></i> {{ post.commentCount }}</span>
      </div>
      <MemberChip :member="post.host" class="mt-3" />
    </div>
  </RouterLink>
</template>

<style scoped>
.mate-card { display: flex; flex-direction: column; overflow: hidden; text-decoration: none; color: inherit; height: 100%; transition: box-shadow 0.15s; }
.mate-card:hover { box-shadow: var(--mm-shadow-2); }
.mate-card:focus-visible { outline: 0; box-shadow: 0 0 0 0.2rem rgba(255, 107, 74, 0.3); }
.cover { position: relative; aspect-ratio: 16 / 10; background: var(--mm-surface); display: flex; align-items: center; justify-content: center; color: var(--mm-placeholder); font-size: 2rem; }
.cover img { width: 100%; height: 100%; object-fit: cover; }
.pills { position: absolute; top: var(--mm-sp-2); left: var(--mm-sp-2); display: flex; flex-wrap: wrap; gap: var(--mm-sp-1); }
.pill { background: #fff; color: var(--mm-ink); border-radius: var(--mm-r-pill); padding: 2px var(--mm-sp-2); font-size: var(--mm-fs-xs); font-weight: 700; box-shadow: var(--mm-shadow-1); }
.pill.off { color: var(--mm-muted); }
.pill.warn { color: var(--mm-coral-dark); }
.body { padding: var(--mm-sp-4); display: flex; flex-direction: column; flex: 1; }
.kind { display: flex; gap: var(--mm-sp-2); font-size: var(--mm-fs-xs); color: var(--mm-coral-dark); font-weight: 700; }
.title { font-size: var(--mm-fs-md); font-weight: 700; color: var(--mm-ink); margin: var(--mm-sp-1) 0 var(--mm-sp-2); }
.meta { display: flex; flex-wrap: wrap; gap: var(--mm-sp-1) var(--mm-sp-3); font-size: var(--mm-fs-sm); color: var(--mm-muted); }
@media (prefers-reduced-motion: reduce) { .mate-card { transition: none; } }
</style>
