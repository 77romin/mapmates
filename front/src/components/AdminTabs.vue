<script setup>
/** 관리자 화면 사이를 오가는 탭. */
const TABS = [
  { to: '/admin/reports', label: '신고' },
  { to: '/admin/reviews', label: '평가' },
  { to: '/admin/mileage', label: '마일리지' },
  { to: '/admin/batch', label: '배치' },
]
</script>

<template>
  <nav class="tabs mb-4" aria-label="관리자 메뉴">
    <RouterLink v-for="t in TABS" :key="t.to" :to="t.to" class="tab" active-class="on">{{ t.label }}</RouterLink>
  </nav>
</template>

<style scoped>
.tabs { display: flex; gap: var(--mm-sp-4); border-bottom: 1px solid var(--mm-line); }
.tab { padding: var(--mm-sp-2) var(--mm-sp-1); font-weight: 600; color: var(--mm-muted); text-decoration: none; border-bottom: 2px solid transparent; margin-bottom: -1px; }
.tab:hover { color: var(--mm-ink); }
.tab.on { color: var(--mm-ink); border-bottom-color: var(--mm-coral); }
</style>
