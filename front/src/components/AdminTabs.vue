<script setup>
/** 관리자 화면 사이를 오가는 탭. 메뉴(NavBar)는 그대로 두고 관리자 화면 안에서만 보인다. */
const TABS = [
  { to: '/admin/reports', label: '신고 관리' },
  { to: '/admin/batch', label: '배치 관리' },
]
</script>

<template>
  <nav class="d-flex gap-2 mb-4" aria-label="관리자 메뉴">
    <RouterLink v-for="t in TABS" :key="t.to" :to="t.to" class="btn btn-sm rounded-pill mm-btn-quiet" active-class="bg-ink">{{ t.label }}</RouterLink>
  </nav>
</template>
