// 최근 본 상품: 이 브라우저에만 상품 코드만 저장(최근 순). 이름·가격·사진은 서버가 늘 지금 값으로 돌려줌. 로그아웃하면 지움
const KEY = 'hmall.recent'
const MAX = 12
export const RECENT_EVENT = 'recent-products'

export function recentCodes() {
  try {
    const v = JSON.parse(localStorage.getItem(KEY))
    return Array.isArray(v) ? v.filter((c) => /^\d{1,20}$/.test(c)).slice(0, MAX) : []
  } catch {
    return []
  }
}

function save(codes) {
  try {
    if (codes.length) localStorage.setItem(KEY, JSON.stringify(codes))
    else localStorage.removeItem(KEY)
  } catch { /* 저장 공간을 쓸 수 없으면 기록하지 않음 */ }
  window.dispatchEvent(new Event(RECENT_EVENT))
}

export const addRecent = (code) => save([code, ...recentCodes().filter((c) => c !== code)].slice(0, MAX))
export const removeRecent = (code) => save(recentCodes().filter((c) => c !== code))
export const clearRecent = () => save([])
