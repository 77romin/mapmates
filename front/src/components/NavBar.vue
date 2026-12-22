<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AvatarImage from '@/components/AvatarImage.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const menus = computed(() => [
  { to: '/', label: '홈', icon: 'bi-house-door', show: true },
  { to: '/mates', label: '동행 모집', icon: 'bi-signpost-2', show: true },
  { to: '/plans', label: '내 일정', icon: 'bi-calendar2-week', show: auth.isLogin && !auth.needsSignup },
  { to: '/match', label: '동행 찾기', icon: 'bi-search-heart', show: auth.isLogin && !auth.needsSignup },
  { to: '/companions', label: '동행 관리', icon: 'bi-people', show: auth.isLogin && !auth.needsSignup },
  { to: '/passport', label: '여행 여권', icon: 'bi-passport', show: auth.isLogin && !auth.needsSignup },
  { to: '/admin', label: '관리자', icon: 'bi-shield-check', show: auth.isAdmin },
].filter((m) => m.show))

// 좁은 화면의 메뉴 펼침. 화면을 옮기면 닫는다.
const open = ref(false)
watch(() => route.fullPath, () => (open.value = false))

async function logout() {
  await auth.logout()
  router.push('/')
}
</script>

<template>
  <nav class="navbar navbar-expand-lg fixed-top mm-nav" aria-label="주 메뉴">
    <div class="container-fluid px-3">
      <RouterLink class="navbar-brand mm-brand" to="/" aria-label="너랑 갈.지도 홈">
        <img src="/logo-wordmark.png" alt="너랑 갈.지도" class="brand-img" />
      </RouterLink>
      <button class="navbar-toggler" type="button" aria-controls="mmNav" :aria-expanded="open" aria-label="메뉴 열기" @click="open = !open">
        <span class="navbar-toggler-icon"></span>
      </button>
      <div id="mmNav" class="collapse navbar-collapse" :class="{ show: open }">
        <ul class="navbar-nav me-auto">
          <li v-for="m in menus" :key="m.to" class="nav-item">
            <RouterLink class="nav-link" :to="m.to" active-class="active" :exact-active-class="m.to === '/' ? 'active' : ''">
              <i :class="['bi', m.icon, 'me-2', 'd-lg-none']" aria-hidden="true"></i>{{ m.label }}
            </RouterLink>
          </li>
        </ul>
        <div class="d-flex align-items-center gap-2 py-2 py-lg-0">
          <template v-if="auth.isLogin">
            <RouterLink v-if="!auth.needsSignup" to="/mypage" class="btn btn-sm btn-light me-chip">
              <AvatarImage :url="auth.member.profileImageUrl" :name="auth.member.nickname" :size="24" />{{ auth.member.nickname }}님
            </RouterLink>
            <button type="button" class="btn btn-sm btn-link text-secondary text-decoration-none" @click="logout">로그아웃</button>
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
.mm-nav { background: var(--mm-bg); border-bottom: 1px solid var(--mm-line); min-height: var(--mm-nav-h); }
.mm-brand { padding: 0; margin-right: var(--mm-sp-4); }
.brand-img { height: 30px; width: auto; display: block; }
.nav-link { font-weight: 600; color: var(--mm-muted); border-radius: var(--mm-r-sm); padding-inline: var(--mm-sp-4) !important; }
.me-chip { display: inline-flex; align-items: center; gap: var(--mm-sp-2); }
.nav-link:hover, .nav-link.active { color: var(--mm-ink); }
</style>
