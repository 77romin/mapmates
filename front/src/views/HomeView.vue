<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useDraftStore } from '@/stores/draft'

const auth = useAuthStore()
const draft = useDraftStore()
const router = useRouter()

// 히어로 검색: 지도 탐색으로 넘어가 검색어로 찾는다
const keyword = ref('')
const QUICK = ['제주', '부산', '경주', '강릉', '전주', '여수']
const searchMap = (q = keyword.value.trim()) => router.push({ name: 'explore', query: q ? { keyword: q } : {} })

// 여행 스타일 칩 = 메이트 모집글 태그 (MatesView 의 TAGS 와 같은 값)
const STYLES = [
  { tag: '', label: '전체', icon: 'bi-grid' },
  { tag: '바다', label: '바다', icon: 'bi-water' },
  { tag: '등산', label: '등산', icon: 'bi-triangle' },
  { tag: '맛집', label: '맛집', icon: 'bi-egg-fried' },
  { tag: '사진', label: '사진', icon: 'bi-camera' },
  { tag: '역사', label: '역사', icon: 'bi-bank' },
  { tag: '도시', label: '도시', icon: 'bi-buildings' },
  { tag: '휴양', label: '휴양', icon: 'bi-cup-hot' },
]
const style = ref('')

const TABS = [
  { key: 'open', label: '지금 모집 중', icon: 'bi-megaphone' },
  { key: 'soon', label: '곧 출발', icon: 'bi-clock' },
  { key: 'new', label: '새로 올라온', icon: 'bi-stars' },
]
const tab = ref('open')

const mates = ref([])
const matesLoading = ref(true)
const matesError = ref('')
const tagsOf = (p) => (p.tags || '').split(',').filter(Boolean)

async function loadMates() {
  matesLoading.value = true
  matesError.value = ''
  try {
    const list = await http.get('/mates')
    list.forEach((p) => (p.covers = (p.coverImages || '').split('|').filter((u) => u.startsWith('http')).slice(0, 1)))
    mates.value = list
  } catch (e) {
    matesError.value = e.message
  } finally {
    matesLoading.value = false
  }
}

// 서버는 취향 일치가 높은 글을 먼저 준다. 탭은 그 순서를 바꾸기만 한다
const shownMates = computed(() => {
  let list = mates.value.filter((p) => p.status === 'OPEN' && (!style.value || tagsOf(p).includes(style.value)))
  if (tab.value === 'soon') list = [...list].filter((p) => p.startDate).sort((a, b) => a.startDate.localeCompare(b.startDate))
  if (tab.value === 'new') list = [...list].sort((a, b) => b.id - a.id)
  return list.slice(0, 6)
})

// 오른쪽: 내 정보, 커뮤니티 새 글
const me = ref(null)
const plans = ref([])
const posts = ref([])
const myTags = computed(() => (me.value?.tags || auth.member?.tags || '').split(',').filter(Boolean))

const REGIONS = [
  { name: '제주', desc: '해안 드라이브, 오름' },
  { name: '부산', desc: '바다, 시장, 야경' },
  { name: '강릉', desc: '커피 거리, 일출' },
  { name: '경주', desc: '고분, 야경 산책' },
  { name: '여수', desc: '밤바다, 케이블카' },
]

const openChat = () => window.dispatchEvent(new CustomEvent('mm:open-chat'))
const when = (p) => (p.startDate ? p.startDate.slice(5).replace('-', '.') + (p.endDate && p.endDate !== p.startDate ? ' ~ ' + p.endDate.slice(5).replace('-', '.') : '') : '날짜 미정')

// 해외 도시 바로가기 (cities 테이블 순서대로 6곳)
const abroad = ref([])

onMounted(() => {
  loadMates()
  http.get('/attractions/cities').then((r) => (abroad.value = (r || []).slice(0, 6))).catch(() => {})
  http.get('/boards', { params: { type: 'FREE', page: 1, size: 4 } }).then((r) => (posts.value = r.items || [])).catch(() => {})
  if (auth.isLogin) {
    http.get('/members/me').then((r) => (me.value = r)).catch(() => {})
    http.get('/plans').then((r) => (plans.value = r || [])).catch(() => {})
  }
})
</script>

