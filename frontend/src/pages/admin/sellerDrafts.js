// 신규 입점 등록의 임시저장: 이 브라우저에 운영자 계정마다 최대 20건, 마지막으로 쓴 날부터 7일
const KEEP = 7 * 86_400_000
const MAX = 20
const keyOf = (adminId) => 'hmall-seller-draft-' + adminId

/** 최근에 쓴 것부터. 지난 것과 모양이 틀린 것은 뺌 */
export function sellerDrafts(adminId) {
  try {
    const v = JSON.parse(localStorage.getItem(keyOf(adminId)))
    const all = Array.isArray(v) ? v : v ? [{ ...v, id: 'first' }] : [] // 한 건만 저장하던 때의 값
    return all.filter((d) => d && typeof d.id === 'string' && Date.now() - d.at < KEEP).sort((a, b) => b.at - a.at)
  } catch { return [] }
}
const put = (adminId, list) => {
  try {
    if (list.length) localStorage.setItem(keyOf(adminId), JSON.stringify(list.slice(0, MAX)))
    else localStorage.removeItem(keyOf(adminId))
    return true
  } catch { return false }
}
export const saveDraft = (adminId, d) => put(adminId, [d, ...sellerDrafts(adminId).filter((x) => x.id !== d.id)])
export const dropDraft = (adminId, id) => put(adminId, sellerDrafts(adminId).filter((x) => x.id !== id))
export const draftName = (d) => d.s.sellerName.trim() || d.s.sellerId.trim() || '이름 없는 입점사'
