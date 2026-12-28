import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'
import { dt, useBrandQuery } from './PartnerApp.jsx'
import PartnerStats from './PartnerStats.jsx'

/** 대시보드: 처리할 일 숫자 + 판매 그래프 + 최근 주문 (시안 partner-index.html) */
export default function PartnerDashboard() {
  const q = useBrandQuery()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let alive = true
    api(q('/partner/dashboard')).then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [q])

  if (error) return <><h1 className="pt">대시보드</h1><div className="msg err">{error}</div></>
  if (!data) return <h1 className="pt">대시보드</h1>
  const c = data.counts
  const tiles = [
    ['신규 주문(준비 전)', c.newOrders, '/partner/orders?status=NEW'],
    ['출고 준비', c.ready, '/partner/orders?status=READY'],
    ['송장 입력(집하 전)', c.invoiced, '/partner/orders?status=INVOICED'],
    ['배송중', c.shipping, '/partner/orders?status=SHIPPING'],
    ['배송 완료(확정 대기)', c.delivered, '/partner/orders?status=DELIVERED'],
    ['취소 요청', c.cancelRequests, '/partner/cancels'],
    ['반품 · 교환 요청', c.claimRequests, '/partner/claims'],
    ['리뷰 미답변', c.unansweredReviews, '/partner/reviews?reply=N'],
  ]
  return (
    <>
      <h1 className="pt">대시보드</h1>
      <div className="kpis">
        {tiles.map(([label, n, to]) => (
          <Link key={label} className={'kpi' + (n > 0 && (to.includes('NEW') || to.includes('cancels') || to.includes('claims')) ? ' hot' : '')} to={to}><span>{label}</span><b>{won(n)}</b></Link>
        ))}
      </div>
      <PartnerStats stats={data.stats} />
      <div className="two-col eq">
        <section className="box">
          <h3>최근 주문</h3>
          <div className="tb-scroll">
            <table className="tb">
              <thead><tr><th>주문 번호</th><th>상품</th><th>상태</th><th className="r">금액</th></tr></thead>
              <tbody>
                {data.recent.length === 0 && <tr><td colSpan={4}>주문이 없습니다.</td></tr>}
                {data.recent.map((r, i) => (
                  <tr key={r.orderNo + i}>
                    <td>{r.orderNo}<br /><small>{dt(r.orderedAt)}</small></td>
                    <td style={{ textAlign: 'left' }}>{r.brandNameEn} · {r.productName} ({r.option}) × {r.quantity}</td>
                    <td>{r.statusName}</td>
                    <td className="r">{won(r.amount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
        <section className="box">
          <h3>알림</h3>
          <ul className="noti">
            {data.settle
              ? <li><b>정산</b> <Link className="lnk" to="/partner/settlement">보기</Link> {data.settle.settleYm.slice(0, 4)}년 {Number(data.settle.settleYm.slice(4))}월 정산 {data.settle.statusName} · {won(data.settle.settleAmount)}원{data.settle.payDueDate && ` · 지급 예정일 ${data.settle.payDueDate}`}</li>
              : <li><b>정산</b> 정산 내역은 대표 관리자만 볼 수 있습니다.</li>}
            <li><b>출고</b> 송장 입력 전 출고 {won(c.ready)}건 · 신규 주문은 [상품 준비중 처리]로 출고를 만듭니다.</li>
            <li><b>취소</b> 상품 준비중에 들어온 취소 신청은 1영업일 안에 승인 또는 거부해 주세요.</li>
            <li><b>보안</b> 받는 분 연락처·주소를 열 때마다 접속 기록(조회)이 남습니다.</li>
          </ul>
        </section>
      </div>
    </>
  )
}
