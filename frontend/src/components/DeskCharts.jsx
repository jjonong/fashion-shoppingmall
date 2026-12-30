import { useState } from 'react'
import { Link } from 'react-router-dom'
import { won } from '../api.js'
import { Count } from './Motion.jsx'
import Info from './Info.jsx'

/** 대시보드 그림 (운영자 페이지·브랜드 관리자 센터 공용): 주문 흐름 띠, 요일·시간대 지도, 많이 팔린 상품, 재고가 적은 상품 */

const FLOW_H = 96

/** 단계마다 폭이 달라지는 띠 하나. 두께 = 건수 (0이면 가는 선) */
function ribbon(values, w) {
  const max = Math.max(...values, 1)
  const step = w / values.length
  const half = values.map((v) => (v ? 7 + (v / max) * (FLOW_H / 2 - 11) : 1.5))
  const mid = FLOW_H / 2
  const edge = (sign) => {
    const pts = values.map((_, i) => [step * (i + 0.5), mid + sign * half[i]])
    return [[0, pts[0][1]], ...pts, [w, pts.at(-1)[1]]]
  }
  const curve = (pts) => pts.slice(1).map(([x, y], i) => { const [px, py] = pts[i]; const c = (px + x) / 2; return `C${c},${py} ${c},${y} ${x},${y}` }).join('')
  const top = edge(-1)
  const low = edge(1).toReversed()
  return `M${top[0].join()}${curve(top)}L${low[0].join()}${curve(low)}Z`
}

/** 주문 흐름: 지금 각 단계에 있는 건수. 가장 많이 몰린 단계를 진하게. steps = [{ label, count, to }] */
export function OrderFlow({ steps }) {
  const max = Math.max(...steps.map((s) => s.count))
  const w = steps.length * 100
  return (
    <section className="box dc-flow" style={{ '--n': steps.length }}>
      <h3>주문 흐름</h3>
      <div className="dc-flow-in">
        <svg viewBox={`0 0 ${w} ${FLOW_H}`} preserveAspectRatio="none" aria-hidden="true">
          <path d={ribbon(steps.map((s) => s.count), w)} />
        </svg>
        <i className="dc-run" aria-hidden="true" style={{ '--mask': `url("data:image/svg+xml,${encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${w} ${FLOW_H}" preserveAspectRatio="none"><path d="${ribbon(steps.map((s) => s.count), w)}"/></svg>`)}")` }}><b /></i>
        <ol>{steps.map((s) => <li key={s.label} className={max > 0 && s.count === max ? 'dc-top' : undefined}><Link to={s.to}><b><Count n={s.count} /><small>건</small></b><span>{s.label}</span></Link></li>)}</ol>
      </div>
    </section>
  )
}

const WEEK = ['월', '화', '수', '목', '금', '토', '일']

/** 요일 × 시간 네모 칸: 진할수록 주문이 많음 (최근 4주, 어제까지) */
export function HourMap({ hours }) {
  const [at, setAt] = useState(null) // 올린 칸 { k, x, y, left: 오른쪽 끝이면 말풍선을 왼쪽에 }
  const map = new Map(hours.map((h) => [h.week * 24 + h.hour, h.orders]))
  const max = Math.max(...hours.map((h) => h.orders), 1)
  const total = hours.reduce((a, h) => a + h.orders, 0)
  const best = hours.reduce((a, h) => (!a || h.orders > a.orders ? h : a), null)
  const tone = (n) => (n ? Math.max(1, Math.ceil((n / max) * 4)) : 0)
  const text = (k) => `${WEEK[Math.floor(k / 24)]}요일 ${k % 24}시 ${won(map.get(k) || 0)}건`
  return (
    <section className="box dc-hours">
      <h3>요일 · 시간대 주문 <small>최근 4주 {won(total)}건</small></h3>
      <div>
        <div className="dc-map" role="img" aria-label={`최근 4주 결제한 주문 ${won(total)}건${best ? `, 가장 많은 때는 ${text(best.week * 24 + best.hour)}` : ''}`} onPointerLeave={() => setAt(null)}>
          {WEEK.map((d, y) => (
            <div key={d} className="dc-row"><span>{d}</span>{Array.from({ length: 24 }, (_, x) => {
              const k = y * 24 + x
              return <i key={x} data-t={tone(map.get(k))} style={{ '--d': `${(x + y) * 14}ms` }} className={at?.k === k ? 'dc-at' : undefined}
                onPointerEnter={({ currentTarget: c }) => setAt({ k, left: x > 16, x: c.offsetLeft + (x > 16 ? 0 : c.offsetWidth), y: c.offsetTop + c.offsetHeight / 2 })} />
            })}</div>
          ))}
          <div className="dc-row dc-x"><span />{Array.from({ length: 24 }, (_, x) => <em key={x}>{x % 6 === 0 ? `${x}시` : ''}</em>)}</div>
          {at && <p className={'dc-tip' + (at.left ? ' dc-tip-l' : '')} style={{ left: at.x, top: at.y }}><b>{WEEK[Math.floor(at.k / 24)]}요일 {at.k % 24}시</b>{won(map.get(at.k) || 0)}건</p>}
        </div>
        <p className="dc-foot"><span>{best ? <>가장 많은 때 <b>{text(best.week * 24 + best.hour)}</b></> : '아직 결제한 주문이 없습니다.'}</span><span className="dc-key" aria-hidden="true">적음{[0, 1, 2, 3, 4].map((t) => <i key={t} data-t={t} />)}많음</span></p>
      </div>
    </section>
  )
}

