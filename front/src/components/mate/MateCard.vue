<script setup>
import MemberChip from '@/components/MemberChip.vue'
import PostCover from '@/components/mate/PostCover.vue'
import { categoryLabel, formatDay, postStatusLabel, purposeLabel } from '@/utils/trip'

/** 모집글 카드 한 장 (C1 응답). 홈(S00)과 동행 모집(S01)이 같이 쓴다. 매칭 점수는 보이지 않는다 (D44). */
defineProps({ post: { type: Object, required: true }, featured: Boolean })

function period(dates) {
  if (!dates?.length) return ''
  return dates.length === 1 ? formatDay(dates[0]) : `${formatDay(dates[0])} ~ ${formatDay(dates[dates.length - 1])}`
}
</script>

<template>
  <RouterLink :to="{ name: 'mate-detail', params: { postId: post.postId } }" class="mate-card" :class="{ featured }">
    <div class="cover">
      <PostCover :url="post.coverImageUrl" :category="post.category" />
      <div class="tags">
        <span v-if="post.dates?.length">{{ period(post.dates) }}</span>
        <span v-if="post.status !== 'OPEN'">{{ postStatusLabel(post.status) }}</span>
        <span v-else-if="post.closingSoon" class="warn">마감 임박</span>
      </div>
    </div>
    <div class="body">
      <div class="place">
        <span v-if="post.cityName">{{ post.cityName }}</span>
        <span v-if="post.status === 'OPEN'">함께할 수 있는 일정 {{ post.openItemCount }}개</span>
        <span v-if="post.partialAvailable">부분 동행</span>
      </div>
      <h3>{{ post.title }}</h3>
      <div v-if="post.purpose || post.estimatedCostKrw != null || post.commentCount" class="details">
        <span v-if="post.purpose">{{ purposeLabel(post.purpose) }}</span>
        <span v-if="post.estimatedCostKrw != null">예상 {{ post.estimatedCostKrw.toLocaleString() }}원</span>
        <span v-if="post.commentCount"><i class="bi bi-chat" aria-hidden="true"></i> 댓글 {{ post.commentCount }}</span>
      </div>
      <div class="host">
        <MemberChip :member="post.host" />
        <span v-if="post.category">{{ categoryLabel(post.category) }}</span>
      </div>
      <div v-if="featured" class="more">일정 자세히 보기 <i class="bi bi-arrow-right" aria-hidden="true"></i></div>
    </div>
  </RouterLink>
</template>

<style scoped>
.mate-card { display: flex; flex-direction: column; height: 100%; text-decoration: none; color: var(--mm-ink); }
.mate-card:focus-visible { outline: 3px solid var(--mm-route); outline-offset: 4px; border-radius: 18px; }
.cover {
  position: relative; aspect-ratio: 1.62; overflow: hidden; border-radius: 18px;
  background: var(--mm-route-tint); color: var(--mm-route);
  display: grid; place-items: center; font-size: 2rem;
}
.cover .post-cover { position: absolute; inset: 0; }
.tags { position: absolute; inset: 14px 14px auto; display: flex; flex-wrap: wrap; gap: 6px; }
.tags span {
  background: white; color: var(--mm-ink); font-size: 14px; font-weight: 700;
  border-radius: 9px; padding: 6px 11px; box-shadow: 0 1px 6px #08162417;
}
.tags .warn, .more { color: var(--mm-coral-dark); }
.body { padding: 16px 2px 0; min-width: 0; display: flex; flex: 1; flex-direction: column; }
.place, .details { display: flex; flex-wrap: wrap; }
.place { color: #096f72; font-weight: 650; font-size: 15px; }
.place span + span::before, .details span + span::before { content: '·'; margin: 0 7px; }
h3 { font-size: 22px; font-weight: 750; letter-spacing: -.034em; line-height: 1.35; margin: 5px 0 10px; word-break: keep-all; overflow-wrap: anywhere; }
.details, .host { color: var(--mm-muted); font-size: 14px; }
.details { margin-bottom: 12px; }
.host { display: flex; gap: 12px; justify-content: space-between; align-items: center; margin-top: auto; }
.host > span { flex-shrink: 0; }
.more { font-weight: 700; margin-top: 20px; }
@media (min-width: 721px) {
  .featured { display: grid; grid-template-columns: 48% minmax(0,1fr); align-items: center; gap: 5%; }
  .featured .body { padding: 0; }
  .featured h3 { font-size: clamp(24px, 2.5vw, 31px); margin: 10px 0 16px; }
  .featured .details { font-size: 16px; margin-bottom: 20px; }
}
@media (max-width: 720px) {
  .cover { aspect-ratio: 1.8; border-radius: 15px; }
  .tags { inset: 12px 12px auto; }
  .tags span { font-size: 13px; }
  .body { padding-top: 13px; }
  h3 { font-size: 21px; }
  .place { font-size: 14px; }
}
@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .cover img { transition: transform .42s cubic-bezier(.2,.8,.2,1); }
  .mate-card:hover img { transform: scale(1.045); }
}
</style>
