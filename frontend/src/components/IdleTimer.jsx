import { useEffect, useRef, useState } from 'react'
import { adminUsed, api } from '../api.js'

const SOON = 5 * 60_000 // 이때부터 눈에 띄게
const two = (n) => String(n).padStart(2, '0')

/**
 * 운영자 페이지 자동 로그아웃까지 남은 시간. 서버(AdminSession)와 같은 기준: 사람이 한 요청(화면 이동·조회·저장)이 마지막으로 간 때부터 셈.
 * 마우스를 움직이거나 글을 적는 것, 대시보드가 스스로 다시 부르는 것은 서버가 쓴 것으로 치지 않아서 여기서도 줄어듦. 다른 탭에서 쓴 것은 함께 셈.
 * 다 되면 서버에 정말 끝났는지 확인하고 로그인 화면으로 (확인은 quiet라 시간을 늘리지 않음)
 */
export default function IdleTimer({ minutes }) {
  const total = minutes * 60_000
  const read = () => Math.min(total, Math.max(0, adminUsed() + total - Date.now()))
  const [left, setLeft] = useState(read)
  const [busy, setBusy] = useState(false)
  const next = useRef(0) // 다 된 뒤 다시 확인할 때
  useEffect(() => {
    const tick = () => {
      const now = read()
      setLeft(now)
      if (now > 0 || Date.now() < next.current) return
      next.current = Date.now() + 10_000
      api('/admin/me', { quiet: true }).then((d) => { if (!d.user) window.dispatchEvent(new CustomEvent('admin-401')) }).catch(() => {})
    }
    tick()
    const id = setInterval(tick, 1000)
    document.addEventListener('visibilitychange', tick)
    return () => { clearInterval(id); document.removeEventListener('visibilitychange', tick) }
  }, [total]) // eslint-disable-line react-hooks/exhaustive-deps
  const more = () => {
    setBusy(true)
    api('/admin/me').then((d) => { if (d.user) setLeft(read()); else window.dispatchEvent(new CustomEvent('admin-401')) }).catch(() => {}).finally(() => setBusy(false))
  }
  const sec = Math.ceil(left / 1000)
  const soon = left <= SOON
  return (
    <div className={'idle' + (soon ? ' idle-soon' : '')}>
      <span>자동 로그아웃</span>
      <b role="timer" aria-label={`자동 로그아웃까지 ${Math.ceil(sec / 60)}분`}>{two(Math.floor(sec / 60))}:{two(sec % 60)}</b>
      <button type="button" className="lnk" onClick={more} disabled={busy}>연장</button>
      <i aria-hidden="true"><u style={{ transform: `scaleX(${left / total})` }} /></i>
      <span className="mo-sr" role="status">{soon ? '곧 자동 로그아웃됩니다. 연장 버튼을 누르면 계속 쓸 수 있습니다.' : ''}</span>
    </div>
  )
}
