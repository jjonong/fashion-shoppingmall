import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { won } from '../api.js'
import { Count } from './Motion.jsx'
import Info from './Info.jsx'
import SalesTreemap from './SalesTreemap.jsx'
import VendorFlow from './VendorFlow.jsx'

/** 대시보드 그림 (운영자 페이지·브랜드 관리자 센터 공용): 주문 흐름, 요일·시간대 지도, 많이 팔린 상품, 재고가 적은 상품 */

const GRAINS = 11000
const GOLD = ['#A5680F', '#B97F22', '#C39F5D', '#D9A441', '#E8BE62']

/** 단계마다 다른 값(띠 두께의 절반, 모래양)을 x(0~1) 자리에서. 단계 가운데에서 그 값, 사이는 부드럽게 */
function halfAt(halves, x) {
  const p = x * halves.length - 0.5
  const i = Math.floor(p)
  const from = halves[Math.max(0, i)], to = halves[Math.min(halves.length - 1, i + 1)]
  const u = p - i
  return from + (to - from) * u * u * (3 - 2 * u)
}

/** 띠 밑에 깔리는 빛: 위아래 가장자리가 짙고 가운데(숫자 자리)는 비침. 한 번만 그려 두고 씀 */
function glowOf(w, h, r, halves, amounts) {
  const cv = document.createElement('canvas')
  cv.width = w * r; cv.height = h * r
  const g = cv.getContext('2d')
  g.scale(r, r)
  for (let x = 0; x < w; x++) {
    const half = halfAt(halves, x / w) * (h / 2), a = halfAt(amounts, x / w)
    const fill = g.createLinearGradient(0, h / 2 - half, 0, h / 2 + half)
    for (const [at, o] of [[0, 0.42], [0.28, 0.1], [0.5, 0.03], [0.72, 0.1], [1, 0.42]]) fill.addColorStop(at, `rgb(221 170 72/${o * a})`)
    g.fillStyle = fill
    g.fillRect(x, h / 2 - half, 1, half * 2)
  }
  return cv
}

/** 빛모래: 고운 금빛 알갱이가 띠를 따라 왼쪽에서 오른쪽으로 흐름. 건수가 많은 단계일수록 띠가 두껍고 모래도 많음(amounts, 0~1).
 *  가장자리에 촘촘히 모여서 선을 긋지 않아도 경계가 또렷함. 캔버스 하나에 1초 20번쯤만 그리고, 화면 밖이거나 탭이 가려지면 쉼. '동작 줄이기'면 멈춘 그림 한 장 */
function useSand(ref, halves, amounts) {
  const key = halves.join() + amounts.join()
  useEffect(() => {
    const cv = ref.current
    const g = cv.getContext('2d')
    const still = matchMedia('(prefers-reduced-motion:reduce)').matches
    // need: 이 자리의 모래양이 이보다 많아야 보임 → 많은 단계에 더 많이. 가장자리(v = ±1)에 몰리고 진함
    const grains = Array.from({ length: GRAINS }, (_, i) => {
      const e = 1 - Math.random() ** 2.4
      return { x: Math.random(), v: Math.random() < 0.5 ? -e : e, need: Math.random(), speed: 0.016 + Math.random() * 0.026, size: 0.5 + Math.random() * 0.45, a: 0.2 + 0.65 * e ** 3, color: GOLD[i % GOLD.length] }
    }).toSorted((p, q) => (p.color < q.color ? -1 : 1))
    let w = 0, h = 0, id = 0, last = 0, seen = false, glow = null
    const draw = () => {
      if (!w) return
      g.globalAlpha = 1
      g.clearRect(0, 0, w, h)
      g.drawImage(glow, 0, 0, w, h)
      let color = ''
      for (const p of grains) {
        if (halfAt(amounts, p.x) < p.need) continue
        if (color !== p.color) g.fillStyle = color = p.color
        g.globalAlpha = p.a
        g.fillRect(p.x * w, h / 2 + p.v * halfAt(halves, p.x) * (h / 2), p.size, p.size)
      }
    }
    const step = (t) => {
      id = requestAnimationFrame(step)
      if (t - last < 45) return
      const dt = Math.min(0.1, (t - last) / 1000)
      last = t
      for (const p of grains) p.x = (p.x + p.speed * dt) % 1
      draw()
    }
    const size = new ResizeObserver(() => {
      w = cv.clientWidth; h = cv.clientHeight
      if (!w) return
      cv.width = w * 2; cv.height = h * 2
      g.setTransform(2, 0, 0, 2, 0, 0)
      glow = glowOf(w, h, 2, halves, amounts)
      draw()
    })
    size.observe(cv)
    const ob = new IntersectionObserver(([e]) => {
      if (still || seen === e.isIntersecting) return
      seen = e.isIntersecting
      if (seen) id = requestAnimationFrame(step); else cancelAnimationFrame(id)
    })
    ob.observe(cv)
    return () => { cancelAnimationFrame(id); size.disconnect(); ob.disconnect() }
  }, [key]) // eslint-disable-line react-hooks/exhaustive-deps
}

