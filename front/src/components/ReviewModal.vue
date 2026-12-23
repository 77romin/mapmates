<script>
// 평가를 쓰다가 신고 창으로 넘어가면 이 창이 닫힌다. 다시 열었을 때 이어 쓰도록 쓰던 내용을 동행별로 잠깐 들고 있는다.
const drafts = new Map()
</script>

<script setup>
import { reactive, ref } from 'vue'
import BaseModal from '@/components/BaseModal.vue'
import { companionApi } from '@/api'

/** 동행 평가 (S08, F1). 다섯 항목을 1~5 로 고르고 한 줄 평을 남긴다. */
const props = defineProps({ companion: { type: Object, required: true } })
const emit = defineEmits(['close', 'done', 'report'])

const ITEMS = [
  { key: 'promise', label: '약속을 잘 지켰나요?' },
  { key: 'manner', label: '매너가 좋았나요?' },
  { key: 'communication', label: '소통이 잘 됐나요?' },
  { key: 'participation', label: '일정에 적극적이었나요?' },
  { key: 'rejoin', label: '다시 함께하고 싶나요?' },
]
const form = reactive({ promise: 0, manner: 0, communication: 0, participation: 0, rejoin: 0, comment: '', ...drafts.get(props.companion.applicationId) })

function toReport() {
  drafts.set(props.companion.applicationId, { ...form })
  emit('report')
}
const error = ref('')
const sending = ref(false)

async function submit() {
  if (ITEMS.some((i) => !form[i.key])) {
    error.value = '다섯 항목을 모두 골라 주세요'
    return
  }
  sending.value = true
  error.value = ''
  try {
    const res = await companionApi.review(props.companion.applicationId, { ...form })
    drafts.delete(props.companion.applicationId)
    emit('done', res)
  } catch (e) {
    error.value = e.message
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <BaseModal :title="`${companion.counterpart.nickname}님 평가`" @close="emit('close')">
    <form novalidate @submit.prevent="submit">
      <p class="small text-secondary">평가는 동행을 완료한 날부터 7일 동안 쓸 수 있어요. 두 사람이 모두 쓰거나 7일이 지나면 서로에게 공개돼요. 쓴 뒤에는 고칠 수 없어요.</p>

      <fieldset v-for="item in ITEMS" :key="item.key" class="rate">
        <legend>{{ item.label }}</legend>
        <div class="stars" role="radiogroup" :aria-label="item.label">
          <button v-for="n in 5" :key="n" type="button" role="radio" :aria-checked="form[item.key] === n" :aria-label="`${n}점`"
            :class="{ on: n <= form[item.key] }" @click="form[item.key] = n; error = ''">
            <i :class="['bi', n <= form[item.key] ? 'bi-star-fill' : 'bi-star']" aria-hidden="true"></i>
          </button>
          <span class="picked">{{ form[item.key] ? `${form[item.key]}점` : '' }}</span>
        </div>
      </fieldset>

      <label class="form-label mt-2" for="review-comment">한 줄 평 <span class="text-secondary">(선택)</span></label>
      <textarea id="review-comment" v-model="form.comment" class="form-control" rows="3" maxlength="300" placeholder="함께한 여행은 어땠나요?"></textarea>
      <div class="form-text text-end mb-3">{{ form.comment.length }} / 300</div>

      <p v-if="error" class="text-danger small" role="alert">{{ error }}</p>
      <div class="d-flex align-items-center justify-content-end gap-2">
        <button v-if="!companion.counterpart.withdrawn" type="button" class="btn btn-link btn-sm text-secondary p-0 me-auto" @click="toReport">문제가 있었다면 신고하기</button>
        <button type="button" class="btn mm-btn-quiet" @click="emit('close')">닫기</button>
        <button type="submit" class="btn btn-coral" :disabled="sending">평가 남기기</button>
      </div>
    </form>
  </BaseModal>
</template>

<style scoped>
.rate { border: 0; padding: 0; margin: 0 0 var(--mm-sp-3); }
.rate legend { font-size: var(--mm-fs-sm); font-weight: 600; color: var(--mm-ink); margin-bottom: var(--mm-sp-1); float: none; }
.stars { display: flex; align-items: center; gap: 2px; }
.stars button { border: 0; background: transparent; padding: 4px 6px; font-size: 1.4rem; line-height: 1; color: var(--mm-line-strong); border-radius: var(--mm-r-sm); }
.stars button.on { color: var(--mm-coral); }
.stars button:focus-visible { outline: 0; box-shadow: 0 0 0 0.2rem rgba(255, 107, 74, 0.3); }
.picked { margin-left: var(--mm-sp-2); font-size: var(--mm-fs-sm); color: var(--mm-muted); min-width: 2.5em; }
</style>
