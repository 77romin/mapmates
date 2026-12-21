import { defineStore } from 'pinia'

let seq = 0

/** 화면 아래에 잠깐 떴다 사라지는 알림. 실패 알림은 조금 더 오래 둔다. */
export const useToastStore = defineStore('toast', {
  state: () => ({ items: [] }),
  actions: {
    show(message, kind = 'ok') {
      const id = ++seq
      this.items.push({ id, message, kind })
      setTimeout(() => this.dismiss(id), kind === 'error' ? 5000 : 3000)
    },
    ok(message) {
      this.show(message, 'ok')
    },
    error(message) {
      this.show(message, 'error')
    },
    dismiss(id) {
      this.items = this.items.filter((t) => t.id !== id)
    },
  },
})
