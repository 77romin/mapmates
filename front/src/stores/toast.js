import { defineStore } from 'pinia'

let seq = 0
/** 알림 id 마다 사라지게 할 타이머 */
const timers = new Map()

/**
 * 화면 아래에 잠깐 떴다 사라지는 알림. 실패 알림은 조금 더 오래 둔다.
 * 같은 알림이 이미 떠 있으면 새로 쌓지 않고, 그 알림이 떠 있는 시간만 처음부터 다시 센다.
 */
export const useToastStore = defineStore('toast', {
  state: () => ({ items: [] }),
  actions: {
    show(message, kind = 'ok') {
      const same = this.items.find((t) => t.message === message && t.kind === kind)
      const id = same ? same.id : ++seq
      if (same) clearTimeout(timers.get(id))
      else this.items.push({ id, message, kind })
      timers.set(id, setTimeout(() => this.dismiss(id), kind === 'error' ? 5000 : 3000))
    },
    ok(message) {
      this.show(message, 'ok')
    },
    error(message) {
      this.show(message, 'error')
    },
    dismiss(id) {
      clearTimeout(timers.get(id))
      timers.delete(id)
      this.items = this.items.filter((t) => t.id !== id)
    },
  },
})
