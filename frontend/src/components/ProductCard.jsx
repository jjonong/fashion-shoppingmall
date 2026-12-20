import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api, rating, won } from '../api.js'
import { useApp } from '../AppContext.jsx'

/** 상품 카드 (메인·상품 목록). 사진 오른쪽 위 하트로 찜(로그인 회원만, 로그인 전이면 로그인 → 이 화면으로) */
export default function ProductCard({ p }) {
  const to = `/products/${p.productCode}`
  const { member } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [like, setLike] = useState({ liked: p.liked, likeCount: p.likeCount })
  const [busy, setBusy] = useState(false)
  // 목록을 다시 받으면(거르기·쪽 이동) 서버 값으로
  useEffect(() => setLike({ liked: p.liked, likeCount: p.likeCount }), [p.productCode, p.liked, p.likeCount])

  const toggle = async () => {
    if (!member) return navigate(`/login?redirect=${encodeURIComponent(location.pathname + location.search)}`)
    if (busy) return
    setBusy(true)
    try {
      // 누를 때마다 뒤집지 않고 원하는 상태를 보냄 (상세의 찜과 같은 API)
      const r = await api(`/products/${p.productCode}/like`, { method: 'POST', body: { liked: !like.liked } })
      setLike({ liked: r.liked, likeCount: r.likeCount })
    } catch (e) {
      window.alert(e.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="card" data-c1={p.rootCategory}>
      <Link to={to}><div className="im" style={{ background: p.bgColor }}><img src={p.imageUrl} alt={p.productName} loading="lazy" /></div></Link>
      <button type="button" className={'like on-img' + (like.liked ? ' on' : '')} onClick={toggle} disabled={busy}
        aria-pressed={like.liked} aria-label={like.liked ? '찜 해제' : '찜하기'} title={member ? (like.liked ? '찜 해제' : '찜하기') : '로그인하고 찜하기'}><i></i></button>
      <Link to={to}>
        <div className="c-brand">{p.brandNameEn}</div>
        <div className="c-name">{p.productName}</div>
        <div className="c-price">
          {p.discountRate > 0 && <b className="rate">{p.discountRate}%</b>}
          <b>{won(p.salePrice)}</b>
          {p.listPrice > p.salePrice && <s>{won(p.listPrice)}</s>}
        </div>
        <div className="c-meta">
          {p.exclusive && <span className="tag">단독</span>}
          {p.reviewCount > 0 && <><i className="star">★</i> {rating(p.ratingAvg)} ({p.reviewCount})</>}
          {like.likeCount > 0 && <>{p.reviewCount > 0 && ' · '}♡ {like.likeCount}</>}
        </div>
      </Link>
    </div>
  )
}
