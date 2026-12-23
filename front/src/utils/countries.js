import { ref } from 'vue'
import { getToken } from '@/api/http'
import { planApi } from '@/api/plan'
import { COUNTRIES } from '@/utils/codes'

/**
 * 여행지 고르기 칸에 쓸 나라 목록. 일정 만들기(B1)와 같은 서버 목록을 받아,
 * 한국과 자주 가는 나라(COUNTRIES)를 앞에 두고 나머지는 가나다순으로 붙인다.
 * 로그인 전이거나 받기에 실패하면 COUNTRIES 만 쓴다. timeZone 은 그 나라의 첫 시간대다.
 */
const list = ref(COUNTRIES)
let loading = null

export function useCountries() {
  if (!loading && getToken()) {
    loading = planApi.countries()
      .then((rows) => {
        const top = new Set(COUNTRIES.map((c) => c.code))
        const rest = rows.filter((c) => !top.has(c.code))
          .map((c) => ({ code: c.code, label: c.label, timeZone: c.zones[0]?.id || 'UTC' }))
          .sort((a, b) => a.label.localeCompare(b.label, 'ko'))
        list.value = [...COUNTRIES, ...rest]
      })
      .catch(() => { loading = null })
  }
  return list
}
