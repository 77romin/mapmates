/** 일정·모집글 화면이 쓰는 코드 표. 서버 enum(Purpose, MateCategory)과 Tour API 시도 코드를 따른다. */

/** 국내 시도. 코드는 Tour API areaCode 다. */
export const SIDOS = [
  { code: 1, label: '서울' }, { code: 2, label: '인천' }, { code: 3, label: '대전' }, { code: 4, label: '대구' },
  { code: 5, label: '광주' }, { code: 6, label: '부산' }, { code: 7, label: '울산' }, { code: 8, label: '세종' },
  { code: 31, label: '경기' }, { code: 32, label: '강원' }, { code: 33, label: '충북' }, { code: 34, label: '충남' },
  { code: 35, label: '경북' }, { code: 36, label: '경남' }, { code: 37, label: '전북' }, { code: 38, label: '전남' },
  { code: 39, label: '제주' },
]
export const sidoLabel = (code) => SIDOS.find((s) => s.code === code)?.label || ''

/** 나라별 기본 통화. 일정 항목 비용은 이 통화로 적는다. */
export const CURRENCY_BY_COUNTRY = { KR: 'KRW', JP: 'JPY', TW: 'TWD', TH: 'THB', VN: 'VND', FR: 'EUR', IT: 'EUR' }

/** 모집글 분류 (D50) */
export const CATEGORIES = [
  { code: 'SEA', label: '바다' }, { code: 'HIKING', label: '등산' }, { code: 'FOOD', label: '맛집' },
  { code: 'PHOTO', label: '사진' }, { code: 'HISTORY', label: '역사' }, { code: 'CITY', label: '도시' },
  { code: 'REST', label: '휴양' },
]
export const categoryLabel = (code) => CATEGORIES.find((c) => c.code === code)?.label || ''

/** 동행 목적 */
export const PURPOSES = [
  { code: 'SIGHTSEEING', label: '관광' }, { code: 'FOOD', label: '맛집 탐방' }, { code: 'PHOTOGRAPHY', label: '사진' },
  { code: 'ACTIVITY', label: '액티비티' }, { code: 'TRANSPORT', label: '이동 같이 하기' }, { code: 'OTHER', label: '기타' },
]
export const purposeLabel = (code) => PURPOSES.find((p) => p.code === code)?.label || ''

const POST_STATUS = { OPEN: '모집 중', CLOSED: '모집 마감', ENDED: '여행 끝남' }
export const postStatusLabel = (code) => POST_STATUS[code] || code || ''

/** 2026-12-28 → 12월 28일 (월) */
export function formatDay(date) {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(date || '')
  if (!m) return ''
  const day = new Date(Date.UTC(+m[1], +m[2] - 1, +m[3]))
  return `${+m[2]}월 ${+m[3]}일 (${'일월화수목금토'[day.getUTCDay()]})`
}

/** 시작일부터 끝 날짜까지 YYYY-MM-DD 목록 */
export function daysBetween(start, end) {
  const out = []
  if (!start || !end || end < start) return out
  const d = new Date(start + 'T00:00:00Z')
  const last = new Date(end + 'T00:00:00Z')
  while (d <= last && out.length < 60) {
    out.push(d.toISOString().slice(0, 10))
    d.setUTCDate(d.getUTCDate() + 1)
  }
  return out
}

/** 오늘 날짜 (브라우저 기준 YYYY-MM-DD) */
export function todayLocal() {
  const d = new Date()
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}

/** ISO UTC(Z) 시각을 브라우저 시각 "12월 28일 18:00" 으로 */
export function formatUtc(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  return `${d.getMonth() + 1}월 ${d.getDate()}일 ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

/** 1500 → 1.5km, 800 → 800m */
export const formatDistance = (m) => (m >= 1000 ? `${(m / 1000).toFixed(1)}km` : `${m}m`)

export const formatMoney = (n, currency = 'KRW') =>
  n == null ? '' : currency === 'KRW' ? `${Number(n).toLocaleString()}원` : `${Number(n).toLocaleString()} ${currency}`
