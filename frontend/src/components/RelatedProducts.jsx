import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import PickGrid from './PickGrid.jsx'

/** 상품 상세의 연관 상품: 함께 코디하기 좋은 상품 + 비슷한 상품. 고르는 데 몇 초 걸릴 수 있어 상품을 열면 미리 부름 (상품마다 하루 한 번만 새로 고름) */
export default function RelatedProducts({ productCode, memberId }) {
  const [data, setData] = useState(null)
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    setData(null)
    setFailed(false)
    let alive = true
    // 바로 나갔다 들어오는 화면은 부르지 않게 조금 뒤에
    const wait = setTimeout(() => api(`/products/${productCode}/related`).then((r) => alive && setData(r.data)).catch(() => alive && setFailed(true)), 300)
    return () => { alive = false; clearTimeout(wait) }
  }, [productCode, memberId])

  const none = failed || (data && data.similar.length + data.match.length === 0)
  const rows = [['함께 코디하기 좋은 상품', data?.match], ['비슷한 상품', data?.similar]]
  return (
    <section className="pk-sec" id="related">
      {none ? <p className="pk-none">지금은 보여 드릴 연관 상품이 없습니다. <Link to="/products?sort=popular">인기 상품 보기</Link></p>
        : rows.map(([title, items]) => (!data || items.length > 0) && (
          <div key={title} className="pk-row">
            <h3>{title}{data?.ai && <small>AI가 고른 추천</small>}</h3>
            <PickGrid items={data ? items : null} />
          </div>
        ))}
      <p className="pk-more"><Link to="/taste">내 취향으로 상품 찾기 ›</Link></p>
    </section>
  )
}
