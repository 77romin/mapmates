import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes = [
  { path: '/', name: 'home', component: () => import('@/views/HomeView.vue') },
  { path: '/explore', name: 'explore', component: () => import('@/views/ExploreView.vue') },
  { path: '/plans', name: 'plans', component: () => import('@/views/PlanListView.vue'), meta: { auth: true } },
  { path: '/plans/new', name: 'plan-new', component: () => import('@/views/PlanEditView.vue'), meta: { auth: true } },
  { path: '/plans/:id', name: 'plan-edit', component: () => import('@/views/PlanEditView.vue'), meta: { auth: true } },
  { path: '/mates', name: 'mates', component: () => import('@/views/MatesView.vue') },
  { path: '/culture', name: 'culture', component: () => import('@/views/CultureView.vue') },
  { path: '/hotplaces', name: 'hotplaces', component: () => import('@/views/HotplaceView.vue') },
  // 커뮤니티: 목록(?type=NOTICE|FREE&page=&keyword=) · 글쓰기 · 상세 · 수정을 각각의 주소로 둔다
  { path: '/board', name: 'board', component: () => import('@/views/BoardView.vue') },
  { path: '/board/write', name: 'board-write', component: () => import('@/views/board/BoardFormView.vue'), meta: { auth: true } },
  { path: '/board/:id(\\d+)', name: 'board-detail', component: () => import('@/views/board/BoardDetailView.vue'), props: true },
  { path: '/board/:id(\\d+)/edit', name: 'board-edit', component: () => import('@/views/board/BoardFormView.vue'), props: true, meta: { auth: true } },
  { path: '/news', name: 'news', component: () => import('@/views/NewsView.vue') },
  { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue') },
  { path: '/join', name: 'join', component: () => import('@/views/JoinView.vue') },
  { path: '/find-password', name: 'find-password', component: () => import('@/views/FindPasswordView.vue') },
  { path: '/mypage', name: 'mypage', component: () => import('@/views/MyPageView.vue'), meta: { auth: true } },
  {
    // 관리자 화면: 자식 라우트로 메뉴를 늘린다. meta 는 자식에게도 적용된다 (to.matched 로 검사)
    path: '/admin',
    component: () => import('@/views/admin/AdminLayout.vue'),
    meta: { auth: true, admin: true },
    children: [
      { path: '', redirect: { name: 'admin-batch' } },
      { path: 'batch', name: 'admin-batch', component: () => import('@/views/admin/AdminBatchView.vue') },
    ],
  },
  { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/views/NotFoundView.vue') },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  // 뒤로 가기면 보던 위치로, 다른 화면으로 옮기면 맨 위로
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) return { el: to.hash }
    if (to.path === from.path) return false // 같은 화면에서 query 만 바뀔 때(탭, 페이지)는 그대로
    return { top: 0 }
  },
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  const needs = (key) => to.matched.some((r) => r.meta[key])
  if (needs('auth') && !auth.isLogin) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (needs('admin') && !auth.isAdmin) {
    return { name: 'home' }
  }
})

export default router
