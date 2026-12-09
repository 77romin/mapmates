<script setup>
// 관리자 화면 틀. 하위 메뉴는 /admin 아래 자식 라우트로 늘려 간다.
const menus = [{ to: { name: 'admin-batch' }, label: '배치 작업', icon: 'bi-clock-history' }]
</script>

<template>
  <div class="mm-page">
    <h1 class="h3 mm-title mb-1">관리자</h1>
    <p class="text-secondary mb-3">서비스 운영에 필요한 작업을 확인하고 실행합니다.</p>
    <nav class="d-flex flex-wrap gap-2 mb-4" aria-label="관리자 메뉴">
      <RouterLink v-for="m in menus" :key="m.label" :to="m.to" class="btn btn-sm rounded-pill btn-light border" active-class="bg-ink">
        <i :class="['bi', m.icon, 'me-1']" aria-hidden="true"></i>{{ m.label }}
      </RouterLink>
    </nav>
    <RouterView />
  </div>
</template>
