import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/** meta.auth 는 로그인 필요, meta.admin 은 관리자만, meta.guest 는 로그인한 사람은 들어오지 않는 화면이다. */
const routes = [
  { path: '/', name: 'home', component: () => import('@/views/HomeView.vue') },
  { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { guest: true } },
  { path: '/join', name: 'join', component: () => import('@/views/JoinView.vue'), meta: { guest: true } },
  { path: '/mypage', name: 'mypage', component: () => import('@/views/MyPageView.vue'), meta: { auth: true } },
  { path: '/match', name: 'match', component: () => import('@/views/MatchView.vue'), meta: { auth: true } },
  { path: '/companions', name: 'companions', component: () => import('@/views/CompanionsView.vue'), meta: { auth: true } },
  { path: '/admin/reports', name: 'admin-reports', component: () => import('@/views/AdminReportsView.vue'), meta: { auth: true, admin: true } },
  { path: '/admin', redirect: '/admin/reports' },
  { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/views/NotFoundView.vue') },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.auth && !auth.isLogin) return { name: 'login', query: { next: to.fullPath } }
  if (to.meta.admin && !auth.isAdmin) return { name: 'home' }
  if (to.meta.guest && auth.isLogin) return { name: 'home' }
  return true
})

export default router
