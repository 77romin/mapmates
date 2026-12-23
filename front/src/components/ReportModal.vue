<script setup>
import { computed, ref } from 'vue'
import BaseModal from '@/components/BaseModal.vue'
import { memberApi, reportApi } from '@/api'
import { useToastStore } from '@/stores/toast'
import { REPORT_REASONS } from '@/utils/codes'

/**
 * 회원·댓글·평가 신고 (G1). applicationId 를 주면 어느 동행에서 생긴 일인지, commentId 를 주면 어느 댓글인지,
 * reviewId 를 주면 내가 받은 어느 평가인지 함께 남긴다.
 * canBlock 이면 "함께 차단" 을 고를 수 있고(S12), 차단까지 되면 blocked 를 알린다.
 */
const props = defineProps({
  member: { type: Object, required: true },
  applicationId: { type: Number, default: null },
  commentId: { type: Number, default: null },
  reviewId: { type: Number, default: null },
  canBlock: { type: Boolean, default: false },
})
const emit = defineEmits(['close', 'blocked'])
const toast = useToastStore()

/**
 * 글(댓글·평가)을 신고할 때는 글에 맞는 사유만 보여 준다. "허위 프로필", "약속에 나오지 않음" 은 사람에 대한 사유다.
 * 평가가 사실과 다르다는 신고는 서버 사유에 따로 없어 "기타" 로 보내고 내용은 아래 칸에 받는다.
 */
const reasons = computed(() => {
  if (props.reviewId) return REPORT_REASONS.filter((r) => ['ABUSE', 'OTHER'].includes(r.code))
    .map((r) => (r.code === 'OTHER' ? { ...r, label: '사실과 다른 내용·기타' } : r))
  if (props.commentId) return REPORT_REASONS.filter((r) => ['HARASSMENT', 'ABUSE', 'OTHER'].includes(r.code))
  return REPORT_REASONS
})

const reason = ref('')
const detail = ref('')
const alsoBlock = ref(false)
const error = ref('')
const sending = ref(false)

async function submit() {
  if (!reason.value) {
    error.value = '신고 사유를 골라 주세요'
    return
  }
  sending.value = true
  error.value = ''
  try {
    await reportApi.create({
      reportedId: props.member.memberId,
      targetType: props.commentId ? 'COMMENT' : props.reviewId ? 'REVIEW' : 'MEMBER',
      applicationId: props.applicationId,
      commentId: props.commentId,
      reviewId: props.reviewId,
      reason: reason.value,
      detail: detail.value,
    })
  } catch (e) {
    error.value = e.message
    sending.value = false
    return
  }
  // 신고는 이미 접수됐다. 차단이 실패해도 신고를 다시 보내게 하지 않는다
  try {
    if (props.canBlock && alsoBlock.value) {
      await memberApi.block(props.member.memberId)
      toast.ok('신고를 접수하고 차단했어요. 운영자가 확인할게요')
      emit('blocked')
    } else {
      toast.ok('신고를 접수했어요. 운영자가 확인할게요')
    }
  } catch (e) {
    if (e.code === 'ALREADY_BLOCKED') {
      toast.ok('신고를 접수했어요. 이미 차단한 회원이에요')
      emit('blocked')
    } else {
      toast.error(`신고는 접수했지만 차단하지 못했어요. ${e.message}`)
    }
  } finally {
    emit('close')
    sending.value = false
  }
}
</script>

<template>
  <BaseModal :title="commentId ? '댓글 신고' : reviewId ? '받은 평가 신고' : `${member.nickname}님 신고`" @close="emit('close')">
    <form novalidate @submit.prevent="submit">
      <fieldset class="mb-3">
        <legend class="form-label fs-6">어떤 문제가 있었나요?</legend>
        <p v-if="reviewId" class="form-text mt-0">{{ member.nickname }}님이 남긴 평가를 운영자가 확인해요. 부당한 평가로 판단되면 숨기고 평점에서 빼요.</p>
        <div v-for="r in reasons" :key="r.code" class="form-check">
          <input :id="`reason-${r.code}`" v-model="reason" class="form-check-input" type="radio" name="reason" :value="r.code" />
          <label class="form-check-label" :for="`reason-${r.code}`">{{ r.label }}</label>
        </div>
      </fieldset>
      <div class="mb-3">
        <label class="form-label" for="report-detail">자세한 내용 <span class="text-secondary">(선택)</span></label>
        <textarea id="report-detail" v-model="detail" class="form-control" rows="4" maxlength="1000" :placeholder="reviewId ? '평가의 어떤 점이 사실과 다른지 적어 주세요' : '언제, 어떤 일이 있었는지 적어 주세요'"></textarea>
        <div class="form-text text-end">{{ detail.length }} / 1000</div>
      </div>
      <div v-if="canBlock" class="form-check mb-3">
        <input id="report-block" v-model="alsoBlock" class="form-check-input" type="checkbox" />
        <label class="form-check-label" for="report-block">이 여행자를 함께 차단하기</label>
        <div class="form-text">서로의 추천과 모집글에서 보이지 않게 돼요. 내 정보에서 풀 수 있어요.</div>
      </div>
      <p v-if="error" class="text-danger small" role="alert">{{ error }}</p>
      <div class="d-flex justify-content-end gap-2">
        <button type="button" class="btn mm-btn-quiet" @click="emit('close')">닫기</button>
        <button type="submit" class="btn btn-coral" :disabled="sending">신고하기</button>
      </div>
    </form>
  </BaseModal>
</template>
