// 저장소가 차단된 브라우저에서도 현재 탭에서는 안내를 반복하지 않는다.
const seen = new Set()
export function hasSeen(key) {
  try { return seen.has(key) || localStorage.getItem(key) === '1' }
  catch { return seen.has(key) }
}
export function markSeen(key) {
  seen.add(key)
  try { localStorage.setItem(key, '1') } catch { /* 메모리에만 유지 */ }
}
