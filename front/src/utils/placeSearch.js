// 한글로 알려진 명칭을 보완한다. 좌표는 반드시 선택한 국가의 장소 검색에서 가져온다.
const landmarks = {
  FR: ['에펠탑|Eiffel Tower', '루브르 박물관|Louvre Museum', '오르세 미술관|Museum of Orsay', '에투알 개선문|Arc de Triomphe'],
  JP: ['도쿄 타워|Tokyo Tower', '도쿄 스카이트리|Tokyo Skytree', '오사카성|Osaka Castle', '센소지|Senso-ji'],
  TW: ['타이베이 101|Taipei 101', '타이베이역|Taipei Main Station'],
  ES: ['프라도 미술관|Museo Nacional del Prado', '사그라다 파밀리아|Sagrada Familia'],
  IT: ['콜로세움|Colosseum', '트레비 분수|Trevi Fountain'],
  US: ['자유의 여신상|Statue of Liberty', '센트럴 파크|Central Park'],
  GB: ['빅 벤|Big Ben', '타워 브리지|Tower Bridge'],
}
const key = text => text.normalize('NFKC').toLowerCase().replace(/[\s\p{P}]/gu, '')

export async function placeNames(query, country, signal) {
  if (!/[가-힣]/.test(query)) return []
  const term = key(query)
  const matches = (landmarks[country] || []).map(pair => pair.split('|'))
    .filter(([ko]) => key(ko).startsWith(term))
  if (matches.length) return matches
  const params = new URLSearchParams({
    action: 'wbsearchentities', language: 'ko', uselang: 'en', format: 'json', origin: '*', limit: 8, search: query,
  })
  const response = await fetch('https://www.wikidata.org/w/api.php?' + params,
    { signal, credentials: 'omit', referrerPolicy: 'no-referrer' })
  if (!response.ok) throw new Error('한글 명칭 조회 실패')
  const data = await response.json()
  for (const { label, match } of data.search || []) {
    if (label && match?.text && key(match.text).startsWith(term) && !matches.some(([ko]) => ko === match.text)) {
      matches.push([match.text, label])
    }
  }
  return matches.sort(([a], [b]) => Number(key(b) === term) - Number(key(a) === term)).slice(0, 4)
}

export function uniquePlaces(places) {
  const out = []
  for (const place of places) {
    if (!place.title || place.lat == null || place.lng == null) continue
    const names = [place.title, place.original].filter(Boolean).map(key)
    const duplicate = out.some(other => {
      if (place.osmId && place.osmId === other.osmId) return true
      if (![other.title, other.original].filter(Boolean).some(name => names.includes(key(name)))) return false
      const dx = (place.lng - other.lng) * Math.cos(place.lat * Math.PI / 180)
      return Math.hypot(dx, place.lat - other.lat) * 111320 < (place.transit ? 300 : 120)
    })
    if (!duplicate) out.push(place)
  }
  return out
}

export function rankPlaces(places, alias) {
  if (!alias) return places
  const [ko, en] = alias
  const exact = place => key(place.title) === key(en)
  // 이름을 바꾸기 전에 원래 명칭으로 정렬한다. 같은 이름이면 명소를 정류장보다 먼저 보여 준다.
  const score = place => exact(place) ? (place.transit ? 1 : 2) : 0
  return [...places].sort((a, b) => score(b) - score(a)).map(place => ko !== en && exact(place)
    ? { ...place, title: ko.slice(0, 150), original: place.title } : place)
}
