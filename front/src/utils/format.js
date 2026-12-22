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

/**
 * 그 시간대의 그 날짜 0시를 시간대가 붙은 문자열로 만든다. 예: ('2027-03-10', 'Asia/Tokyo') → 2027-03-10T00:00:00+09:00
 * addDays 로 며칠 뒤의 0시를 구한다.
 */
export function zonedMidnight(date, timeZone, addDays = 0) {
  const [y, m, d] = date.split('-').map(Number)
  const day = new Date(Date.UTC(y, m - 1, d + addDays))
  const ymd = day.toISOString().slice(0, 10)
  // 그 날 정오(UTC)가 그 시간대에서 몇 시인지 보고 시차를 구한다
  const noon = new Date(Date.UTC(day.getUTCFullYear(), day.getUTCMonth(), day.getUTCDate(), 12))
  const parts = Object.fromEntries(new Intl.DateTimeFormat('en-US', { timeZone, hourCycle: 'h23', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }).formatToParts(noon).map((p) => [p.type, p.value]))
  const local = Date.UTC(+parts.year, +parts.month - 1, +parts.day, +parts.hour, +parts.minute)
  const offset = Math.round((local - noon.getTime()) / 60000)
  const sign = offset < 0 ? '-' : '+'
  const abs = Math.abs(offset)
  const pad = (n) => String(n).padStart(2, '0')
  return `${ymd}T00:00:00${sign}${pad(Math.floor(abs / 60))}:${pad(abs % 60)}`
}

/** 150 → 2시간 30분 */
export function formatMinutes(minutes) {
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return [h ? `${h}시간` : '', m ? `${m}분` : ''].filter(Boolean).join(' ') || '0분'
}

/**
 * 시간대를 나라 이름으로 보여 준다. Asia/Tokyo → 일본.
 * 시간대 이름은 도시와 달라 헷갈려서(교토 일정에 "Tokyo") 나라로 쓰고, 표에 없으면 시간대의 도시 이름을 쓴다.
 */
const ZONE_LABELS = {
  'Asia/Seoul': '한국', 'Asia/Tokyo': '일본', 'Asia/Shanghai': '중국', 'Asia/Taipei': '대만', 'Asia/Hong_Kong': '홍콩',
  'Asia/Bangkok': '태국', 'Asia/Ho_Chi_Minh': '베트남', 'Asia/Singapore': '싱가포르', 'Asia/Manila': '필리핀',
  'Europe/Paris': '프랑스', 'Europe/London': '영국', 'Europe/Rome': '이탈리아', 'Europe/Madrid': '스페인', 'America/New_York': '미국 동부',
}
export function zoneCity(timeZone) {
  return ZONE_LABELS[timeZone] || (timeZone || '').split('/').pop().replaceAll('_', ' ')
}
