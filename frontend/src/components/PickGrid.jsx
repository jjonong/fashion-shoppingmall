import ProductCard from './ProductCard.jsx'

/** 추천 상품 카드 줄 (상품 상세 연관 상품·취향 추천). items = [{ product, reason, people }], 받는 중이면 null */
export default function PickGrid({ items, wait = 4 }) {
  if (!items) {
    return <div className="pl-grid pk-grid" aria-busy="true" aria-label="추천 상품을 고르고 있습니다">{Array.from({ length: wait }, (_, i) => <div key={i} className="pk-wait"><i /><span /><span /></div>)}</div>
  }
  return (
    <div className="pl-grid pk-grid">{items.map(({ product, reason, people }) => (
      <div key={product.productCode} className="pk-it">
        <ProductCard p={product} list />
        {(reason || people) && <p className="pk-why">{reason && <b>{reason}</b>}{people && <span>취향이 비슷한 고객 {people}명이 찾음</span>}</p>}
      </div>
    ))}</div>
  )
}
