import { useEffect, useId, useRef, useState } from 'react'
import { createPortal } from 'react-dom'

const W = 280

/**
 * 제목 옆 i 아이콘: 올리면(폰은 누르면) 설명 창 하나. 운영자 페이지·브랜드 관리자 센터의 설명은 화면에 늘어놓지 않고 여기에.
 * 숫자를 세는 기준처럼 꼭 필요한 것만 넣고, 사용법 안내는 넣지 않음. 상자에 잘리지 않게 창은 화면 맨 위 층에 그림.
 */
export default function Info({ children }) {
  const el = useRef(null)
  const id = useId()
  const [at, setAt] = useState(null)
  const open = () => {
    const r = el.current.getBoundingClientRect()
    const w = Math.min(W, innerWidth - 24)
    const x = Math.min(innerWidth - w - 12, Math.max(12, r.left + r.width / 2 - w / 2))
    const up = r.bottom + 170 > innerHeight && r.top > 180
    setAt({ host: el.current.closest('dialog,.ad-app') || document.body, style: { left: x, width: w, ...(up ? { bottom: innerHeight - r.top + 8 } : { top: r.bottom + 8 }) } })
  }
  const shut = () => setAt(null)
  const on = !!at
  useEffect(() => {
    if (!on) return undefined
    const key = (e) => e.key === 'Escape' && shut()
    const out = (e) => !el.current?.contains(e.target) && shut()
    window.addEventListener('scroll', shut, true)
    window.addEventListener('keydown', key)
    window.addEventListener('pointerdown', out)
    return () => { window.removeEventListener('scroll', shut, true); window.removeEventListener('keydown', key); window.removeEventListener('pointerdown', out) }
  }, [on])
  return (
    <>
      <button ref={el} type="button" className="inf" aria-label="설명" aria-describedby={on ? id : undefined} onPointerEnter={(e) => e.pointerType === 'mouse' && open()} onPointerLeave={(e) => e.pointerType === 'mouse' && shut()}
        onFocus={(e) => e.target.matches(':focus-visible') && open()} onBlur={shut} onClick={open}>
        {/* 원과 i를 한 그림으로: 글꼴 글자로 넣으면 원 안에서 위로 쏠리고, 자리에 따라 원과 따로 반올림됨 */}
        <svg viewBox="0 0 18 18" width="18" height="18" aria-hidden="true"><circle cx="9" cy="9" r="8.5" /><path d="M8 5h2v2H8zM8 8h2v5H8z" /></svg>
      </button>
      {on && createPortal(<span className="inf-tip" role="tooltip" id={id} style={at.style}>{children}</span>, at.host)}
    </>
  )
}
