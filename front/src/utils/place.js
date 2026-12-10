/** 콘텐츠 유형별 아이콘 (사진이 없는 장소의 자리 표시용) */
const TYPE_ICONS = {
  12: 'bi-binoculars', // 관광지
  14: 'bi-bank', // 문화시설
  15: 'bi-balloon', // 축제공연행사
  25: 'bi-signpost-split', // 여행코스
  28: 'bi-bicycle', // 레포츠
  32: 'bi-house-door', // 숙박
  38: 'bi-bag', // 쇼핑
  39: 'bi-cup-hot', // 음식점
}

export const typeIcon = (contentTypeId) => TYPE_ICONS[contentTypeId] || 'bi-geo-alt'

/** 좌표가 국내(카카오 지도가 그리는 범위)에 있는지 */
export const isInKorea = (m) => m.latitude > 32.5 && m.latitude < 39.5 && m.longitude > 123.5 && m.longitude < 132.5

/** 해외 관광지인지 (국가 코드가 KR 이 아님) */
export const isOverseas = (a) => !!a?.countryCode && a.countryCode !== 'KR'

/** 외부 지도 링크: 국내는 카카오맵, 해외는 구글 지도 */
export const mapLink = (a) => isOverseas(a)
  ? `https://www.google.com/maps/search/?api=1&query=${a.latitude},${a.longitude}`
  : `https://map.kakao.com/link/map/${encodeURIComponent(a.title.replace(/[,/]/g, ' '))},${a.latitude},${a.longitude}`

/** 목록에 보여 줄 지역: 해외는 '파리, 프랑스', 국내는 '서울 종로구' */
export const placeArea = (a) => isOverseas(a)
  ? [a.cityName, a.countryName].filter(Boolean).join(', ')
  : (a.addr1 || '').split(' ').slice(0, 2).join(' ').replace(/특별자치도|특별자치시|특별시|광역시/, '')

/** 콘텐츠 유형 이름 (기본 이미지에 쓰는 짧은 이름) */
const TYPE_NAMES = { 12: '관광지', 14: '문화시설', 15: '축제·행사', 25: '여행코스', 28: '레포츠', 32: '숙박', 38: '쇼핑', 39: '음식점' }
export const typeName = (contentTypeId) => TYPE_NAMES[contentTypeId] || '장소'