const Name = ({ to, children }) => (to ? <Link to={to}>{children}</Link> : <span>{children}</span>)

/** 많이 팔린 상품 5개: 사진과 수량 막대. link = 상품 코드 → 주소 (볼 권한이 없으면 null) */
export function TopGoods({ tops, link, more }) {
  const max = Math.max(...tops.map((t) => t.row.quantity), 1)
  return (
    <section className="box dc-goods">
      <h3>많이 팔린 상품 <small>최근 30일</small>{more && <Link className="lnk" to={more}>더보기</Link>}</h3>
      {tops.length === 0 && <p className="sub">최근 30일간 판매된 상품이 없습니다.</p>}
      <ol>{tops.map(({ row: r, imageUrl }, i) => (
        <li key={r.productCode} style={{ '--v': r.quantity / max, '--d': `${i * 70}ms` }}>
          <em>{i + 1}</em><img src={imageUrl} alt="" loading="lazy" />
          <div><p><Name to={link(r.productCode)}>{r.productName}</Name><b>{won(r.quantity)}개</b></p><i className="dc-bar" /><small>{r.brandNameEn} · {won(r.amount)}원</small></div>
        </li>
      ))}</ol>
    </section>
  )
}

/** 먼저 떨어질 옵션 5개: 막대 = 최근 30일처럼 팔리면 남은 날 (30일이면 가득) */
export function StockGauge({ stocks, link, more }) {
  return (
    <section className="box dc-goods">
      <h3>재고가 적은 상품 <Info>재고가 5개 이하이거나 30일 이내에 품절이 예상되는 옵션입니다.<br />막대는 최근 30일간의 판매량을 기준으로 예상한 품절까지의 기간입니다.</Info>{more && <Link className="lnk" to={more}>더보기</Link>}</h3>
      {stocks.length === 0 && <p className="sub">곧 떨어질 재고가 없습니다.</p>}
      <ol>{stocks.map(({ row: r, daysLeft, imageUrl }, i) => (
        <li key={r.productCode + r.optionNo} className={daysLeft !== null && daysLeft <= 7 ? 'dc-low' : daysLeft === null ? 'dc-slow' : undefined} style={{ '--v': daysLeft === null ? 1 : Math.min(1, daysLeft / 30), '--d': `${i * 70}ms` }}>
          <img src={imageUrl} alt="" loading="lazy" />
          <div><p><Name to={link(r.productCode)}>{r.productName}</Name><b>{won(r.stockQty)}개 남음</b></p><i className="dc-bar" /><small>{r.optionName} · {daysLeft === null ? '최근 30일 판매 없음' : `약 ${daysLeft}일 뒤 품절`}</small></div>
        </li>
      ))}</ol>
    </section>
  )
}

/** 두 대시보드가 같이 쓰는 상자. flow = 주문 흐름 단계 (매출 목표는 맨 위 인사 상자 안이라 여기 없음) */
export const chartBoxes = ({ charts, flow, link, rankTo, stockTo }) => [
  { id: 'hours', title: '요일 · 시간대 주문', w: flow ? 6 : 12, min: 5, el: <HourMap hours={charts.hours} /> },
  ...(flow ? [{ id: 'flow', title: '주문 흐름', w: 6, min: 5, el: <OrderFlow steps={flow} /> }] : []),
  ...(charts.tops ? [{ id: 'tops', title: '많이 팔린 상품', w: 6, min: 4, el: <TopGoods tops={charts.tops} link={link} more={rankTo} /> }] : []),
  ...(charts.stocks ? [{ id: 'stocks', title: '재고가 적은 상품', w: 6, min: 4, el: <StockGauge stocks={charts.stocks} link={link} more={stockTo} /> }] : []),
]
