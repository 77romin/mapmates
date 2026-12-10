<script setup>
import { computed, defineAsyncComponent } from 'vue'
import KakaoMap from './KakaoMap.vue'
import { isInKorea } from '@/utils/place'

/**
 * 국내면 카카오 지도, 해외면 Leaflet 지도(WorldMap)를 보여 준다. props·이벤트는 두 지도가 같다.
 * overseas 를 주지 않으면 핀 위치로 정한다: 국외 핀이 국내 핀보다 많으면 해외 지도.
 */
// Leaflet 은 해외 지도를 처음 띄울 때만 불러온다
const WorldMap = defineAsyncComponent(() => import('./WorldMap.vue'))

defineOptions({ inheritAttrs: false })
const props = defineProps({
  overseas: { type: Boolean, default: null },
  markers: { type: Array, default: () => [] },
})
const world = computed(() => {
  if (props.overseas !== null) return props.overseas
  const outside = props.markers.filter((m) => !isInKorea(m)).length
  return outside > props.markers.length - outside
})
</script>

<template>
  <WorldMap v-if="world" key="world" :markers="markers" v-bind="$attrs" />
  <KakaoMap v-else key="kakao" :markers="markers" v-bind="$attrs" />
</template>
