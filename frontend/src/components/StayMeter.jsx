import { useEffect } from 'react'
import { useLocation } from 'react-router-dom'

const IDLE = 60_000 // 이만큼 움직임이 없으면 자리를 비운 것으로 보고 멈춤
const MAX = 1800 // 한 번 볼 때 최대 30분 (서버 StayService와 같은 값)
const MOVES = ['pointermove', 'pointerdown', 'scroll', 'wheel', 'keydown', 'touchmove']

/** 주소 → 화면 유형 (서버의 공통 코드 VISIT_PAGE_TYPE) */
const TYPES = [
  [/^\/$/, 'MAIN'], [/^\/products$/, 'LIST'], [/^\/products\/\d+$/, 'PRODUCT'], [/^\/search$/, 'SEARCH'], [/^\/brands(\/|$)/, 'BRAND'],
  [/^\/taste$/, 'TASTE'], [/^\/cart$/, 'CART'], [/^\/order\//, 'ORDER'], [/^\/(mypage|guest|claim)(\/|$)/, 'MYPAGE'],
  [/^\/(login|join|find|password|dormant)(\/|$)/, 'LOGIN'],
]
const typeOf = (path) => TYPES.find(([re]) => re.test(path))?.[1] || 'ETC'

/**
 * 머문 시간 재기: 화면이 보이고 최근 1분 안에 움직임이 있을 때만 셈. 화면을 옮기거나 탭을 가리면 그동안의 시간을 보냄.
 * 화면 유형과 상품 코드만 보내고 주소는 보내지 않음. 실패해도 화면은 그대로
 */
export default function StayMeter() {
  const { pathname } = useLocation()
  useEffect(() => {
    const pageType = typeOf(pathname)
    const productCode = pageType === 'PRODUCT' ? pathname.split('/')[2] : null
    let moved = Date.now()
    let last = moved
    let ms = 0 // 아직 보내지 않은 시간
    let sent = 0 // 보낸 초
    const tick = () => {
      const now = Date.now()
      // 컴퓨터가 잠들었다 깨면 간격이 길어지므로 2초까지만
      if (document.visibilityState === 'visible' && now - moved < IDLE) ms += Math.min(now - last, 2000)
      last = now
    }
    const send = () => {
      const seconds = Math.min(Math.round(ms / 1000), MAX - sent)
      if (seconds < 1) return
      const body = JSON.stringify({ pageType, productCode, seconds, first: sent === 0 })
      ms = 0
      sent += seconds
      // keepalive: 창을 닫는 중에도 끝까지 보냄
      fetch('/api/visits/stay', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body, keepalive: true }).catch(() => {})
    }
    const move = () => { moved = Date.now() }
    const visible = () => {
      if (document.visibilityState === 'hidden') send()
      else { last = Date.now(); move() }
    }
    const leave = () => { tick(); send() }
    const timer = setInterval(tick, 1000)
    MOVES.forEach((e) => window.addEventListener(e, move, { passive: true, capture: true }))
    document.addEventListener('visibilitychange', visible)
    window.addEventListener('pagehide', leave)
    return () => {
      leave()
      clearInterval(timer)
      MOVES.forEach((e) => window.removeEventListener(e, move, { capture: true }))
      document.removeEventListener('visibilitychange', visible)
      window.removeEventListener('pagehide', leave)
    }
  }, [pathname])
  return null
}
