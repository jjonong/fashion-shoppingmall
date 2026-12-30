import { useSearchParams } from 'react-router-dom'
import { won } from '../../api.js'
import { StatChart } from '../../components/StatChart.jsx'
import { useList } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'

const WEEK = ['일', '월', '화', '수', '목', '금', '토']
const pad = (n) => String(n).padStart(2, '0')

/** 연도 + 달 고르기 (매출·방문 통계가 같이 씀). nets가 있으면 달마다 그 값 */
export function MonthPick({ ym, today }) {
  const [, setParams] = useSearchParams()
  const [y, m] = ym.split('-').map(Number)
  const [ty, tm] = today.split('-').map(Number)
  const go = (year, month) => setParams({ ym: `${year}-${pad(year === ty ? Math.min(month, tm) : month)}` })
  return (
    <div className="box ad-month">
      <select className="p-brand" value={y} onChange={(e) => go(Number(e.target.value), m)} aria-label="연도">
        {Array.from({ length: ty - Math.min(y, 2026) + 1 }, (_, i) => ty - i).map((v) => <option key={v} value={v}>{v}년</option>)}
      </select>
      <div className="ad-months" role="group" aria-label="달">{Array.from({ length: 12 }, (_, i) => i + 1).map((v) => (
        <button key={v} type="button" className={v === m ? 'on' : undefined} aria-pressed={v === m} disabled={y === ty && v > tm} onClick={() => go(y, v)}>{v}월</button>
      ))}</div>
    </div>
  )
}

/** 매출 통계: 달 합계 → 날마다 결제 그래프 → 달력 */
export default function AdminSales() {
  const { data, error } = useList('/admin/stats/sales', ['ym'])
  const sum = (k) => data.days.reduce((a, d) => a + d[k], 0)
  const past = data?.days.filter((d) => d.date <= data.today)
  const net = data && sum('paid') - sum('refund')
  return (
    <>
      <h1 className="pt">매출 통계 <Info>결제액은 결제일, 환불액은 환불일 기준으로 집계합니다.<br />배송비와 교환 배송비는 포함하며 쿠폰 할인액과 포인트 사용액은 제외합니다.</Info></h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <MonthPick ym={data.ym} today={data.today} />
          <section className="box ad-sales" aria-label="달 합계">
            <div><span>결제 금액</span><b>{won(sum('paid'))}원</b><small>{won(sum('orders'))}건</small></div>
            <div className="ad-minus"><span>환불 금액</span><b>{won(sum('refund'))}원</b></div>
            <div className="ad-net"><span>매출액</span><b>{won(net)}원</b><small>지난달 {won(data.prevNet)}원</small></div>
            <div><span>{data.ym.slice(0, 4)}년 매출액</span><b>{won(data.months.reduce((a, m) => a + m.net, 0))}원</b></div>
          </section>
          <section className="box">
            <h3>날마다 결제 금액</h3>
            <StatChart name="결제 금액" unit="원" bar rows={past.map((d) => ({ date: d.date, value: d.paid }))} today={data.today} />
          </section>
          <section className="box">
            <h3>{data.ym.replace('-', '년 ')}월 달력</h3>
            <div className="ad-cal">
              {WEEK.map((w) => <b key={w} className="ad-cal-w">{w}</b>)}
              {Array.from({ length: new Date(data.days[0].date + 'T00:00:00').getDay() }, (_, i) => <i key={i} />)}
              {data.days.map((d) => {
                const has = d.paid || d.refund
                return (
                  <div key={d.date} className={'ad-day' + (d.date === data.today ? ' now' : '') + (has ? '' : ' none')}>
                    <time dateTime={d.date}>{Number(d.date.slice(8))}<em>일 ({WEEK[new Date(d.date + 'T00:00:00').getDay()]})</em></time>
                    {has ? <><span><em>결제</em>{won(d.paid)}</span><span className="ad-minus"><em>환불</em>{won(d.refund)}</span><span className="ad-net"><em>매출</em>{won(d.paid - d.refund)}</span></> : null}
                  </div>
                )
              })}
            </div>
            <p className="ad-legend"><span>결제 금액</span><span className="ad-minus">환불 금액</span><span className="ad-net">매출액 (결제 − 환불)</span></p>
          </section>
        </>
      )}
    </>
  )
}
