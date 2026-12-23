<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AvatarImage from '@/components/AvatarImage.vue'
import ConfirmModal from '@/components/ConfirmModal.vue'
import ReportModal from '@/components/ReportModal.vue'
import { memberApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { PACES, gradeLabel, interestLabel } from '@/utils/codes'

/** 여행자 공개 프로필 (S12): 소개·여행 성향·평점(A8)을 보여 주고, 여기서 신고(G1)와 차단(G2)을 한다. */
const route = useRoute()
const auth = useAuthStore()
const toast = useToastStore()

const profile = ref(null)
const loading = ref(true)
const error = ref('')
const notFound = ref(false)

const memberId = computed(() => Number(route.params.memberId))
const isMe = computed(() => auth.member?.id === memberId.value)
const paceLabel = computed(() => PACES.find((p) => p.value === profile.value?.pace)?.label || '')
const hasStyle = computed(() => !!profile.value && (profile.value.pace != null || profile.value.interests.length > 0 || profile.value.smoking != null))

async function load() {
  loading.value = true
  error.value = ''
  notFound.value = false
  profile.value = null
  blocked.value = false
  const id = memberId.value
  try {
    profile.value = await memberApi.publicProfile(id)
    checkBlocked(id)
  } catch (e) {
    if (e.code === 'MEMBER_NOT_FOUND') notFound.value = true
    else error.value = e.message
  } finally {
    loading.value = false
  }
}

const blocked = ref(false)
/**
 * 이미 차단한 회원이면 차단 버튼과 신고 창의 "함께 차단"을 처음부터 막는다.
 * 프로필 응답(A8)에는 차단 여부가 없어서 내 차단 목록(G4) 첫 쪽에서 찾는다. 실패하거나 그 뒤쪽에 있으면 전처럼 눌렀을 때 알려 준다.
 */
async function checkBlocked(id) {
  if (!auth.member || auth.member.id === id) return
  try {
    const res = await memberApi.blocks({ page: 1, size: 50 })
    if (memberId.value === id && res.items.some((m) => m.memberId === id)) blocked.value = true
  } catch {
    // 차단 여부를 몰라도 프로필은 그대로 보여 준다
  }
}
watch(memberId, load, { immediate: true })

const reporting = ref(false)
const blockAsk = ref(false)
const blockBusy = ref(false)

async function block() {
  blockBusy.value = true
  try {
    await memberApi.block(memberId.value)
    blocked.value = true
    toast.ok('차단했어요')
  } catch (e) {
    // 이미 차단한 회원이면 버튼만 차단한 상태로 바꾼다
    if (e.code === 'ALREADY_BLOCKED') blocked.value = true
    toast.error(e.message)
  } finally {
    blockBusy.value = false
    blockAsk.value = false
  }
}
</script>

<template>
  <div class="mm-page narrow">
    <h1 class="mm-title mb-4">여행자 프로필</h1>

    <div v-if="loading" aria-busy="true" aria-label="프로필을 불러오는 중">
      <div class="mm-card p-4 mb-4"><div class="mm-skel mm-skel-line w-25"></div><div class="mm-skel mm-skel-line w-75"></div></div>
    </div>

    <div v-else-if="notFound" class="mm-empty">
      <i class="bi bi-person-x" aria-hidden="true"></i>
      <p>찾을 수 없는 여행자예요. 탈퇴했거나 주소가 잘못됐을 수 있어요.</p>
      <RouterLink to="/mates" class="btn mm-btn-quiet">동행 모집 보러 가기</RouterLink>
    </div>

    <div v-else-if="error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <template v-else-if="profile">
      <section class="mm-card p-4 mb-4" aria-label="소개">
        <div class="head">
          <AvatarImage :url="profile.profileImageUrl || ''" :name="profile.nickname" :size="72" />
          <div class="min-w-0">
            <div class="name text-truncate">{{ profile.nickname }}</div>
            <div class="grade">{{ gradeLabel(profile.grade) }}</div>
          </div>
        </div>
        <p v-if="profile.aboutMe" class="about pre-line">{{ profile.aboutMe }}</p>
        <p v-else class="about text-secondary">아직 소개를 쓰지 않았어요.</p>

        <dl class="stats">
          <div><dt>완료한 동행</dt><dd>{{ profile.completedCount }}<span class="unit">번</span></dd></div>
          <div><dt>받은 평가</dt><dd>{{ profile.reviewCount }}<span class="unit">건</span></dd></div>
          <div>
            <dt>평점</dt>
            <dd>{{ profile.adjustedScore != null ? profile.adjustedScore.toFixed(1) : '–' }}<span v-if="profile.adjustedScore != null" class="unit">점</span></dd>
          </div>
        </dl>
        <p v-if="profile.adjustedScore == null" class="small text-secondary mb-0">평점은 평가를 5건 받은 뒤부터 보여요.</p>
      </section>

      <section class="mm-card p-4 mb-4" aria-labelledby="sec-style">
        <h2 id="sec-style" class="mm-title fs-5 mb-3">여행 성향</h2>
        <p v-if="!hasStyle" class="text-secondary mb-0">아직 여행 성향을 입력하지 않았어요.</p>
        <dl v-else class="facts">
          <div v-if="profile.pace != null"><dt>여행 속도</dt><dd>{{ paceLabel }}</dd></div>
          <div v-if="profile.smoking != null"><dt>흡연</dt><dd>{{ profile.smoking ? '흡연' : '비흡연' }}</dd></div>
          <div v-if="profile.interests.length" class="wide">
            <dt>관심사</dt>
            <dd class="d-flex flex-wrap gap-1">
              <span v-for="code in profile.interests" :key="code" class="badge rounded-pill badge-soft">{{ interestLabel(code) }}</span>
            </dd>
          </div>
        </dl>
      </section>

      <div class="d-flex flex-wrap justify-content-end gap-2">
        <RouterLink v-if="isMe" to="/mypage" class="btn mm-btn-quiet">내 정보 고치기</RouterLink>
        <template v-else>
          <button type="button" class="btn mm-btn-quiet" @click="reporting = true">신고</button>
          <button type="button" class="btn btn-outline-danger" :disabled="blocked" @click="blockAsk = true">{{ blocked ? '차단함' : '차단' }}</button>
        </template>
      </div>
    </template>

    <ReportModal v-if="reporting" :member="profile" :can-block="!blocked" @close="reporting = false" @blocked="blocked = true" />
    <ConfirmModal v-if="blockAsk" :busy="blockBusy" title="회원 차단"
      :message="`${profile.nickname}님을 차단할까요?\n서로의 추천과 모집글에서 보이지 않게 돼요. 이미 확정된 동행은 그대로 남아요.`"
      confirm-label="차단하기" @close="blockAsk = false" @confirm="block" />
  </div>
</template>

<style scoped>
.head { display: flex; align-items: center; gap: var(--mm-sp-4); margin-bottom: var(--mm-sp-4); }
.name { font-family: var(--mm-font-display); font-size: var(--mm-fs-xl); color: var(--mm-ink); }
.grade { font-size: var(--mm-fs-sm); color: var(--mm-muted); }
.about { margin: 0 0 var(--mm-sp-4); }
.stats { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: var(--mm-sp-3); margin: 0 0 var(--mm-sp-3); }
.stats dt, .facts dt { font-size: var(--mm-fs-xs); font-weight: 400; color: var(--mm-muted); }
.stats dd { margin: 0; font-size: var(--mm-fs-lg); font-weight: 700; color: var(--mm-ink); font-variant-numeric: tabular-nums; }
.unit { font-size: var(--mm-fs-xs); font-weight: 400; color: var(--mm-muted); margin-left: 3px; }
.facts { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--mm-sp-3); margin: 0; }
.facts dd { margin: 0; font-weight: 600; color: var(--mm-ink); }
.facts .wide { grid-column: 1 / -1; }
</style>