<template>
  <div class="home">
    <!-- 왼쪽 메뉴 (넓은 화면) -->
    <aside class="home-side" aria-label="바로가기">
      <RouterLink to="/" class="side-link" exact-active-class="on"><i class="bi bi-house-door" aria-hidden="true"></i>홈</RouterLink>
      <RouterLink to="/explore" class="side-link"><i class="bi bi-map" aria-hidden="true"></i>지도 탐색</RouterLink>
      <RouterLink to="/plans" class="side-link"><i class="bi bi-signpost-2" aria-hidden="true"></i>내 플랜</RouterLink>
      <RouterLink to="/mates" class="side-link"><i class="bi bi-people" aria-hidden="true"></i>메이트 찾기</RouterLink>
      <button type="button" class="side-link" @click="openChat"><i class="bi bi-stars" aria-hidden="true"></i>AI 길잡이<span class="side-badge ai">AI</span></button>
      <RouterLink to="/plans/new" class="side-link"><i class="bi bi-bag" aria-hidden="true"></i>담은 장소<span v-if="draft.count" class="side-badge">{{ draft.count }}</span></RouterLink>
      <hr class="side-hr" />
      <div class="side-h">나의 여행</div>
      <template v-if="auth.isLogin">
        <RouterLink v-for="p in plans.slice(0, 3)" :key="p.id" :to="`/plans/${p.id}`" class="side-sub text-truncate">{{ p.title }}</RouterLink>
        <RouterLink v-if="!plans.length" to="/plans/new" class="side-sub">+ 첫 플랜 만들기</RouterLink>
        <RouterLink v-else-if="plans.length > 3" to="/plans" class="side-sub muted">플랜 {{ plans.length }}개 모두 보기</RouterLink>
      </template>
      <RouterLink v-else to="/login" class="side-sub">로그인하고 플랜 보기</RouterLink>
      <svg class="side-art" viewBox="0 0 200 140" aria-hidden="true"><path d="M20 120 C 60 60, 120 130, 170 40" stroke="#ff8a6e" stroke-width="2" stroke-dasharray="5 6" fill="none" /><circle cx="20" cy="120" r="5" fill="#ff8a6e" /><path d="M170 22 a12 12 0 0 1 12 12 c0 9-12 22-12 22 s-12-13-12-22 a12 12 0 0 1 12-12z" fill="#ff6b4a" /><circle cx="170" cy="34" r="4" fill="#1f2a44" /></svg>
    </aside>

    <!-- 가운데 -->
    <div class="home-main">
      <section class="hero">
        <svg class="hero-art" viewBox="0 0 900 340" preserveAspectRatio="xMidYMax slice" aria-hidden="true">
          <rect width="900" height="340" fill="#25335a" />
          <circle cx="700" cy="120" r="80" fill="#ff8a6e" opacity=".15" /><circle cx="700" cy="120" r="54" fill="#ff8a6e" />
          <path d="M380 260 L520 130 L600 200 L690 110 L820 230 L900 180 L900 340 L380 340 Z" fill="#33446e" />
          <path d="M300 300 L460 200 L560 260 L700 170 L900 280 L900 340 L300 340 Z" fill="#2b3a62" />
          <path d="M0 300 C 200 280, 420 320, 900 290 L 900 340 L 0 340 Z" fill="#1a2440" />
          <path d="M560 312 C 620 300, 700 318, 780 306" stroke="#ff8a6e" stroke-width="2" opacity=".6" fill="none" />
        </svg>
        <div class="hero-body">
          <span class="hero-kicker">혼자보다, 너랑 같이</span>
          <h1 class="hero-title">취향 맞는 <em>여행 메이트</em>와<br />지도 위에서 코스를 그려요</h1>
          <form class="hero-search" role="search" @submit.prevent="searchMap()">
            <i class="bi bi-search" aria-hidden="true"></i>
            <input v-model="keyword" aria-label="여행지 검색" placeholder="어디로 가고 싶나요? 장소명이나 지역을 입력하세요" />
            <button class="btn btn-coral">지도에서 찾기</button>
          </form>
          <div class="hero-tags">
            <button v-for="q in QUICK" :key="q" type="button" @click="searchMap(q)">#{{ q }}</button>
          </div>
        </div>
      </section>

      <div class="styles" role="group" aria-label="여행 스타일">
        <button v-for="s in STYLES" :key="s.tag" type="button" :class="{ on: style === s.tag }" :aria-pressed="style === s.tag" @click="style = s.tag">
          <i :class="['bi', s.icon]" aria-hidden="true"></i>{{ s.label }}
        </button>
      </div>

      <section>
        <div class="tabs">
          <button v-for="t in TABS" :key="t.key" type="button" :class="{ on: tab === t.key }" :aria-pressed="tab === t.key" @click="tab = t.key"><i :class="['bi me-1', t.icon]" aria-hidden="true"></i>{{ t.label }}</button>
          <RouterLink to="/mates" class="tabs-more">메이트 모집하기 <i class="bi bi-plus-lg" aria-hidden="true"></i></RouterLink>
        </div>

        <div v-if="matesLoading" class="mate-grid" role="status" aria-label="모집글을 불러오는 중">
          <div v-for="n in 3" :key="n" class="mate"><div class="mate-cover mm-skel"></div><div class="p-3"><div class="mm-skel mm-skel-line w-75"></div><div class="mm-skel mm-skel-line w-50"></div></div></div>
        </div>
        <div v-else-if="matesError" class="mm-empty"><i class="bi bi-wifi-off"></i>{{ matesError }}<br /><button class="btn btn-sm btn-outline-coral mt-2" @click="loadMates">다시 시도</button></div>
        <div v-else-if="!shownMates.length" class="mm-empty"><i class="bi bi-people"></i>{{ style ? `#${style} 모집글이 아직 없어요.` : '아직 모집 중인 여행이 없어요.' }}<br /><RouterLink to="/mates" class="btn btn-sm btn-outline-coral mt-2">첫 모집글 올리기</RouterLink></div>
        <div v-else class="mate-grid">
          <RouterLink v-for="p in shownMates" :key="p.id" :to="{ name: 'mates', query: { id: p.id } }" class="mate">
            <div class="mate-cover">
              <img v-if="p.covers.length" :src="p.covers[0]" alt="" loading="lazy" @error="p.covers = []" />
              <i v-else class="bi bi-map" aria-hidden="true"></i>
              <span class="pill coral">모집 중</span>
              <span class="pill ink"><i class="bi bi-person-fill" aria-hidden="true"></i> {{ p.joinedCount }}/{{ p.capacity }}</span>
              <span v-if="p.matchRate != null" class="pill match"><i class="bi bi-heart-fill" aria-hidden="true"></i> 취향 일치 {{ p.matchRate }}%</span>
            </div>
            <div class="mate-body">
              <div class="mate-title text-truncate">{{ p.title }}</div>
              <div class="mate-meta text-truncate"><i class="bi bi-calendar3 me-1" aria-hidden="true"></i>{{ when(p) }}<template v-if="p.planTitle"> · {{ p.planTitle }}</template></div>
              <div class="mate-tags"><span v-for="t in tagsOf(p)" :key="t">#{{ t }}</span></div>
              <div class="mate-foot">
                <span class="d-flex align-items-center gap-2 min-w-0"><span class="avatar" aria-hidden="true">{{ (p.writerName || '?').slice(0, 1) }}</span><span class="text-truncate">{{ p.writerName }}</span></span>
                <span v-if="p.placeCount" class="course">코스 {{ p.placeCount }}곳</span>
              </div>
            </div>
          </RouterLink>
        </div>
      </section>
    </div>

    <!-- 오른쪽 -->
    <aside class="home-rail">
      <section v-if="auth.isLogin" class="rail-card">
        <div class="d-flex align-items-center gap-3">
          <span class="me-avatar" aria-hidden="true">{{ (auth.member.name || '?').slice(0, 1) }}</span>
          <div class="min-w-0 flex-grow-1">
            <div class="rail-name text-truncate">{{ auth.member.name }}님</div>
            <div class="rail-sub">플랜 {{ plans.length }}개 · 담은 장소 {{ draft.count }}곳</div>
          </div>
          <RouterLink to="/mypage" class="rail-go" aria-label="마이페이지"><i class="bi bi-chevron-right" aria-hidden="true"></i></RouterLink>
        </div>
        <div class="rail-row"><strong>내 여행 취향</strong><RouterLink to="/mypage">수정</RouterLink></div>
        <div v-if="myTags.length" class="my-tags"><span v-for="t in myTags" :key="t">#{{ t }}</span></div>
        <div v-else class="rail-sub">취향 태그를 고르면 잘 맞는 메이트가 먼저 보여요.</div>
      </section>
      <section v-else class="rail-card">
        <div class="rail-name mb-1">취향 맞는 메이트부터 보여 드려요</div>
        <div class="rail-sub mb-3">로그인하고 여행 취향을 고르면 모집글이 일치율 순으로 정렬돼요.</div>
        <div class="d-flex gap-2"><RouterLink to="/login" class="btn btn-sm btn-coral flex-grow-1">로그인</RouterLink><RouterLink to="/join" class="btn btn-sm btn-light flex-grow-1">회원가입</RouterLink></div>
      </section>

      <section class="rail-ai">
        <div class="ai-kicker">AI 길잡이</div>
        <div class="ai-title">말로 하면 코스가 지도에</div>
        <p class="ai-text">"이번 주말 강릉 1박 2일, 바다랑 카페 위주로"처럼 말하면 동선을 맞춘 코스를 짜 드려요.</p>
        <button type="button" class="btn btn-coral rounded-pill px-3" @click="openChat">코스 짜 달라고 하기 <i class="bi bi-arrow-right" aria-hidden="true"></i></button>
      </section>

      <section class="rail-card">
        <div class="rail-row mt-0"><strong>어디로 떠나 볼까요</strong><RouterLink to="/explore">지도 탐색</RouterLink></div>
        <ol class="regions">
          <li v-for="r in REGIONS" :key="r.name">
            <RouterLink :to="{ name: 'explore', query: { keyword: r.name } }">
              <span class="r-mark" aria-hidden="true">{{ r.name }}</span>
              <span class="min-w-0"><span class="d-block fw-bold">{{ r.name }}</span><span class="rail-sub d-block">{{ r.desc }}</span></span>
            </RouterLink>
          </li>
        </ol>
      </section>

      <section v-if="abroad.length" class="rail-card">
        <div class="rail-row mt-0"><strong>해외로 떠나 볼까요</strong><RouterLink :to="{ name: 'explore', query: { country: abroad[0].countryCode } }">해외 탐색</RouterLink></div>
        <div class="abroad">
          <RouterLink v-for="c in abroad" :key="c.id" :to="{ name: 'explore', query: { country: c.countryCode, city: c.id } }" class="abroad-chip">
            <span class="fw-bold">{{ c.name }}</span><span class="rail-sub">{{ c.nameEn }}</span>
          </RouterLink>
        </div>
      </section>

      <section class="rail-card">
        <div class="rail-row mt-0"><strong>커뮤니티 새 글</strong><RouterLink :to="{ name: 'board', query: { type: 'FREE' } }">더보기</RouterLink></div>
        <div v-if="!posts.length" class="rail-sub">아직 올라온 글이 없어요.</div>
        <RouterLink v-for="b in posts" :key="b.id" :to="{ name: 'board-detail', params: { id: b.id } }" class="post">
          <span class="text-truncate">{{ b.title }}</span><span v-if="b.commentCount" class="post-cnt">{{ b.commentCount }}</span>
        </RouterLink>
      </section>
    </aside>
  </div>
