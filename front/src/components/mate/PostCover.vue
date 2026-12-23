<script setup>
import { computed, ref, watch } from 'vue'
import { imageUrl } from '@/api/http'
import { categoryLabel } from '@/utils/trip'

/**
 * 모집글 사진 자리. 장소 사진이 있으면 보이고, 없거나(서버 기본 그림 경로 포함) 못 불러오면
 * 분류마다 다른 색과 아이콘으로 채운다. 카드가 회색 상자로만 보이지 않게 한다.
 */
const props = defineProps({
  url: { type: String, default: '' },
  category: { type: String, default: '' },
})
const broken = ref(false)
watch(() => props.url, () => (broken.value = false))

const ICONS = { SEA: 'bi-water', HIKING: 'bi-tree', FOOD: 'bi-cup-hot', PHOTO: 'bi-camera', HISTORY: 'bi-bank', CITY: 'bi-buildings', REST: 'bi-sun' }
const hasPhoto = computed(() => !!props.url && !props.url.endsWith('/default.png') && !broken.value)
const icon = computed(() => ICONS[props.category] || 'bi-map')
</script>

<template>
  <img v-if="hasPhoto" :src="imageUrl(url)" alt="" loading="lazy" class="post-cover" @error="broken = true" />
  <div v-else class="post-cover placeholder-cover" :class="'cat-' + (category || 'NONE').toLowerCase()" aria-hidden="true">
    <i class="bi" :class="icon"></i>
    <span v-if="category">{{ categoryLabel(category) }}</span>
  </div>
</template>

<style scoped>
.post-cover { display: block; width: 100%; height: 100%; object-fit: cover; }
.placeholder-cover {
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: .25rem;
  color: #fff; background: linear-gradient(135deg, #8fa3b8, #5f7690);
}
.placeholder-cover i { font-size: 2rem; line-height: 1; opacity: .95; }
.placeholder-cover span { font-size: .8rem; font-weight: 600; letter-spacing: .02em; opacity: .9; }
.cat-sea { background: linear-gradient(135deg, #5cc2e0, #2a7fb8); }
.cat-hiking { background: linear-gradient(135deg, #7cc48a, #3e8a57); }
.cat-food { background: linear-gradient(135deg, #ffa27f, #e0613e); }
.cat-photo { background: linear-gradient(135deg, #b39ddb, #7656b8); }
.cat-history { background: linear-gradient(135deg, #d9b47a, #a9783a); }
.cat-city { background: linear-gradient(135deg, #7f8fb3, #3e4d73); }
.cat-rest { background: linear-gradient(135deg, #ffd36e, #f0a23a); }
</style>
