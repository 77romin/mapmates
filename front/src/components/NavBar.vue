<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useDraftStore } from '@/stores/draft'

const auth = useAuthStore()
const draft = useDraftStore()
const router = useRouter()
const route = useRoute()

const menus = [
  { to: '/', label: '홈', icon: 'bi-house-door' },
  { to: '/explore', label: '지도 탐색', icon: 'bi-map' },
  { to: '/plans', label: '내 플랜', icon: 'bi-signpost-2' },
  { to: '/mates', label: '메이트', icon: 'bi-people' },
  { to: '/culture', label: '공연·행사', icon: 'bi-ticket-perforated' },
  { to: '/hotplaces', label: '핫플', icon: 'bi-camera' },
  { to: '/board', label: '커뮤니티', icon: 'bi-chat-square-text' },
  { to: '/news', label: '뉴스', icon: 'bi-newspaper' },
]

// 줄어드는 헤더: 조금이라도 내려가면 낮아지고 그림자가 생긴다
const small = ref(false)
const onScroll = () => (small.value = window.scrollY > 16)
onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  onScroll()
})
onBeforeUnmount(() => window.removeEventListener('scroll', onScroll))

async function logout() {
  await auth.logout()
  router.push('/')
}
</script>

<template>
  <nav class="navbar navbar-expand-lg fixed-top mm-nav" :class="{ small, dark: route.name === 'home' }" aria-label="주 메뉴">
    <div class="container-fluid px-3">
      <RouterLink class="navbar-brand mm-brand" to="/" aria-label="너랑 갈.지도 홈">
        <img src="/logo-wordmark.png" alt="너랑 갈.지도" class="brand-img" />
      </RouterLink>
      <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#mmNav" aria-controls="mmNav" aria-expanded="false" aria-label="메뉴 열기">
        <span class="navbar-toggler-icon"></span>
      </button>
      <div id="mmNav" class="collapse navbar-collapse">
        <ul class="navbar-nav me-auto">
          <li v-for="m in menus" :key="m.to" class="nav-item">
            <RouterLink class="nav-link" :to="m.to" active-class="active" :exact-active-class="m.to === '/' ? 'active' : ''">
              <i :class="['bi', m.icon, 'me-2', 'd-lg-none']" aria-hidden="true"></i>{{ m.label }}
            </RouterLink>
          </li>
        </ul>
        <div class="d-flex align-items-center gap-2 py-2 py-lg-0">
          <RouterLink to="/plans/new" class="btn btn-sm mm-btn-quiet position-relative">
            <i class="bi bi-bag me-1" aria-hidden="true"></i>담은 장소
            <span v-if="draft.count" class="badge rounded-pill mm-count ms-1">{{ draft.count }}</span>
          </RouterLink>
          <template v-if="auth.isLogin">
            <RouterLink v-if="auth.isAdmin" to="/admin" class="btn btn-sm btn-light" active-class="bg-ink"><i class="bi bi-gear me-1" aria-hidden="true"></i>관리자</RouterLink>
            <RouterLink to="/mypage" class="btn btn-sm btn-light">{{ auth.member.name }}님</RouterLink>
            <button class="btn btn-sm btn-link text-secondary text-decoration-none" @click="logout">로그아웃</button>
          </template>
          <template v-else>
            <RouterLink to="/login" class="btn btn-sm btn-coral">로그인</RouterLink>
            <RouterLink to="/join" class="btn btn-sm btn-link text-secondary text-decoration-none">회원가입</RouterLink>
          </template>
        </div>
      </div>
    </div>
  </nav>
</template>

<style scoped>
.mm-nav { background: #fff; border-bottom: 1px solid var(--mm-line); min-height: var(--mm-nav-h); }
.mm-brand { padding: 0; margin-right: 14px; }
.brand-img { height: 30px; width: auto; display: block; }
.nav-link { font-weight: 600; color: var(--mm-muted); border-radius: var(--mm-r-sm); padding-inline: 14px !important; }
.nav-link:hover { color: var(--mm-ink); }
.mm-count { background: var(--mm-coral-dark); color: #fff; }
.nav-link.active { color: var(--mm-ink); }
/* 홈: 왼쪽 메뉴와 이어지는 네이비 상단 바 */
.mm-nav.dark { background: var(--mm-ink); border-bottom-color: var(--mm-ink); }
.mm-nav.dark .mm-brand { background: var(--mm-paper); border-radius: 10px; padding: 4px 10px; }
.mm-nav.dark .brand-img { height: 26px; }
.mm-nav.dark .nav-link { color: #c9cfdc; }
.mm-nav.dark .nav-link:hover, .mm-nav.dark .nav-link.active { color: #fff; }
.mm-nav.dark .btn-link { color: #c9cfdc !important; }
.mm-nav.dark .mm-btn-quiet { --bs-btn-color: #fff; --bs-btn-bg: transparent; --bs-btn-border-color: rgba(255, 255, 255, 0.3); --bs-btn-hover-color: #fff; --bs-btn-hover-bg: rgba(255, 255, 255, 0.08); --bs-btn-hover-border-color: #fff; }
.mm-nav.dark .navbar-toggler-icon { filter: invert(1); }
.mm-nav.dark .navbar-collapse.show, .mm-nav.dark .navbar-collapse.collapsing { background: var(--mm-ink); }
</style>
