import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { scrollToElement } from '../smoothScroll.js'

/**
 * 상품 상세 탭 (사용자 요청 2026-12-28): 스크롤하면 지금 보는 구역의 탭이 진해지고 금색 밑줄이 그 탭으로 미끄러져 감.
 * tabs = [{ id, label }] (id = 구역 요소의 id, 화면에 나오는 순서). 탭 사이에 id가 없는 구역은 앞 탭에 속함(소재·고시 = 사이즈)
 */
export default function ProductTabs({ tabs }) {
  const nav = useRef(null)
  const goal = useRef(null) // 탭을 눌러 가는 중인 구역: 지나가는 탭마다 밑줄이 멈칫거리지 않게 도착할 때까지 고정
  const [at, setAt] = useState(tabs[0].id)
  const [bar, setBar] = useState(null)
  const ids = tabs.map((t) => t.id).join()

  useEffect(() => {
    let raf = 0, rest = 0
    const look = () => {
      raf = 0
      if (goal.current || !nav.current) return
      const vh = window.innerHeight
      const bottom = nav.current.getBoundingClientRect().bottom
      const line = bottom + (vh - bottom) * 0.3 // 탭 아래 화면의 위에서 30% 자리를 지난 마지막 구역
      const els = ids.split(',').map((id) => document.getElementById(id)).filter(Boolean)
      if (els.length === 0) return
      const end = window.scrollY + vh >= document.documentElement.scrollHeight - 4
      const now = end ? els[els.length - 1] : els.findLast((e) => e.getBoundingClientRect().top <= line) ?? els[0]
      setAt(now.id)
    }
    const wake = () => { if (!raf) raf = requestAnimationFrame(look) }
    const free = () => { goal.current = null; wake() }
    const onScroll = () => { clearTimeout(rest); rest = setTimeout(free, 200); wake() }
    look()
    window.addEventListener('scroll', onScroll, { passive: true })
    window.addEventListener('resize', wake)
    window.addEventListener('wheel', free, { passive: true })
    window.addEventListener('touchmove', free, { passive: true })
    return () => {
      cancelAnimationFrame(raf)
      clearTimeout(rest)
      window.removeEventListener('scroll', onScroll)
      window.removeEventListener('resize', wake)
      window.removeEventListener('wheel', free)
      window.removeEventListener('touchmove', free)
    }
  }, [ids])

  // 밑줄 자리: 지금 탭의 왼쪽·폭. 폭이 바뀌면(창 크기, 리뷰 수 글자) 다시 잼. 좁은 화면은 지금 탭이 보이게 탭 줄을 옆으로 밈
  useLayoutEffect(() => {
    const box = nav.current
    const a = box?.querySelector(`a[href="#${at}"]`)
    if (!a) return undefined
    const fit = () => setBar({ left: a.offsetLeft, width: a.offsetWidth })
    fit()
    if (box.scrollWidth > box.clientWidth) box.scrollTo({ left: a.offsetLeft - (box.clientWidth - a.offsetWidth) / 2, behavior: 'smooth' })
    const ro = new ResizeObserver(fit)
    ro.observe(a)
    ro.observe(box)
    return () => ro.disconnect()
  }, [at, ids])

  const go = (e, id) => {
    const el = document.getElementById(id)
    if (!el || e.ctrlKey || e.metaKey || e.shiftKey || e.button !== 0) return
    e.preventDefault()
    goal.current = id
    setAt(id)
    scrollToElement(el)
  }

  return (
    <nav className="tabs pd-tabs" ref={nav} aria-label="상품 상세 구역">
      {tabs.map((t) => <a key={t.id} href={'#' + t.id} className={t.id === at ? 'on' : undefined} aria-current={t.id === at ? 'true' : undefined} onClick={(e) => go(e, t.id)}>{t.label}</a>)}
      {bar && <i className="pd-tab-bar" style={{ width: bar.width, transform: `translateX(${bar.left}px)` }} aria-hidden="true" />}
    </nav>
  )
}
