import { createContext, useContext, useEffect, useRef, useState } from 'react'
import { api } from './api.js'
import { GUEST_CART_EVENT, guestLines, removeGuestLines } from './guestCart.js'

// 화면 전체가 같이 쓰는 값: 로그인한 회원(세션), 장바구니 줄 수(머리말), 꼬리말에 쓸 사진 작가 목록
const AppContext = createContext(null)

export function AppProvider({ children }) {
  const [member, setMember] = useState(undefined) // undefined = 아직 모름, null = 로그인 안 함
  const [cartCount, setCartCount] = useState(0)
  const [guestCount, setGuestCount] = useState(() => guestLines().length) // 비회원 장바구니 줄 수 (이 브라우저)
  const [mergeFailed, setMergeFailed] = useState(false)
  const merging = useRef(false)
  const [credits, setCredits] = useState([])
  const [sideCredits, setSideCredits] = useState([]) // 오른쪽 리모컨 사진의 작가
  const [visual, setVisual] = useState(null) // 서브비주얼 위 글자 { title, crumbs: [[이름, 주소], ...] } (상품 목록이 채움)

  useEffect(() => {
    api('/me').then((r) => { setMember(r.member); setCartCount(r.cartCount) }).catch(() => setMember(null))
    const ended = () => { setMember(null); setCartCount(0) }
    window.addEventListener('member-401', ended)
    return () => window.removeEventListener('member-401', ended)
  }, [])

  useEffect(() => {
    const sync = () => setGuestCount(guestLines().length)
    window.addEventListener(GUEST_CART_EVENT, sync)
    window.addEventListener('storage', sync) // 다른 탭
    return () => { window.removeEventListener(GUEST_CART_EVENT, sync); window.removeEventListener('storage', sync) }
  }, [])

  // 로그인하면 비회원 장바구니를 회원 장바구니에 합침 (한 번만). 합치는 동안 장바구니 화면은 기다림(cartMerging)
  const cartMerging = !!member && guestCount > 0 && !mergeFailed
  useEffect(() => {
    if (!cartMerging || merging.current) return
    merging.current = true
    const lines = guestLines()
    api('/cart/merge', { method: 'POST', body: { lines } })
      .then((r) => { setCartCount(r.cartCount); removeGuestLines(lines.map((l) => l.productCode + '-' + l.optionNo)) })
      .catch(() => setMergeFailed(true))
      .finally(() => { merging.current = false })
  }, [cartMerging])

  return (
    <AppContext.Provider value={{ member, setMember, cartCount: member ? cartCount : guestCount, setCartCount, cartMerging, credits: [...credits, ...sideCredits], setCredits, setSideCredits, visual, setVisual }}>
      {children}
    </AppContext.Provider>
  )
}

export const useApp = () => useContext(AppContext)

/** 브라우저 탭 제목 */
export function useTitle(title) {
  useEffect(() => {
    document.title = title ? `${title} · H MALL` : 'H MALL'
  }, [title])
}
