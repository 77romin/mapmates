<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AvatarImage from '@/components/AvatarImage.vue'
import NotificationBell from '@/components/NotificationBell.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const menus = computed(() => [
  { to: '/', label: '홈', icon: 'bi-house-door', show: true },
  { to: '/mates', label: '동행 모집', icon: 'bi-signpost-2', show: true },
  { to: '/mates/map', label: '지도로 찾기', icon: 'bi-map', show: true },
  { to: '/plans', label: '내 일정', icon: 'bi-calendar2-week', show: auth.isLogin && !auth.needsSignup },
  { to: '/match', label: '동행 찾기', icon: 'bi-search-heart', show: auth.isLogin && !auth.needsSignup },
  { to: '/companions', label: '동행 관리', icon: 'bi-people', show: auth.isLogin && !auth.needsSignup },
  { to: '/passport', label: '여행 여권', icon: 'bi-passport', show: auth.isLogin && !auth.needsSignup },
  { to: '/admin', label: '관리자', icon: 'bi-shield-check', show: auth.isAdmin },
].filter((m) => m.show))

const current = computed(() => menus.value.findLast(({ to }) =>
  route.path === to || route.path.startsWith(to + '/')
)?.to)

// 좁은 화면의 메뉴 펼침. 화면을 옮기면 닫는다.
const open = ref(false)
const toggle = ref(null)
function dismiss() {
  if (!open.value) return
  open.value = false
  toggle.value.focus()
}
watch(() => route.fullPath, () => (open.value = false))

async function logout() {
  open.value = false
  await auth.logout()
  router.push('/')
}
</script>

<template>
  <nav class="fixed-top mm-nav" aria-label="주 메뉴" @keydown.esc="dismiss"
    @focusout="!$event.currentTarget.contains($event.relatedTarget) && (open = false)">
    <div class="bar">
      <RouterLink to="/" aria-label="너랑 갈.지도 홈" @click="open = false">
        <img src="/logo-wordmark.png" alt="너랑 갈.지도" class="brand-img" />
      </RouterLink>
      <NotificationBell v-if="auth.isLogin && !auth.needsSignup" class="noti" />
      <button ref="toggle" class="toggle" type="button" aria-controls="mmNav" :aria-expanded="open"
        :aria-label="open ? '메뉴 닫기' : '메뉴 열기'" @click="open = !open">
        <i class="bi" :class="open ? 'bi-x-lg' : 'bi-list'" aria-hidden="true"></i>
      </button>
      <div id="mmNav" class="panel" :class="{ open }">
        <ul class="links list-unstyled">
          <li v-for="m in menus" :key="m.to">
            <RouterLink class="destination" :data-tour="m.to === '/mates/map' ? 'map' : undefined" :class="{ selected: current === m.to }" :to="m.to" @click="open = false">
              <i :class="['bi', m.icon]" aria-hidden="true"></i>
              <span>{{ m.label }}
                <svg v-if="current === m.to" viewBox="0 0 60 8" preserveAspectRatio="none" aria-hidden="true">
                  <path d="M2 6 Q26 0 58 4" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" />
                </svg>
              </span>
            </RouterLink>
          </li>
        </ul>
        <div class="account">
          <template v-if="auth.isLogin">
            <RouterLink v-if="!auth.needsSignup" to="/mypage" class="profile" @click="open = false">
              <AvatarImage :url="auth.member.profileImageUrl" :name="auth.member.nickname" :size="32" />
              <span class="text-truncate">{{ auth.member.nickname }}님</span>
            </RouterLink>
            <button type="button" class="quiet" @click="logout">로그아웃</button>
          </template>
          <RouterLink v-else to="/join" class="quiet" @click="open = false">회원가입</RouterLink>
        </div>
      </div>
      <RouterLink v-if="!auth.isLogin" to="/login" class="login" @click="open = false">로그인</RouterLink>
    </div>
  </nav>
</template>

<style scoped>
.mm-nav { background: var(--mm-bg); box-shadow: 0 1px var(--mm-line); letter-spacing: -.025em; }
.bar, .links, .account, .profile, .destination { display: flex; align-items: center; }
.bar { width: min(1200px, 92%); height: var(--mm-nav-h); margin: auto; gap: 22px; white-space: nowrap; }
.bar a { text-decoration: none; }
.bar button { background: none; border: 0; padding: 0; }
.brand-img { display: block; height: 29px; }
.toggle, .destination i { display: none; }
.panel { display: contents; }
/* 메뉴 → 종 → 프로필 순서. 종은 좁은 화면에서도 접힌 메뉴 밖에 보인다 */
.links { order: 1; }
.noti { order: 2; margin-right: -10px; }
.account { order: 3; }
.login { order: 4; }
.links { margin: 0 auto 0 clamp(10px, 2vw, 32px); gap: clamp(20px, 2.1vw, 34px); }
.destination { min-height: 44px; color: var(--mm-muted); font-weight: 600; }
.destination span { position: relative; }
.destination svg { position: absolute; left: -4px; bottom: -6px; width: calc(100% + 8px); height: 7px; color: var(--mm-coral); }
.destination.selected, .destination:hover, .quiet:hover, .profile { color: var(--mm-ink); }
.destination.selected { font-weight: 800; }
.account { gap: 20px; font-size: var(--mm-fs-sm); }
.profile { gap: 8px; font-weight: 700; }
.profile span { max-width: 8em; }
.quiet { color: var(--mm-muted); font-weight: 600; line-height: 44px; }
.login { padding: 10px 23px; background: var(--mm-ink); color: var(--mm-bg); border-radius: var(--mm-r-pill); font-size: var(--mm-fs-sm); font-weight: 700; }
.login:hover { background: var(--mm-coral-dark); }
.bar :focus-visible { outline: 3px solid var(--mm-coral); outline-offset: 3px; }
@media (prefers-reduced-motion: no-preference) {
  .login, .destination, .quiet { transition: color .18s, background-color .18s; }
  @keyframes draw { from { stroke-dashoffset: 64; } }
  .destination path { stroke-dasharray: 64; animation: draw .25s ease-out; }
}
@media (max-width: 1199px) {
  .bar { gap: 12px; }
  .brand-img { height: 25px; }
  .toggle { display: grid; place-items: center; order: 1; width: 44px; height: 44px; margin-right: -8px; font-size: 25px; color: var(--mm-ink); }
  .bar > a:first-child { margin-right: auto; }
  .noti { order: 0; margin-right: 0; }
  .login { padding: 8px 17px; }
  .panel { display: none; position: absolute; top: 100%; inset-inline: 0; background: var(--mm-bg);
    padding: 8px 4% 16px; max-height: calc(100dvh - var(--mm-nav-h)); overflow-y: auto;
    border-radius: 0 0 var(--mm-r-lg) var(--mm-r-lg); box-shadow: var(--mm-shadow-2); }
  .panel.open, .links, .destination i { display: block; }
  .links { margin: 0 0 10px; }
  .destination { gap: 14px; padding: 0 14px; border-radius: var(--mm-r-md); min-height: 48px; }
  .destination.selected { background: var(--mm-coral-tint); }
  .destination.selected i { color: var(--mm-coral-dark); }
  .destination svg { display: none; }
  .account { justify-content: space-between; padding: 10px 14px 0; border-top: 1px solid var(--mm-line); }
}
</style>
