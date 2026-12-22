<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AdminTabs from '@/components/AdminTabs.vue'
import BaseModal from '@/components/BaseModal.vue'
import { adminApi } from '@/api'
import { useToastStore } from '@/stores/toast'
import { formatLocal } from '@/utils/format'

/** 관리자 마일리지 (S25): 이력 조회(H9)와 정정(H8). */
const toast = useToastStore()
const SIZE = 20
const list = reactive({ memberId: '', page: 1, total: 0, items: [], loading: true, error: '' })
const pageCount = computed(() => Math.max(1, Math.ceil(list.total / SIZE)))

async function load() {
  list.loading = true
  list.error = ''
  try {
    const res = await adminApi.mileage({ page: list.page, size: SIZE, ...(list.memberId ? { memberId: list.memberId } : {}) })
    list.items = res.items
    list.total = res.total
  } catch (e) {
    list.error = e.message
  } finally {
    list.loading = false
  }
}
onMounted(load)

function search() {
  list.page = 1
  load()
}
function goPage(page) {
  list.page = page
  load()
}

const editing = ref(false)
const form = reactive({ memberId: '', nickname: '', applicationId: '', amount: '', reason: '', error: '', sending: false })

/** row 를 주면 그 회원·동행을 채워서 연다. */
function open(row) {
  Object.assign(form, {
    memberId: row?.memberId ?? (list.memberId || ''), nickname: row?.nickname ?? '', applicationId: row?.applicationId ?? '',
    amount: '', reason: '', error: '', sending: false,
  })
  editing.value = true
}

async function save() {
  const amount = Number(form.amount)
  if (!form.memberId) return (form.error = '회원 번호를 적어 주세요')
  if (!Number.isInteger(amount) || amount === 0) return (form.error = '더하거나 뺄 마일리지를 0 이 아닌 정수로 적어 주세요')
  if (!form.reason.trim()) return (form.error = '정정하는 이유를 적어 주세요')
  form.error = ''
  form.sending = true
  try {
    const res = await adminApi.correctMileage({
      memberId: Number(form.memberId), applicationId: form.applicationId ? Number(form.applicationId) : null, amount, reason: form.reason.trim(),
    })
    toast.ok(`정정했어요. 지금 ${res.totalMileage.toLocaleString()} miles 예요`)
    editing.value = false
    await load()
  } catch (e) {
    form.error = e.message
  } finally {
    form.sending = false
  }
}

const signed = (amount) => `${amount > 0 ? '+' : ''}${amount.toLocaleString()}`
</script>

