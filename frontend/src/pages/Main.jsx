import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import ProductCard from '../components/ProductCard.jsx'

export default function Main() {
  const { member, setCredits } = useApp()
  const [items, setItems] = useState(null)
  const [error, setError] = useState(null)
  useTitle('메인')

  useEffect(() => {
    api('/main')
      .then((r) => { setItems(r.data.newArrivals); setCredits(r.photoCredits) })
      .catch((e) => setError(e.message))
  }, [setCredits])

  return (
    <div className="wrap">
      {member === null && (
        <div className="msg home-msg">회원가입과 로그인, 상품 목록·상세를 해 볼 수 있어요. 장바구니·주문은 아직 구현 전이에요. <Link className="lnk" to="/join">회원가입 ›</Link></div>
      )}
      {error && <div className="msg err home-msg">{error}</div>}
      <section className="sec">
        <h2>NEW ARRIVALS <small>판매 시작일시 최신 순</small><Link className="more" to="/products">더보기 ›</Link></h2>
        <div className="grid g5">{items?.map((p) => <ProductCard key={p.productCode} p={p} />)}</div>
      </section>
    </div>
  )
}
