<script setup>
import MemberChip from '@/components/MemberChip.vue'
import { applicationStatusLabel } from '@/utils/codes'
import { formatDate, formatRange, zoneCity } from '@/utils/format'
import { formatUtc } from '@/utils/trip'

defineProps({
  entry: { type: Object, required: true },
  sent: Boolean,
})
</script>

<template>
  <li class="companion">
    <header>
      <MemberChip :member="entry.counterpart" :link="!sent" />
      <span v-if="entry.role" class="role">{{ entry.role === 'HOST' ? '내가 모집' : '내가 요청' }}</span>
      <span class="status" :class="entry.status">{{ applicationStatusLabel(entry.status) }}</span>
    </header>
    <h2>
      <RouterLink :to="{ name: 'mate-detail', params: { postId: entry.postId } }">
        {{ entry.postTitle }} <i class="bi bi-chevron-right" aria-hidden="true"></i>
      </RouterLink>
    </h2>
    <div v-if="entry.planItemIds" class="facts">
      <span>고른 일정 {{ entry.planItemIds.length }}개</span>
      <span>{{ sent ? formatUtc(entry.createdAt) : formatDate(entry.createdAt) }} 요청</span>
      <span v-if="entry.match" class="score">
        <i class="bi bi-stars" aria-hidden="true"></i>
        <template v-if="sent">추천에서 보냄</template>
        <template v-if="entry.match.scoreFinal != null"> 취향 일치 {{ Math.round(entry.match.scoreFinal * 100) }}점</template>
        <template v-else-if="!sent">적합도 정보 부족</template>
      </span>
    </div>
    <ol v-if="entry.items?.length" class="itinerary list-unstyled">
      <li v-for="it in entry.items" :key="it.planItemId">
        <strong>{{ it.placeName }}</strong>
        <span>{{ formatRange(it.startAt, it.endAt) }}<template v-if="it.timeZone"> · {{ zoneCity(it.timeZone) }} 시각</template></span>
      </li>
    </ol>
    <blockquote v-if="!sent && entry.message">
      <strong>{{ entry.counterpart.nickname }}님이 남긴 말</strong>
      <div>{{ entry.message }}</div>
    </blockquote>
    <slot />
    <footer v-if="$slots.actions"><slot name="actions" /></footer>
  </li>
</template>

<style scoped>
.companion { display: flex; flex-direction: column; min-width: 0; padding: 24px 26px; border: 1px solid var(--mm-line); border-radius: 20px; box-shadow: 0 4px 18px #1f2a4408; overflow-wrap: anywhere; }
header, footer, .facts { display: flex; align-items: center; gap: 10px; }
header { margin-bottom: 20px; }
header > :first-child { margin-right: auto; }
.role, .status { flex: none; font-size: 14px; color: var(--mm-muted); }
.status { padding: 6px 12px; background: var(--mm-surface); border-radius: 20px; font-weight: 700; }
.PENDING { color: var(--mm-coral-dark); background: var(--mm-coral-tint); }
.ACCEPTED, .COMPLETED { color: #096f72; background: var(--mm-route-tint); }
h2 { font-size: 23px; line-height: 1.35; letter-spacing: -.035em; font-weight: 750; margin: 0; }
h2 a { color: inherit; text-decoration: none; }
h2 a:hover { text-decoration: underline; }
h2 i { font-size: 15px; vertical-align: middle; }
.facts { flex-wrap: wrap; font-size: 14px; color: var(--mm-muted); margin-top: 8px; gap: 5px 14px; }
.score { font-weight: 650; color: var(--mm-coral-dark); }
.itinerary { margin: 20px 0 0; }
.itinerary li { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: baseline; gap: 2px 10px; padding-left: 22px; position: relative; }
.itinerary li:not(:last-child) { padding-bottom: 12px; }
.itinerary li::before { content: ''; position: absolute; left: 1px; top: 7px; width: 11px; height: 11px; border: 3px solid var(--mm-route); background: white; border-radius: 50%; }
.itinerary li:not(:last-child)::after { content: ''; position: absolute; left: 6px; top: 19px; bottom: -6px; border-left: 1px dashed var(--mm-route); }
.itinerary span { color: var(--mm-muted); font-size: 14px; }
blockquote { padding: 15px 18px; border-radius: 4px 16px 16px; margin: 18px 0 0; background: var(--mm-surface); font-size: 15px; white-space: pre-line; }
blockquote strong { display: block; color: var(--mm-muted); font-size: 13px; margin-bottom: 4px; }
footer { flex-wrap: wrap; justify-content: flex-end; margin-top: auto; padding-top: 20px; }
footer:empty { display: none; }
footer :slotted(.btn) { font-size: 15px; font-weight: 650; padding: 10px 20px; border-radius: 12px; }
footer :slotted(.btn-link) { font-weight: 500; padding-inline: 4px; text-decoration: none; font-size: 14px; }
@media (max-width: 600px) {
  .companion { padding: 18px 16px; }
  header { gap: 6px; margin-bottom: 15px; }
  .status, .role { font-size: 13px; }
  .status { padding: 5px 9px; }
  h2 { font-size: 20px; }
  .itinerary span { width: 100%; font-size: 13px; }
  footer { gap: 6px; }
  footer :slotted(.btn:not(.btn-link)) { padding-inline: 13px; font-size: 14px; }
}
</style>