<template>
  <div class="mm-page">
    <h1 class="mm-title mb-3">관리자</h1>
    <AdminTabs />

    <form class="d-flex flex-wrap align-items-end gap-2 mb-4" @submit.prevent="search">
      <div>
        <label class="form-label small mb-1" for="mileage-member">회원 번호</label>
        <input id="mileage-member" v-model.trim="list.memberId" class="form-control form-control-sm" inputmode="numeric" pattern="[0-9]*" placeholder="전체" style="width: 8rem" />
      </div>
      <button type="submit" class="btn mm-btn-quiet btn-sm">조회</button>
      <span class="small text-secondary ms-2">{{ list.total }}건</span>
      <button type="button" class="btn btn-coral btn-sm ms-auto" @click="open()">마일리지 정정</button>
    </form>

    <div v-if="list.loading && !list.items.length" aria-busy="true" aria-label="마일리지 이력을 불러오는 중">
      <div class="mm-card p-4"><div class="mm-skel mm-skel-line w-75"></div><div class="mm-skel mm-skel-line w-50"></div></div>
    </div>

    <div v-else-if="list.error" class="mm-empty">
      <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
      <p>{{ list.error }}</p>
      <button type="button" class="btn mm-btn-quiet" @click="load">다시 불러오기</button>
    </div>

    <div v-else-if="!list.items.length" class="mm-empty">
      <i class="bi bi-coin" aria-hidden="true"></i>
      <p>{{ list.memberId ? '이 회원의 마일리지 이력이 없어요.' : '아직 마일리지 이력이 없어요.' }}</p>
    </div>

    <!-- position-relative: 표 안의 visually-hidden(absolute)이 가로 스크롤 영역 밖으로 나가 좁은 화면에서 페이지 전체가 옆으로 밀리지 않게 한다 -->
    <div v-else class="mm-card table-responsive position-relative">
      <table class="table align-middle m-0">
        <thead>
          <tr><th scope="col">번호</th><th scope="col">회원</th><th scope="col">구분</th><th scope="col" class="text-end">마일리지</th><th scope="col">동행</th><th scope="col">이유</th><th scope="col">시각</th><th scope="col"><span class="visually-hidden">정정</span></th></tr>
        </thead>
        <tbody>
          <tr v-for="row in list.items" :key="row.ledgerId">
            <td class="text-secondary">{{ row.ledgerId }}</td>
            <td>{{ row.nickname }} <span class="text-secondary small">#{{ row.memberId }}</span></td>
            <td><span class="badge rounded-pill" :class="row.eventType === 'EARN' ? 'badge-ok' : 'badge-soft'">{{ row.eventType === 'EARN' ? '적립' : '정정' }}</span></td>
            <td class="text-end amount" :class="{ minus: row.amount < 0 }">{{ signed(row.amount) }}</td>
            <td class="text-secondary">{{ row.applicationId ? `#${row.applicationId}` : '–' }}</td>
            <td class="small">{{ row.reason || '–' }}</td>
            <td class="small text-secondary text-nowrap">{{ formatLocal(row.createdAt) }}</td>
            <td class="text-end"><button type="button" class="btn btn-link btn-sm text-secondary text-nowrap p-0" @click="open(row)">정정</button></td>
          </tr>
        </tbody>
      </table>
    </div>

    <nav v-if="pageCount > 1" class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="쪽 이동">
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page <= 1" @click="goPage(list.page - 1)">이전</button>
      <span class="small text-secondary">{{ list.page }} / {{ pageCount }}</span>
      <button type="button" class="btn mm-btn-quiet btn-sm" :disabled="list.page >= pageCount" @click="goPage(list.page + 1)">다음</button>
    </nav>

    <BaseModal v-if="editing" title="마일리지 정정" @close="editing = false">
      <form novalidate @submit.prevent="save">
        <p class="small text-secondary">이력은 지우지 않고 정정 한 줄을 더해요. 가진 것보다 많이 뺄 수는 없어요.</p>
        <div class="row g-2 mb-3">
          <div class="col-6">
            <label class="form-label" for="fix-member">회원 번호</label>
            <input id="fix-member" v-model.trim="form.memberId" class="form-control" inputmode="numeric" />
            <div v-if="form.nickname" class="form-text">{{ form.nickname }}</div>
          </div>
          <div class="col-6">
            <label class="form-label" for="fix-application">동행 번호 <span class="text-secondary">(선택)</span></label>
            <input id="fix-application" v-model.trim="form.applicationId" class="form-control" inputmode="numeric" />
          </div>
        </div>
        <label class="form-label" for="fix-amount">마일리지</label>
        <input id="fix-amount" v-model.trim="form.amount" class="form-control mb-1" inputmode="numeric" placeholder="예: -100 또는 50" />
        <div class="form-text mb-3">빼려면 앞에 - 를 붙여 주세요.</div>
        <label class="form-label" for="fix-reason">이유</label>
        <input id="fix-reason" v-model="form.reason" class="form-control mb-3" maxlength="200" placeholder="예: 중복 적립 정정" />
        <p v-if="form.error" class="text-danger small" role="alert">{{ form.error }}</p>
        <div class="d-flex justify-content-end gap-2">
          <button type="button" class="btn mm-btn-quiet" @click="editing = false">닫기</button>
          <button type="submit" class="btn btn-coral" :disabled="form.sending">정정하기</button>
        </div>
      </form>
    </BaseModal>
  </div>
</template>

<style scoped>
.table th { font-size: var(--mm-fs-xs); font-weight: 600; color: var(--mm-muted); white-space: nowrap; }
.amount { font-weight: 700; color: var(--mm-success-dark); font-variant-numeric: tabular-nums; }
.amount.minus { color: var(--mm-danger); }
</style>
