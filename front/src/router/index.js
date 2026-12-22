import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/** meta.auth 는 로그인 필요, meta.admin 은 관리자만, meta.guest 는 로그인한 사람은 들어오지 않는 화면이다. */
const routes = [
  { path: '/', name: 'home', component: () => import('@/views/HomeView.vue') },
  { path: '/mates', name: 'mates', component: () => import('@/views/MateListView.vue') },
  { path: '/mates/map', name: 'mates-map', component: () => import('@/views/MateMapView.vue') },
  { path: '/mates/new', name: 'mate-new', component: () => import('@/views/MateFormView.vue'), meta: { auth: true } },
  { path: '/mates/:postId(\\d+)', name: 'mate-detail', component: () => import('@/views/MateDetailView.vue') },
  { path: '/mates/:postId(\\d+)/edit', name: 'mate-edit', component: () => import('@/views/MateFormView.vue'), meta: { auth: true } },
  { path: '/plans', name: 'plans', component: () => import('@/views/PlanListView.vue'), meta: { auth: true } },
  { path: '/plans/new', name: 'plan-new', component: () => import('@/views/PlanEditView.vue'), meta: { auth: true } },
  { path: '/plans/:planId(\\d+)', name: 'plan-edit', component: () => import('@/views/PlanEditView.vue'), meta: { auth: true } },
  { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { guest: true } },
  { path: '/join', name: 'join', component: () => import('@/views/JoinView.vue'), meta: { guest: true } },
  { path: '/password/find', name: 'password-find', component: () => import('@/views/PasswordFindView.vue'), meta: { guest: true } },
  { path: '/password/reset', name: 'password-reset', component: () => import('@/views/PasswordResetView.vue') },
  { path: '/admin/batch', name: 'admin-batch', component: () => import('@/views/AdminBatchView.vue'), meta: { auth: true, admin: true } },
  { path: '/oauth/callback', name: 'oauth-callback', component: () => import('@/views/OAuthCallbackView.vue') },
  { path: '/signup/complete', name: 'signup-complete', component: () => import('@/views/SignupCompleteView.vue'), meta: { auth: true } },
  { path: '/mypage', name: 'mypage', component: () => import('@/views/MyPageView.vue'), meta: { auth: true } },
  { path: '/members/:memberId(\\d+)', name: 'member-profile', component: () => import('@/views/MemberProfileView.vue'), meta: { auth: true } },
  { path: '/match', name: 'match', component: () => import('@/views/MatchView.vue'), meta: { auth: true } },
  { path: '/companions', name: 'companions', component: () => import('@/views/CompanionsView.vue'), meta: { auth: true } },
  { path: '/passport', name: 'passport', component: () => import('@/views/PassportView.vue'), meta: { auth: true } },
  { path: '/passport/map', name: 'travel-map', component: () => import('@/views/TravelMapView.vue'), meta: { auth: true } },
  { path: '/admin/reports', name: 'admin-reports', component: () => import('@/views/AdminReportsView.vue'), meta: { auth: true, admin: true } },
  { path: '/admin/reviews', name: 'admin-reviews', component: () => import('@/views/AdminReviewsView.vue'), meta: { auth: true, admin: true } },
  { path: '/admin/mileage', name: 'admin-mileage', component: () => import('@/views/AdminMileageView.vue'), meta: { auth: true, admin: true } },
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
  // 소셜 가입을 마무리하지 않은 회원은 마무리 화면만 볼 수 있다 (서버도 403 SIGNUP_INCOMPLETE 로 막는다)
  if (auth.needsSignup && to.name !== 'signup-complete' && to.name !== 'oauth-callback') return { name: 'signup-complete' }
  if (to.name === 'signup-complete' && auth.isLogin && !auth.needsSignup) return { name: 'home' }
  if (to.meta.auth && !auth.isLogin) return { name: 'login', query: { next: to.fullPath } }
  if (to.meta.admin && !auth.isAdmin) return { name: 'home' }
  if (to.meta.guest && auth.isLogin) return { name: 'home' }
  return true
})

export default router
