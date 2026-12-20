import { Link } from 'react-router-dom'
import { rating, won } from '../api.js'

/** 상품 카드 (메인·상품 목록) */
export default function ProductCard({ p }) {
  const to = `/products/${p.productCode}`
  return (
    <div className="card" data-c1={p.rootCategory}>
      <Link to={to}><div className="im" style={{ background: p.bgColor }}><img src={p.imageUrl} alt={p.productName} loading="lazy" /></div></Link>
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
          {p.likeCount > 0 && <>{p.reviewCount > 0 && ' · '}♡ {p.likeCount}</>}
        </div>
      </Link>
    </div>
  )
}
