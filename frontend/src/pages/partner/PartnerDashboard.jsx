import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'
import { dt, useBrandQuery, usePartner } from './PartnerApp.jsx'
import Board from '../../components/Board.jsx'
import { chartBoxes } from '../../components/DeskCharts.jsx'
import SalesGoal from '../../components/SalesGoal.jsx'
import { Count } from '../../components/Motion.jsx'
import { useLive } from '../../components/useLive.jsx'
import Hello, { trendOf } from '../../components/Hello.jsx'
import { salesBoxes } from './PartnerStats.jsx'

/** 대시보드: 판매 그래프 + 처리 대기 숫자 + 최근 주문 (시안 partner-index.html) */
export default function PartnerDashboard() {
  const { user } = usePartner()
  const q = useBrandQuery()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let alive = true
    api(q('/partner/dashboard')).then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [q])

  const live = useLive(q('/partner/dashboard'), setData)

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
    ['상품 문의 미답변', c.unansweredQuestions, '/partner/questions?reply=N'],
  ]
  const stats = salesBoxes(data.stats)
  const items = [
    { id: 'hello', title: '인사', w: 12, min: 12, el: <Hello name={user.name} jobs={tiles.filter((_, i) => [0, 1, 5, 6, 7, 8].includes(i)).map(([label, count, to]) => ({ label, count, to }))} trend={trendOf(data.stats.days, 'salesAmount', '판매 금액', '원')} cards={stats.cards} goal={<SalesGoal goal={data.goal} path={q('/partner/sales-goals')} base="매출은 할인 전 판매 금액을 기준으로 집계하며 취소 및 반품은 반영하지 않습니다." />} /> },
    stats.main,
    stats.paid,
    ...chartBoxes({ charts: data.charts, link: (code) => '/partner/products/' + code, flow: tiles.slice(0, 5).map(([label, count, to]) => ({ label, count, to })) }),
    { id: 'todos', title: '처리 대기', w: 12, min: 3, el: (
      <section className="box">
        <h3>처리 대기</h3>
        <div className="kpis" style={{ '--n': Math.ceil(tiles.length / 2) }}>
          {tiles.map(([label, n, to]) => (
            <Link key={label} className={'kpi' + (n > 0 && (to.includes('NEW') || to.includes('cancels') || to.includes('claims')) ? ' hot' : '')} to={to}><span>{label}</span><b><Count n={n} /></b></Link>
          ))}
        </div>
      </section>
    ) },
    { id: 'recent-orders', title: '최근 주문', w: data.settle ? 8 : 12, min: 4, el: (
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
    ) },
    ...(data.settle ? [{ id: 'settle', title: '정산', w: 4, min: 3, el: (
      <section className="box">
        <h3>정산 <Link className="lnk" to="/partner/settlement">보기</Link></h3>
        <ul className="noti">
          <li>{data.settle.settleYm.slice(0, 4)}년 {Number(data.settle.settleYm.slice(4))}월 정산 {data.settle.statusName} · {won(data.settle.settleAmount)}원{data.settle.payDueDate && ` · 지급 예정일 ${data.settle.payDueDate}`}</li>
        </ul>
      </section>
    ) }] : []),
  ]
  return <Board title="대시보드" name={'partner-' + user.brandUserId} items={items} live={live} />
}