</template>

<style scoped>
.home { display: flex; align-items: stretch; min-height: calc(100vh - var(--mm-nav-h)); background: #f6f6f8; }

/* 왼쪽 메뉴: 상단 바와 이어지는 네이비 */
.home-side { width: 232px; flex: none; background: var(--mm-ink); padding: var(--mm-sp-5) 14px var(--mm-sp-6); display: flex; flex-direction: column; gap: var(--mm-sp-1); color: #c9cfdc; }
.side-link { display: flex; align-items: center; gap: var(--mm-sp-3); padding: 11px 14px; border-radius: 10px; color: #c9cfdc; text-decoration: none; font-size: 15px; background: none; border: 0; text-align: left; width: 100%; }
.side-link i { font-size: 18px; }
.side-link:hover { background: rgba(255, 255, 255, 0.08); color: #fff; }
.side-link.on { background: rgba(255, 107, 74, 0.18); color: #fff; font-weight: 700; }
.side-link.on i { color: #ff8a6e; }
.side-badge { margin-left: auto; min-width: 20px; text-align: center; background: var(--mm-coral-dark); color: #fff; font-size: 11px; font-weight: 700; padding: 2px 7px; border-radius: var(--mm-r-pill); }
.side-badge.ai { background: var(--mm-route); }
.side-hr { border-color: rgba(255, 255, 255, 0.2); margin: 14px 6px; }
.side-h { font-size: var(--mm-fs-xs); font-weight: 700; color: #9aa3b8; padding: 4px 14px 6px; }
.side-sub { display: block; padding: 9px 14px; border-radius: 10px; font-size: var(--mm-fs-sm); color: #e3e6ee; text-decoration: none; }
.side-sub:hover { background: rgba(255, 255, 255, 0.08); color: #fff; }
.side-sub.muted { color: #9aa3b8; }
.side-art { width: 100%; margin-top: 40px; opacity: 0.55; }

.home-main { flex: 1 1 0; min-width: 0; padding: var(--mm-sp-5); display: flex; flex-direction: column; gap: var(--mm-sp-5); }

/* 히어로 */
.hero { position: relative; border-radius: 24px; overflow: hidden; background: var(--mm-ink); }
.hero-art { position: absolute; inset: 0; width: 100%; height: 100%; }
.hero-body { position: relative; padding: 36px 40px 32px; display: flex; flex-direction: column; gap: 18px; max-width: 700px; }
.hero-kicker { align-self: flex-start; background: rgba(255, 255, 255, 0.12); color: #fff; font-size: 13px; font-weight: 700; padding: 6px 14px; border-radius: var(--mm-r-pill); }
.hero-title { margin: 0; font-family: var(--mm-font-display); font-weight: 400; font-size: 40px; line-height: 1.25; color: #fff; }
.hero-title em { font-style: normal; color: #ff8a6e; }
.hero-search { display: flex; align-items: center; gap: 10px; background: #fff; border-radius: var(--mm-r-pill); padding: 6px 6px 6px 20px; box-shadow: var(--mm-shadow-3); }
.hero-search > i { color: var(--mm-muted); font-size: 18px; }
.hero-search input { flex: 1; min-width: 0; border: 0; outline: 0; font-size: var(--mm-fs-md); background: transparent; }
.hero-search .btn { border-radius: var(--mm-r-pill); padding: 11px 20px; white-space: nowrap; }
.hero-search:focus-within { box-shadow: 0 0 0 3px rgba(255, 107, 74, 0.5), var(--mm-shadow-3); }
.hero-tags { display: flex; flex-wrap: wrap; gap: var(--mm-sp-2); }
.hero-tags button { background: rgba(255, 255, 255, 0.12); color: #fff; border: 0; font-size: 13px; padding: 6px 12px; border-radius: var(--mm-r-pill); }
.hero-tags button:hover { background: rgba(255, 255, 255, 0.22); }

/* 여행 스타일 */
.styles { display: grid; grid-template-columns: repeat(auto-fill, minmax(88px, 1fr)); gap: 10px; }
.styles button { display: flex; flex-direction: column; align-items: center; gap: 6px; padding: 14px 6px; border-radius: var(--mm-r-md); border: 1px solid var(--mm-line); background: #fff; color: var(--mm-text); font-size: 13px; }
.styles button i { font-size: 20px; color: var(--mm-ink); }
.styles button:hover { border-color: var(--mm-ink); }
.styles button.on { border: 1.5px solid var(--mm-coral-dark); background: var(--mm-coral-tint); color: var(--mm-coral-dark); font-weight: 700; }
.styles button.on i { color: var(--mm-coral-dark); }

/* 탭 */
.tabs { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 20px; border-bottom: 1px solid #e4e4e8; margin-bottom: var(--mm-sp-4); }
.tabs button { border: 0; background: none; padding: 12px 2px; margin-bottom: -1px; border-bottom: 3px solid transparent; color: var(--mm-muted); font-size: 15px; }
.tabs button.on { border-bottom-color: var(--mm-coral-dark); color: var(--mm-coral-dark); font-weight: 700; }
.tabs-more { margin-left: auto; font-size: var(--mm-fs-sm); font-weight: 700; color: var(--mm-ink); padding: 7px 14px; border: 1px solid var(--mm-line-strong); border-radius: var(--mm-r-pill); background: #fff; text-decoration: none; }

/* 모집 카드 */
.mate-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 18px; }
.mate { display: flex; flex-direction: column; background: #fff; border: 1px solid var(--mm-line); border-radius: 16px; overflow: hidden; color: var(--mm-text); text-decoration: none; transition: box-shadow 0.2s, transform 0.2s; }
.mate:hover { box-shadow: var(--mm-shadow-2); transform: translateY(-2px); color: var(--mm-text); }
.mate-cover { position: relative; aspect-ratio: 16 / 10; background: var(--mm-route-tint); color: var(--mm-route); font-size: 2rem; display: grid; place-items: center; }
.mate-cover img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; }
.pill { position: absolute; font-size: var(--mm-fs-xs); font-weight: 700; padding: 4px 10px; border-radius: var(--mm-r-pill); }
.pill.coral { left: 10px; top: 10px; background: var(--mm-coral-dark); color: #fff; }
.pill.ink { right: 10px; top: 10px; background: rgba(31, 42, 68, 0.85); color: #fff; }
.pill.match { left: 10px; bottom: 10px; background: #fff; color: var(--mm-coral-dark); box-shadow: var(--mm-shadow-1); }
.mate-body { padding: 14px 16px 16px; display: flex; flex-direction: column; gap: 6px; flex: 1; }
.mate-title { font-size: var(--mm-fs-md); font-weight: 700; color: var(--mm-ink); }
.mate-meta { font-size: 13px; color: var(--mm-muted); }
.mate-tags { display: flex; flex-wrap: wrap; gap: 6px; }
.mate-tags span { background: #f3f4f7; color: #3b4560; font-size: var(--mm-fs-xs); padding: 3px 9px; border-radius: var(--mm-r-pill); }
.mate-foot { display: flex; align-items: center; justify-content: space-between; gap: var(--mm-sp-2); margin-top: auto; padding-top: var(--mm-sp-3); border-top: 1px solid #f0f0f0; font-size: 13px; font-weight: 700; }
.avatar { width: 26px; height: 26px; flex: none; border-radius: 50%; background: var(--mm-ink); color: #fff; font-size: var(--mm-fs-xs); display: inline-flex; align-items: center; justify-content: center; }
.course { font-size: var(--mm-fs-xs); color: #0a6b6d; background: var(--mm-route-tint); padding: 3px 9px; border-radius: var(--mm-r-pill); white-space: nowrap; }

/* 오른쪽 */
.home-rail { width: 330px; flex: none; padding: var(--mm-sp-5) var(--mm-sp-5) var(--mm-sp-5) 0; display: flex; flex-direction: column; gap: var(--mm-sp-4); }
.rail-card { background: #fff; border: 1px solid var(--mm-line); border-radius: 18px; padding: 18px; }
.rail-card a { text-decoration: none; }
.rail-row a { color: var(--mm-muted); font-size: var(--mm-fs-xs); }
.me-avatar { width: 52px; height: 52px; flex: none; border-radius: 50%; background: #ffe4d9; color: var(--mm-coral-dark); font-family: var(--mm-font-display); font-size: 22px; display: flex; align-items: center; justify-content: center; }
.rail-name { font-size: 17px; font-weight: 700; color: var(--mm-ink); }
.rail-sub { font-size: 13px; color: var(--mm-muted); }
.rail-go { width: 36px; height: 36px; display: flex; align-items: center; justify-content: center; }
.rail-row { display: flex; justify-content: space-between; align-items: center; margin: 16px 0 8px; font-size: var(--mm-fs-sm); color: var(--mm-ink); }
.my-tags { display: flex; flex-wrap: wrap; gap: 6px; }
.my-tags span { background: var(--mm-coral-tint); color: var(--mm-coral-dark); font-size: var(--mm-fs-xs); font-weight: 700; padding: 5px 10px; border-radius: var(--mm-r-pill); }
.rail-ai { background: var(--mm-ink); border-radius: 18px; padding: 20px; color: #fff; }
.ai-kicker { font-size: var(--mm-fs-xs); font-weight: 700; color: #7fd1d3; margin-bottom: 4px; }
.ai-title { font-size: 18px; font-weight: 700; margin-bottom: 6px; }
.ai-text { font-size: 13px; color: #c9cfdc; line-height: 1.55; margin-bottom: 14px; }
.abroad { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
.abroad-chip { display: flex; flex-direction: column; padding: 8px 10px; border-radius: 10px; background: var(--mm-surface); color: var(--mm-text); font-size: var(--mm-fs-sm); line-height: 1.3; }
.abroad-chip:hover { background: var(--mm-line); }
.regions { list-style: none; margin: 0; padding: 0; }
.regions a { display: flex; align-items: center; gap: 12px; padding: 7px 4px; border-radius: 10px; font-size: var(--mm-fs-sm); color: var(--mm-text); }
.regions a:hover { background: var(--mm-surface); }
.r-mark { width: 40px; height: 40px; flex: none; border-radius: 10px; background: #f3f4f7; display: flex; align-items: center; justify-content: center; font-size: var(--mm-fs-xs); font-weight: 700; color: var(--mm-ink); }
.rail-card .post { display: flex; justify-content: space-between; gap: var(--mm-sp-2); padding: 9px 0; border-bottom: 1px solid #f0f0f0; font-size: var(--mm-fs-sm); color: var(--mm-text); }
.rail-card .post:last-child { border-bottom: 0; }
.post-cnt { flex: none; color: var(--mm-coral-dark); font-weight: 700; }

@media (max-width: 1199.98px) { .home-rail { display: none; } }
@media (max-width: 991.98px) { .home-side { display: none; } }
@media (max-width: 575.98px) {
  .home-main { padding: var(--mm-sp-3); }
  .hero-body { padding: 24px 20px; }
  .hero-title { font-size: 28px; }
  .hero-search .btn { padding: 10px 14px; }
  /* 스타일 칩은 한 줄로 두고 옆으로 넘긴다 */
  .styles { grid-template-columns: none; grid-auto-flow: column; grid-auto-columns: 76px; overflow-x: auto; margin: 0 calc(var(--mm-sp-3) * -1); padding: 0 var(--mm-sp-3); scrollbar-width: none; }
}
@media (prefers-reduced-motion: reduce) { .mate { transition: none; } .mate:hover { transform: none; } }
</style>
