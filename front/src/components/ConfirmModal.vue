<script setup>
import BaseModal from '@/components/BaseModal.vue'

/** 되돌리기 어려운 동작 앞에서 한 번 더 묻는다. confirmLabel 은 실제로 일어나는 일을 그대로 적는다. */
defineProps({
  title: { type: String, required: true },
  message: { type: String, required: true },
  confirmLabel: { type: String, required: true },
  busy: { type: Boolean, default: false },
})
const emit = defineEmits(['close', 'confirm'])
</script>

<template>
  <BaseModal :title="title" @close="emit('close')">
    <p class="pre-line">{{ message }}</p>
    <div class="d-flex justify-content-end gap-2">
      <button type="button" class="btn mm-btn-quiet" @click="emit('close')">닫기</button>
      <button type="button" class="btn btn-coral" :disabled="busy" @click="emit('confirm')">{{ confirmLabel }}</button>
    </div>
  </BaseModal>
</template>
