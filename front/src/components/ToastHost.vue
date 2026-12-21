<script setup>
import { useToastStore } from '@/stores/toast'

const toast = useToastStore()
</script>

<template>
  <!-- 결과 알림은 화면 낭독기도 읽도록 live 영역에 둔다 -->
  <div class="toast-host" role="status" aria-live="polite">
    <div v-for="t in toast.items" :key="t.id" class="toast-item" :class="t.kind">
      <i :class="['bi', t.kind === 'error' ? 'bi-exclamation-circle' : 'bi-check-circle']" aria-hidden="true"></i>
      <span>{{ t.message }}</span>
      <button type="button" class="toast-close" aria-label="알림 닫기" @click="toast.dismiss(t.id)">
        <i class="bi bi-x" aria-hidden="true"></i>
      </button>
    </div>
  </div>
</template>

<style scoped>
.toast-host { position: fixed; left: 50%; top: calc(var(--mm-nav-h) + var(--mm-sp-3)); transform: translateX(-50%); z-index: 1100; display: flex; flex-direction: column; gap: var(--mm-sp-2); width: min(92vw, 420px); }
.toast-item { display: flex; align-items: center; gap: var(--mm-sp-2); background: var(--mm-ink); color: #fff; border-radius: var(--mm-r-md); padding: var(--mm-sp-3) var(--mm-sp-4); box-shadow: var(--mm-shadow-3); font-size: var(--mm-fs-sm); }
.toast-item.error { background: var(--mm-danger); }
.toast-item span { flex: 1; }
.toast-close { border: 0; background: transparent; color: inherit; padding: 0 var(--mm-sp-1); border-radius: var(--mm-r-sm); }
.toast-close:hover { background: rgba(255, 255, 255, 0.16); }
</style>
