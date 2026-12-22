<script setup>
import AvatarImage from '@/components/AvatarImage.vue'
import { gradeLabel } from '@/utils/codes'

/**
 * 상대 회원 한 줄 표시: 프로필 사진(없으면 닉네임 첫 글자) + 닉네임 + 등급. 탈퇴한 회원은 서버가 이름을 바꿔 준다.
 * link 를 주면 닉네임이 공개 프로필(S12)로 가는 링크가 된다. 탈퇴한 회원은 링크를 걸지 않는다.
 */
defineProps({ member: { type: Object, required: true }, link: { type: Boolean, default: false } })
</script>

<template>
  <div class="chip">
    <AvatarImage :url="member.withdrawn ? '' : member.profileImageUrl" :name="member.nickname" :off="member.withdrawn" />
    <div class="min-w-0">
      <RouterLink v-if="link && member.memberId && !member.withdrawn" :to="`/members/${member.memberId}`" class="name d-block text-truncate">{{ member.nickname }}</RouterLink>
      <div v-else class="name text-truncate">{{ member.nickname }}</div>
      <div v-if="member.grade" class="grade">{{ gradeLabel(member.grade) }}</div>
    </div>
  </div>
</template>

<style scoped>
.chip { display: flex; align-items: center; gap: var(--mm-sp-3); min-width: 0; }
.name { font-weight: 700; color: var(--mm-ink); }
a.name { text-decoration: none; }
a.name:hover, a.name:focus-visible { text-decoration: underline; }
.grade { font-size: var(--mm-fs-xs); color: var(--mm-muted); }
</style>
