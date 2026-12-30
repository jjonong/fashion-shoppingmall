import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api, rating, won } from '../api.js'
import { useApp } from '../AppContext.jsx'

/** 상품 카드 (메인·상품 목록). list = 상품 목록 모양: 하트를 조금 크게, 단독 표시는 사진 위, 업체명 줄에 색상 점. 사진 오른쪽 위 하트로 찜(로그인 회원만, 로그인 전이면 로그인 → 이 화면으로) */
export default function ProductCard({ p, list = false }) {
  const to = `/products/${p.productCode}`
  const studio = p.productCode >= 1000831 && p.productCode <= 1000842
  const photo = `/studio/${p.productCode}`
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
      <div className="c-pic">
      <Link to={to}>
        <div className={studio ? 'im studio' : 'im'} style={{ background: p.bgColor }}>
          <img src={studio ? `${photo}-model.jpg` : p.imageUrl} alt={p.productName} loading="lazy"
            style={studio && p.productCode <= 1000832 ? { objectPosition: 'center bottom' } : undefined} />
          {studio && <img className="studio-front" src={`${photo}-front.jpg`} alt="" loading="lazy" />}
        </div>
      </Link>
      <button type="button" className={'like on-img' + (like.liked ? ' on' : '')} onClick={toggle} disabled={busy}
        aria-pressed={like.liked} aria-label={like.liked ? '찜 해제' : '찜하기'} title={member ? (like.liked ? '찜 해제' : '찜하기') : '로그인하고 찜하기'}><i></i></button>
      {list && p.exclusive && <span className="c-flag">단독</span>}
      </div>
      <Link to={to}>
        <div className="c-top">
          <div className="c-brand">{p.brandNameEn}</div>
          {list && p.colors?.length > 0 && <div className="c-dots" role="img" aria-label={`색상 ${p.colors.length}가지`}>
            {p.colors.slice(0, 4).map((hex) => <i key={hex} style={{ background: hex }} />)}{p.colors.length > 4 && <small>+{p.colors.length - 4}</small>}</div>}
        </div>
        <div className="c-name">{p.productName}</div>
        <div className="c-price">
          {p.discountRate > 0 && <b className="rate">{p.discountRate}%</b>}
          <b>{won(p.salePrice)}</b>
          {p.listPrice > p.salePrice && <s>{won(p.listPrice)}</s>}
        </div>
        {/* 찜 · 별점 · 리뷰 수. 찜은 0이어도 늘 표시: 누를 때 줄이 생겨 목록이 밀리지 않게 */}
        <div className="c-meta">
          {!list && p.exclusive && <span className="tag">단독</span>}
          <span className="c-like" aria-label={`찜 ${like.likeCount}`}><i></i>{like.likeCount}</span>
          {p.reviewCount > 0 && <>
            <span className="c-star" aria-label={`별점 ${rating(p.ratingAvg)}`}><i className="st-ic"></i>{rating(p.ratingAvg)}</span>
            <span className="c-cmt" aria-label={`리뷰 ${p.reviewCount}개`}><i></i>{p.reviewCount}</span>
          </>}
        </div>
      </Link>
    </div>
  )
}
