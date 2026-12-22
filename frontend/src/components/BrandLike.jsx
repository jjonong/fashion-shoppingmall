import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import { useApp } from '../AppContext.jsx'

/** 브랜드 찜 버튼 (하트 + 찜 수). 로그인 전이면 로그인 → 이 화면으로. 원하는 상태를 보내 두 번 눌려도 수가 어긋나지 않음 */
export default function BrandLike({ brand, className = '' }) {
  const { member } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [state, setState] = useState({ liked: brand.liked, count: brand.likeCount })
  const [busy, setBusy] = useState(false)
  const toggle = async () => {
    if (!member) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search))
      return
    }
    setBusy(true)
    try {
      const r = await api(`/brands/${brand.brandId}/like`, { method: 'POST', body: { liked: !state.liked } })
      setState({ liked: r.liked, count: r.likeCount })
    } catch (e) {
      window.alert(e.message)
    } finally {
      setBusy(false)
    }
  }
  return (
    <button type="button" className={'like btn-like ' + className + (state.liked ? ' on' : '')} onClick={toggle} disabled={busy}
      aria-pressed={state.liked} aria-label={`${brand.brandNameEn} ${state.liked ? '찜 해제' : '찜하기'}`} title="찜"><i></i><span>{state.count}</span></button>
  )
}
