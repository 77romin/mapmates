<script setup>
import { computed } from 'vue'
import { gradeLabel } from '@/utils/codes'

/** 상대 회원 한 줄 표시: 닉네임 첫 글자 원 + 닉네임 + 등급. 탈퇴한 회원은 서버가 이름을 바꿔 준다. */
const props = defineProps({ member: { type: Object, required: true } })
const initial = computed(() => (props.member.withdrawn ? '?' : (props.member.nickname || '?').slice(0, 1)))
</script>

<template>
  <div class="chip">
    <span class="avatar" :class="{ off: member.withdrawn }" aria-hidden="true">{{ initial }}</span>
    <div class="min-w-0">
      <div class="name text-truncate">{{ member.nickname }}</div>
      <div v-if="member.grade" class="grade">{{ gradeLabel(member.grade) }}</div>
    </div>
  </div>
</template>

<style scoped>
.chip { display: flex; align-items: center; gap: var(--mm-sp-3); min-width: 0; }
.avatar { flex: none; width: 40px; height: 40px; border-radius: var(--mm-r-pill); background: var(--mm-ink); color: #fff; font-weight: 700; display: flex; align-items: center; justify-content: center; }
.avatar.off { background: var(--mm-line-strong); color: var(--mm-muted); }
.name { font-weight: 700; color: var(--mm-ink); }
.grade { font-size: var(--mm-fs-xs); color: var(--mm-muted); }
</style>
