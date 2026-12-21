<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

/** 공용 모달. 바깥을 누르거나 Esc 를 누르면 닫힌다. 열릴 때 안의 첫 입력으로 초점을 옮기고, 닫히면 원래 자리로 돌려준다. */
defineProps({ title: { type: String, required: true } })
const emit = defineEmits(['close'])

const body = ref(null)
let opener = null

const onKey = (e) => e.key === 'Escape' && emit('close')

onMounted(() => {
  opener = document.activeElement
  document.addEventListener('keydown', onKey)
  const first = body.value?.querySelector('input, select, textarea, button:not(.btn-close)') || body.value?.querySelector('button')
  first?.focus()
})
onBeforeUnmount(() => {
  document.removeEventListener('keydown', onKey)
  opener?.focus?.()
})
</script>

<template>
  <div class="mm-modal" @mousedown.self="emit('close')">
    <div ref="body" class="mm-modal-body" role="dialog" aria-modal="true" :aria-label="title">
      <div class="d-flex align-items-start justify-content-between gap-3 mb-3">
        <h2 class="mm-title fs-5 mb-0">{{ title }}</h2>
        <button type="button" class="btn-close" aria-label="닫기" @click="emit('close')"></button>
      </div>
      <slot />
    </div>
  </div>
</template>
