<script setup>
import { typeIcon, typeName } from '@/utils/place'

/**
 * 사진이 없는 장소의 분류별 기본 이미지.
 * 옅은 지도 격자 위에 흰 원과 유형 아이콘, 유형 이름을 둔다. (DESIGN.md: 흰 바탕, 네이비 아이콘, 그라데이션 없음)
 * compact: 높이가 낮은 자리(상세·팝업 머리)에서 아이콘과 이름을 가로로 놓는다.
 */
defineProps({
  contentTypeId: { type: Number, default: null },
  compact: { type: Boolean, default: false },
})
</script>

<template>
  <div class="place-cover" :class="{ compact }" role="img" :aria-label="`${typeName(contentTypeId)} 기본 이미지 (사진 없음)`">
    <span class="pc-mark"><i :class="['bi', typeIcon(contentTypeId)]" aria-hidden="true"></i></span>
    <span class="pc-name">{{ typeName(contentTypeId) }}</span>
  </div>
</template>

<style scoped>
.place-cover {
  width: 100%; height: 100%;
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: var(--mm-sp-2);
  background-color: var(--mm-surface);
  /* 지도 느낌의 옅은 격자와 길 한 줄 (SVG 패턴) */
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='48' height='48'%3E%3Cpath d='M0 24h48M24 0v48' stroke='%23ebebeb' stroke-width='1'/%3E%3C/svg%3E"),
    url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='240' height='240'%3E%3Cpath d='M-10 170 C60 120 110 210 250 90' fill='none' stroke='%23dddddd' stroke-width='6' stroke-linecap='round'/%3E%3C/svg%3E");
  background-size: 48px 48px, cover;
  background-position: center;
  color: var(--mm-ink);
}
.pc-mark { width: 56px; height: 56px; border-radius: 50%; background: #fff; box-shadow: var(--mm-shadow-1); display: inline-flex; align-items: center; justify-content: center; font-size: 1.5rem; color: var(--mm-ink); }
.pc-name { font-size: var(--mm-fs-xs); font-weight: 600; color: var(--mm-muted); background: #fff; border-radius: var(--mm-r-pill); padding: 2px 10px; }
.compact { flex-direction: row; gap: var(--mm-sp-3); }
.compact .pc-mark { width: 44px; height: 44px; font-size: 1.2rem; }
</style>
