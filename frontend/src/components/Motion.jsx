import { useEffect, useRef, useState } from 'react'
import { won } from '../api.js'

/** 화면에 처음 보일 때 0부터 올라가는 숫자. 값이 바뀌면 지금 숫자에서 이어 감. 읽기 프로그램에는 처음부터 최종 값 */
export function Count({ n }) {
  const el = useRef(null)
  const shown = useRef(0)
  const [seen, setSeen] = useState(false)
  const [v, setV] = useState(() => (matchMedia('(prefers-reduced-motion:reduce)').matches ? n : 0))
  useEffect(() => {
    const ob = new IntersectionObserver(([e]) => { if (e.isIntersecting) { setSeen(true); ob.disconnect() } })
    ob.observe(el.current)
    return () => ob.disconnect()
  }, [])
  useEffect(() => {
    if (!seen) return undefined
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
  return <span className="mo-n" ref={el}><span aria-hidden="true">{won(v)}</span><span className="mo-sr">{won(n)}</span></span>
}
