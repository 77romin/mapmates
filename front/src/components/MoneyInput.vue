<script setup>
// 금액 입력 칸. 화면에는 1,000,000 처럼 천 단위 쉼표를 넣어 보여 주고,
// v-model 로는 쉼표 없는 숫자(비어 있으면 '')를 준다.
import { computed, nextTick } from 'vue'

const model = defineModel({ type: [Number, String], default: '' })

const MAX_DIGITS = 12
const withCommas = (digits) => (digits === '' ? '' : Number(digits).toLocaleString('ko-KR'))

const shown = computed(() => (model.value === '' || model.value == null ? '' : withCommas(String(model.value).replace(/\D/g, ''))))

function onInput(e) {
  const el = e.target
  // 커서 오른쪽에 숫자가 몇 개 있었는지 기억해 두었다가, 쉼표를 다시 넣은 뒤 같은 자리에 둔다
  const digitsAfterCaret = el.value.slice(el.selectionStart ?? el.value.length).replace(/\D/g, '').length
  const digits = el.value.replace(/\D/g, '').slice(0, MAX_DIGITS)
  const next = withCommas(digits)
  model.value = digits === '' ? '' : Number(digits)
  el.value = next
  nextTick(() => {
    if (document.activeElement !== el) return
    let pos = next.length
    for (let left = digitsAfterCaret; left > 0 && pos > 0; pos--) if (/\d/.test(next[pos - 1])) left--
    el.setSelectionRange(pos, pos)
  })
}
</script>

<template>
  <input :value="shown" type="text" inputmode="numeric" autocomplete="off" @input="onInput" />
</template>
