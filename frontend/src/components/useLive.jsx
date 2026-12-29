import { useEffect, useRef, useState } from 'react'
import { api } from '../api.js'
import { live } from './Motion.jsx'

const EVERY = 30_000

/** 달라지지 않은 부분은 앞의 값을 그대로 씀: 안 바뀐 그래프가 다시 그려지지 않게 */
function keep(a, b) {
  if (a === b || typeof a !== 'object' || typeof b !== 'object' || !a || !b || Array.isArray(a) !== Array.isArray(b)) return b
  const keys = Object.keys(b)
  const next = Array.isArray(b) ? [] : {}
  let same = keys.length === Object.keys(a).length
  for (const k of keys) { next[k] = keep(a[k], b[k]); if (next[k] !== a[k]) same = false }
  return same ? a : next
}

/**
 * 대시보드 실시간: 30초마다 스스로 다시 불러 달라진 값만 바꿈 (숫자가 이어 올라가고 그 상자가 한 번 빛남: Motion.jsx Count).
 * 탭이 가려졌거나 상자를 끄는 중·칸에 적는 중이면 쉼. 오래 쓰지 않아 로그인이 끝나면 멈추고 [다시 불러오기]를 보여 줌.
 * @return 제목 옆에 둘 표시
 */
export function useLive(path, setData) {
  const [st, setSt] = useState(() => ({ at: new Date(), on: true }))
  const load = useRef(null)
  useEffect(() => {
    let alive = true, busy = false, off = false, last = Date.now()
    const get = (quiet) => {
      busy = true
      api(path, { quiet }).then((d) => {
        if (!alive) return
        off = false
        live.at = performance.now()
        setData((p) => keep(p, d))
        setSt({ at: new Date(), on: true })
      }).catch((e) => {
        if (!alive || e.status !== 401 && e.status !== 403) return // 잠깐 끊긴 것은 다음 차례에 다시
        off = true
        setSt((s) => ({ ...s, on: false }))
      }).finally(() => { busy = false; last = Date.now() })
    }
    const tick = () => {
      if (off || busy || document.hidden || Date.now() - last < EVERY - 500 || document.querySelector('.bd-on, .bd form')) return
      get(true)
    }
    load.current = () => get(false)
    const id = setInterval(tick, EVERY)
    document.addEventListener('visibilitychange', tick)
    return () => { alive = false; clearInterval(id); document.removeEventListener('visibilitychange', tick) }
  }, [path, setData])
  return st.on
    ? <p className="bd-live" title="30초마다 새로 불러옵니다"><i aria-hidden="true" />실시간 <time>{st.at.toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit', hour12: false })} 기준</time></p>
    : <p className="bd-live off"><i aria-hidden="true" />실시간 멈춤 <button type="button" className="lnk-btn" onClick={() => load.current()}>다시 불러오기</button></p>
}
