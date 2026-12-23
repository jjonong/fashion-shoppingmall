// 비회원 장바구니: 이 브라우저에만 저장(상품 코드·옵션 번호·수량만, 최근 담은 순). 가격·재고는 서버가 늘 지금 값으로 계산해 줌.
// 로그인하면 회원 장바구니에 합치고 비움(AppContext).
const KEY = 'hmall.guestCart'
export const MAX_QTY = 10
const MAX_LINES = 100
export const GUEST_CART_EVENT = 'guest-cart'

const keyOf = (l) => l.productCode + '-' + l.optionNo

export function guestLines() {
  try {
    const v = JSON.parse(localStorage.getItem(KEY))
    return Array.isArray(v) ? v.filter((l) => l?.productCode && l.optionNo > 0 && l.quantity > 0) : []
  } catch {
    return []
  }
}

function save(lines) {
  try {
    if (lines.length) localStorage.setItem(KEY, JSON.stringify(lines))
    else localStorage.removeItem(KEY)
  } catch {
    throw new Error('브라우저 저장 공간을 쓸 수 없어 담지 못했습니다. 로그인하면 담을 수 있습니다.')
  }
  window.dispatchEvent(new Event(GUEST_CART_EVENT))
}

/** 담기: 하나라도 한도를 넘으면 아무것도 담지 않고 문장을 던짐. lines = [{productCode, optionNo, quantity, max, label}] */
export function addGuestLines(lines) {
  let cart = guestLines()
  for (const { max, label, ...l } of lines) {
    const had = cart.find((c) => keyOf(c) === keyOf(l))?.quantity ?? 0
    if (had + l.quantity > max) {
      throw new Error(had ? `${label}은(는) 장바구니에 ${had}개가 있어 ${max > had ? `${max - had}개까지 더 담을 수 있습니다.` : `더 담을 수 없습니다(최대 ${max}개).`}`
        : `${label}은(는) 최대 ${max}개까지 담을 수 있습니다.`)
    }
    cart = [{ ...l, quantity: had + l.quantity }, ...cart.filter((c) => keyOf(c) !== keyOf(l))]
  }
  if (cart.length > MAX_LINES) throw new Error(`장바구니에는 최대 ${MAX_LINES}개까지 담을 수 있습니다. 담아 둔 상품을 정리해 주세요.`)
  save(cart)
}

export function setGuestQuantity(key, quantity) {
  save(guestLines().map((l) => (keyOf(l) === key ? { ...l, quantity } : l)))
}

/** 옵션 바꾸기: 수량은 그대로, 이미 담긴 옵션이면 합침(최대 max) */
export function changeGuestOption(key, optionNo, max) {
  const cart = guestLines()
  const from = cart.find((l) => keyOf(l) === key)
  if (!from) return
  const to = { ...from, optionNo }
  const had = cart.find((l) => keyOf(l) === keyOf(to))?.quantity ?? 0
  to.quantity = Math.min(max, from.quantity + had)
  save(cart.filter((l) => keyOf(l) !== keyOf(to)).map((l) => (keyOf(l) === key ? to : l)))
}

export function removeGuestLines(keys) {
  save(guestLines().filter((l) => !keys.includes(keyOf(l))))
}
