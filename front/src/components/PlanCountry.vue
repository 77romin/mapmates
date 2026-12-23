<script setup>
import { computed, ref } from 'vue'

const props = defineProps({ countries: { type: Array, required: true }, selected: String, disabled: Boolean })
const emit = defineEmits(['select'])
const term = ref('')
const open = ref(false)
const chosen = computed(() => props.countries.find(c => c.code === props.selected))
const matches = computed(() => {
  const query = term.value.trim().toLowerCase()
  return props.countries.filter(c => [c.label, c.english, c.code].some(v => v.toLowerCase().includes(query)))
    .sort((a, b) => Number(b.code.toLowerCase() === query) - Number(a.code.toLowerCase() === query)
      || Number(b.label.startsWith(query)) - Number(a.label.startsWith(query)) || a.label.localeCompare(b.label, 'ko'))
})
function choose(country) {
  if (!country || props.disabled) return
  emit('select', country)
  term.value = ''
  open.value = false
}
</script>

<template>
  <div class="country" @focusout="!$event.currentTarget.contains($event.relatedTarget) && (open = false)" @keydown.esc="open = false">
    <label for="plan-country" class="form-label">여행할 나라</label>
    <input id="plan-country" type="search" class="form-control" :disabled="disabled" autocomplete="off"
      :value="open ? term : chosen?.label" :placeholder="open ? '나라 이름 또는 코드 검색' : '나라 선택'"
      :aria-expanded="open" aria-controls="plan-countries" @focus="term = ''; open = true" @click="open = true"
      @input="term = $event.target.value; open = true" @keydown.enter.prevent="!$event.isComposing && open && choose(matches[0])" />
    <div v-show="open" id="plan-countries" class="options">
      <button v-for="c in matches" :key="c.code" type="button" @mousedown.prevent @click="choose(c)">
        <strong>{{ c.label }}</strong> {{ c.english }} <span>{{ c.code }}</span>
      </button>
      <div v-if="!matches.length" class="p-2 text-secondary">검색 결과가 없어요.</div>
    </div>
  </div>
</template>

<style scoped>
.country { position: relative; }
.options { position: absolute; inset-inline: 0; z-index: 4; background: white; max-height: 210px; overflow-y: auto; border: 1px solid var(--mm-line); border-radius: 12px; box-shadow: var(--mm-shadow-2); }
.options button { width: 100%; display: flex; gap: 8px; padding: 11px 13px; background: white; border: none; color: var(--mm-muted); font-size: 14px; text-align: left; }
.options strong { color: var(--mm-ink); }
.options span { margin-left: auto; }
.options button:hover, .options button:focus-visible { background: var(--mm-route-tint); }
</style>
