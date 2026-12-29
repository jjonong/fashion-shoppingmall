import { useEffect, useRef, useState } from 'react'
import { won } from '../api.js'

/** 대시보드가 스스로 새 값을 받은 때 (useLive.jsx) */
export const live = { at: -Infinity }

/** 마우스를 쓰고 '동작 줄이기'를 켜지 않은 기기인지 */
const lively = () => matchMedia('(hover:hover) and (pointer:fine) and (prefers-reduced-motion:no-preference)').matches

/** 마우스 자리를 한 화면에 한 번만 알려 줌: look(x, y). 스크롤해도 다시 부름 */
export function usePointer(look) {
  useEffect(() => {
    if (!lively()) return undefined
    let id = 0, x = 0, y = 0, known = false
    const run = () => { id = 0; look(x, y) }
    const ask = () => { if (known && !id) id = requestAnimationFrame(run) }
    const move = (e) => { if (e.pointerType !== 'mouse') return; x = e.clientX; y = e.clientY; known = true; ask() }
    window.addEventListener('pointermove', move, { passive: true })
    window.addEventListener('scroll', ask, { passive: true })
    return () => { cancelAnimationFrame(id); window.removeEventListener('pointermove', move); window.removeEventListener('scroll', ask) }
  }, [look])
}

/** 화면에 처음 보일 때 0부터 올라가는 숫자. 값이 바뀌면 지금 숫자에서 이어 감. show = 숫자를 글자로 (기본은 쉼표). 읽기 프로그램에는 처음부터 최종 값 */
export function Count({ n, show = won }) {
  const el = useRef(null)
  const shown = useRef(0)
  const was = useRef(null) // 앞서 보여 준 값
  const [seen, setSeen] = useState(false)
  const [v, setV] = useState(() => (matchMedia('(prefers-reduced-motion:reduce)').matches ? n : 0))
  useEffect(() => {
    const ob = new IntersectionObserver(([e]) => { if (e.isIntersecting) { setSeen(true); ob.disconnect() } })
    ob.observe(el.current)
    return () => ob.disconnect()
  }, [])
  useEffect(() => {
    if (!seen) return undefined
    // 실시간으로 바뀐 값이면 이 숫자가 든 상자가 한 번 빛남
    if (was.current !== null && was.current !== n && performance.now() - live.at < 1000) el.current.closest('.bd-c')?.querySelector('.bd-ping').animate([{ opacity: 0 }, { opacity: 1, offset: 0.2 }, { opacity: 0 }], { duration: 1800, easing: 'ease-out' })
    was.current = n
    if (matchMedia('(prefers-reduced-motion:reduce)').matches || shown.current === n) { setV(n); return undefined }
    const from = shown.current
    const start = performance.now()
    let id = requestAnimationFrame(function step(t) {
      const p = Math.min(1, Math.max(0, (t - start) / 900))
      shown.current = p === 1 ? n : Math.round(from + (n - from) * (1 - (1 - p) ** 4))
      setV(shown.current)
      if (p < 1) id = requestAnimationFrame(step)
    })
    return () => cancelAnimationFrame(id)
  }, [seen, n])
  return <span className="mo-n" ref={el}><span aria-hidden="true">{show(v)}</span><span className="mo-sr">{show(n)}</span></span>
}