/** 주문 흐름: 지금 각 단계에 있는 건수를 두께와 모래양으로 나타낸 빛모래 띠. 가장 많이 몰린 단계를 진하게. steps = [{ label, count, to }] */
export function OrderFlow({ steps }) {
  const sand = useRef(null)
  const max = Math.max(...steps.map((s) => s.count))
  const share = steps.map((s) => (max ? s.count / max : 0))
  useSand(sand, share.map((v) => (v ? 0.12 + v * 0.82 : 0.03)), share.map((v) => 0.06 + v ** 1.5 * 0.94))
  return (
    <section className="box dc-flow" style={{ '--n': steps.length }}>
      <h3>주문 흐름</h3>
      <div className="dc-flow-in">
        <canvas ref={sand} aria-hidden="true" />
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

/** 많이 팔린 상품 5개: 사진과 수량 막대. 1위는 진한 금색, 2·3위는 옅은 금색, 나머지는 회색. link = 상품 코드 → 주소 (볼 권한이 없으면 null) */
export function TopGoods({ tops, link, more }) {
  const max = Math.max(...tops.map((t) => t.row.quantity), 1)
  return (
    <section className="box dc-goods">
      <h3>많이 팔린 상품 <small>최근 30일</small>{more && <Link className="lnk" to={more}>더보기</Link>}</h3>
      {tops.length === 0 && <p className="sub">최근 30일 동안 팔린 상품이 없습니다.</p>}
      <ol>{tops.map(({ row: r, imageUrl }, i) => (
        <li key={r.productCode} className={i === 0 ? 'dc-r1' : i < 3 ? 'dc-r2' : 'dc-r3'} style={{ '--v': r.quantity / max, '--d': `${i * 70}ms` }}>
          <em>{i + 1}</em><img src={imageUrl} alt="" loading="lazy" />
          <div><p><Name to={link(r.productCode)}>{r.productName}</Name><b>{won(r.quantity)}개</b></p><i className="dc-bar" /><small>{r.brandNameEn}<span>{won(r.amount)}원</span></small></div>
        </li>
      ))}</ol>
    </section>
  )
}

/** 먼저 떨어질 옵션 5개: 막대 = 최근 30일처럼 팔리면 남은 날 (30일이면 가득). 7일 안이면 붉은색, 30일 안이면 금색, 팔린 적이 없으면 회색 */
export function StockGauge({ stocks, link, more }) {
  return (
    <section className="box dc-goods">
      <h3>재고가 적은 상품 <Info>재고가 5개 이하이거나 30일 안에 다 팔릴 옵션입니다. 막대는 최근 30일처럼 팔릴 때 남은 날이고, 7일 안에 품절될 것은 붉은색입니다.</Info>{more && <Link className="lnk" to={more}>더보기</Link>}</h3>
      {stocks.length === 0 && <p className="sub">곧 떨어질 재고가 없습니다.</p>}
      <ol>{stocks.map(({ row: r, daysLeft, imageUrl }, i) => (
        <li key={r.productCode + r.optionNo} className={daysLeft === null ? 'dc-slow' : daysLeft <= 7 ? 'dc-low' : 'dc-soon'} style={{ '--v': daysLeft === null ? 1 : Math.min(1, daysLeft / 30), '--d': `${i * 70}ms` }}>
          <img src={imageUrl} alt="" loading="lazy" />
          <div><p><Name to={link(r.productCode)}>{r.productName}</Name><b>{won(r.stockQty)}개 남음</b></p><i className="dc-bar" /><small>{r.optionName}<span>{daysLeft === null ? '최근 30일 판매 없음' : `약 ${daysLeft}일 뒤 품절`}</span></small></div>
        </li>
      ))}</ol>
    </section>
  )
}

/** 두 대시보드가 같이 쓰는 상자. flow = 주문 흐름 단계 (매출 목표는 맨 위 인사 상자 안이라 여기 없음) */
export const chartBoxes = ({ charts, flow, link, rankTo, stockTo }) => [
  { id: 'hours', title: '요일 · 시간대 주문', w: flow ? 6 : 12, min: 5, el: <HourMap hours={charts.hours} /> },
  ...(flow ? [{ id: 'flow', title: '주문 흐름', w: 6, min: 5, el: <OrderFlow steps={flow} /> }] : []),
  ...(charts.cats ? [{ id: 'cats', title: '카테고리별 판매', w: 12, min: 5, el: <SalesTreemap cats={charts.cats} more={rankTo && rankTo + '?group=CATEGORY'} /> }] : []),
  ...(charts.flows ? [{ id: 'vendors', title: '입점사별 흐름', w: 12, min: 5, el: <VendorFlow rows={charts.flows} /> }] : []),
  ...(charts.tops ? [{ id: 'tops', title: '많이 팔린 상품', w: 6, min: 4, el: <TopGoods tops={charts.tops} link={link} more={rankTo} /> }] : []),
  ...(charts.stocks ? [{ id: 'stocks', title: '재고가 적은 상품', w: 6, min: 4, el: <StockGauge stocks={charts.stocks} link={link} more={stockTo} /> }] : []),
]
