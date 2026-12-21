<script setup>
import AvatarImage from '@/components/AvatarImage.vue'
import { gradeLabel } from '@/utils/codes'

/** 상대 회원 한 줄 표시: 프로필 사진(없으면 닉네임 첫 글자) + 닉네임 + 등급. 탈퇴한 회원은 서버가 이름을 바꿔 준다. */
defineProps({ member: { type: Object, required: true } })
</script>

<template>
  <div class="chip">
    <AvatarImage :url="member.withdrawn ? '' : member.profileImageUrl" :name="member.nickname" :off="member.withdrawn" />
    <div class="min-w-0">
      <div class="name text-truncate">{{ member.nickname }}</div>
      <div v-if="member.grade" class="grade">{{ gradeLabel(member.grade) }}</div>
    </div>
  </div>
</template>

<style scoped>
.chip { display: flex; align-items: center; gap: var(--mm-sp-3); min-width: 0; }
.name { font-weight: 700; color: var(--mm-ink); }
.grade { font-size: var(--mm-fs-xs); color: var(--mm-muted); }
</style>
