<script setup>
/** 화면 맨 아래 푸터. 지도처럼 화면을 꽉 채우는 화면과 로그인·가입 화면에는 붙이지 않는다 (App.vue). */
const year = new Date().getFullYear()
</script>

<template>
  <footer class="site-footer">
    <div class="inner">
      <div class="brand">
        <strong>너랑 갈.지도</strong>
        <p>혼자 떠나도, 원하는 순간 함께. 여행 중 원하는 시간만 골라 동행을 찾아보세요.</p>
      </div>
      <nav aria-label="바로 가기">
        <RouterLink :to="{ name: 'mates' }">동행 모집</RouterLink>
        <RouterLink :to="{ name: 'mates-map' }">지도로 찾기</RouterLink>
        <RouterLink :to="{ name: 'match' }">동행 찾기</RouterLink>
        <RouterLink :to="{ name: 'plans' }">내 일정</RouterLink>
      </nav>
    </div>
    <div class="inner bottom">
      <span>© {{ year }} 너랑 갈.지도 · SSAFY 16기 서울 11반 김강민 · 마예은</span>
      <span>장소 정보·사진 © 한국관광공사 · 지도 © OpenStreetMap 기여자</span>
    </div>
  </footer>
</template>

<style scoped>
.site-footer { margin-top: 96px; padding: 40px 0 32px; background: var(--mm-surface); border-top: 1px solid var(--mm-line); color: var(--mm-muted); font-size: var(--mm-fs-sm); }
.inner { width: min(1200px, 92%); margin: 0 auto; display: flex; justify-content: space-between; gap: 24px; flex-wrap: wrap; }
.brand strong { color: var(--mm-ink); font-size: var(--mm-fs-md); }
.brand p { margin: 6px 0 0; }
nav { display: flex; gap: 20px; flex-wrap: wrap; align-items: flex-start; }
nav a { color: var(--mm-text); text-decoration: none; font-weight: 600; }
nav a:hover { color: var(--mm-coral-dark); }
.bottom { margin-top: 28px; padding-top: 20px; border-top: 1px solid var(--mm-line); font-size: var(--mm-fs-xs); }
@media (max-width: 575.98px) {
  .site-footer { margin-top: 64px; padding: 32px 0 28px; }
  .inner { flex-direction: column; gap: 16px; }
  .bottom { gap: 6px; }
}
</style>
