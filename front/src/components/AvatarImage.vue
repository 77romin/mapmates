<script setup>
import { computed, ref, watch } from 'vue'
import { imageUrl } from '@/api/http'

/** 프로필 사진 원. 사진이 없거나 불러오지 못하면 닉네임 첫 글자를 보여 준다. */
const props = defineProps({
  url: { type: String, default: '' },
  name: { type: String, default: '' },
  size: { type: Number, default: 40 },
  off: { type: Boolean, default: false },
})

const failed = ref(false)
watch(() => props.url, () => (failed.value = false))

// 기본 이미지는 글자 원으로 대신한다
const src = computed(() => (props.url && !props.url.endsWith('/default.png') && !failed.value ? imageUrl(props.url) : ''))
const initial = computed(() => (props.off ? '?' : (props.name || '?').slice(0, 1)))
</script>

<template>
  <span class="avatar" :class="{ off }" :style="{ width: size + 'px', height: size + 'px', fontSize: size * 0.42 + 'px' }" aria-hidden="true">
    <img v-if="src" :src="src" alt="" @error="failed = true" />
    <template v-else>{{ initial }}</template>
  </span>
</template>

<style scoped>
.avatar { flex: none; border-radius: var(--mm-r-pill); background: var(--mm-ink); color: #fff; font-weight: 700; display: inline-flex; align-items: center; justify-content: center; overflow: hidden; }
.avatar.off { background: var(--mm-line-strong); color: var(--mm-muted); }
.avatar img { width: 100%; height: 100%; object-fit: cover; }
</style>
