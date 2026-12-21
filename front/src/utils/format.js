const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

/**
 * 서버가 준 현지 시각 문자열(예: 2027-03-10T11:00+09:00)을 적힌 그대로 나눈다.
 * 브라우저 시간대로 바꾸지 않는다. 교토 11시 일정은 어디서 보든 11시여야 한다.
 */
function parts(local) {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(local || '')
  if (!m) return null
  const [, y, mo, d, h, mi] = m
  const weekday = WEEKDAYS[new Date(Date.UTC(+y, +mo - 1, +d)).getUTCDay()]
  return { y: +y, mo: +mo, d: +d, time: `${h}:${mi}`, weekday }
}

/** 3월 10일 (수) 11:00 */
export function formatLocal(local) {
  const p = parts(local)
  return p ? `${p.mo}월 ${p.d}일 (${p.weekday}) ${p.time}` : ''
}

/** 3월 10일 (수) 11:00 ~ 13:00. 날짜가 다르면 끝도 날짜까지 적는다. */
export function formatRange(start, end) {
  const s = parts(start)
  const e = parts(end)
  if (!s) return ''
  if (!e) return formatLocal(start)
  const sameDay = s.y === e.y && s.mo === e.mo && s.d === e.d
  return `${formatLocal(start)} ~ ${sameDay ? e.time : formatLocal(end)}`
}

/** 2026. 12. 14. */
export function formatDate(local) {
  const p = parts(local)
  return p ? `${p.y}. ${p.mo}. ${p.d}.` : ''
}

/** 시간대 이름에서 도시만 보여 준다. Asia/Tokyo → Tokyo */
export function zoneCity(timeZone) {
  return (timeZone || '').split('/').pop().replaceAll('_', ' ')
}
