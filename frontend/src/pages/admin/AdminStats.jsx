import { useMemo, useState } from 'react'
import { won } from '../../api.js'
import StatChart from './StatChart.jsx'

// 기간: 오늘부터 거꾸로 [며칠 전부터, 며칠 전까지)
const RANGES = [['prev7', '지난 7일', 14, 7], ['last7', '최근 7일', 7, 0], ['last30', '최근 30일', 30, 0]]
const TRAFFIC = [['visitors', '방문자', '명'], ['pageViews', '페이지뷰', '뷰'], ['joins', '가입자', '명']]

const sum = (days, key) => days.reduce((a, d) => a + d[key], 0)
const cut = (days, from, to) => days.slice(days.length - from, days.length - to)

function Ranges({ value, onChange, table, onTable }) {
  return (
    <div className="st-tools">
      <div className="chips" role="group" aria-label="기간">{RANGES.map(([k, label]) => <button key={k} type="button" className={'chip' + (value === k ? ' on' : '')} aria-pressed={value === k} onClick={() => onChange(k)}>{label}</button>)}</div>
      <button type="button" className="lnk-btn" aria-pressed={table} onClick={() => onTable(!table)}>{table ? '그래프로 보기' : '표로 보기'}</button>
    </div>
  )
}

function useRange(days, key) {
  const [range, setRange] = useState('last7')
  const [table, setTable] = useState(false)
  const [, , from, to] = RANGES.find((r) => r[0] === range)
  const rows = useMemo(() => cut(days, from, to).map((d) => ({ date: d.date, value: d[key] })), [days, from, to, key])
  return { rows, table, tools: <Ranges value={range} onChange={setRange} table={table} onTable={setTable} /> }
}

/** 대시보드 그래프: 결제완료건수 · 오늘 방문자/페이지뷰/가입자/총 회원 수 · 방문자/페이지뷰/가입자 (개수만, 최근 30일) */
export default function AdminStats({ stats }) {
  const { days, memberTotal } = stats
  const [tab, setTab] = useState('visitors')
  const [, tabName, unit] = TRAFFIC.find((t) => t[0] === tab)
  const paid = useRange(days, 'paidOrders')
  const traffic = useRange(days, tab)
  const now = days.at(-1)
  const yesterday = days.at(-2)
  const last7 = cut(days, 7, 0)
  const prev7 = cut(days, 14, 7)

  return (
    <>
      <section className="box st-box">
        <div>
          <div className="st-h"><h3>결제완료건수</h3>{paid.tools}</div>
          <StatChart name="결제완료건수" unit="건" bar rows={paid.rows} today={now.date} table={paid.table} />
        </div>
        <div className="st-rep">
          <h3>오늘 리포트</h3>
          <dl>
            <div><dt>오늘</dt><dd><b>{won(now.paidOrders)}건</b><span>어제 {won(yesterday.paidOrders)}건</span></dd></div>
            <div><dt>최근 7일</dt><dd><b>{won(sum(last7, 'paidOrders'))}건</b><span>지난 7일 {won(sum(prev7, 'paidOrders'))}건</span></dd></div>
            <div><dt>최근 30일</dt><dd><b>{won(sum(days, 'paidOrders'))}건</b><span>하루 평균 {(sum(days, 'paidOrders') / days.length).toFixed(1)}건</span></dd></div>
          </dl>
        </div>
      </section>

      <section className="box st-now-box" aria-label="오늘 방문과 회원">
        {TRAFFIC.map(([k, label, u]) => <div key={k}><span>오늘 {label}</span><b>{won(now[k])}<small>{u}</small></b></div>)}
        <div><span>총 회원 수</span><b>{won(memberTotal)}<small>명</small></b></div>
      </section>

      <section className="box st-box">
        <div>
          <div className="st-h">
            <div className="st-tabs" role="tablist" aria-label="그래프 고르기">{TRAFFIC.map(([k, label]) => <button key={k} type="button" role="tab" aria-selected={tab === k} className={tab === k ? 'on' : undefined} onClick={() => setTab(k)}>{label}</button>)}</div>
            {traffic.tools}
          </div>
          <StatChart name={tabName} unit={unit} rows={traffic.rows} today={now.date} table={traffic.table} />
        </div>
        <div className="st-rep">
          <h3>오늘 리포트</h3>
          <dl>{TRAFFIC.map(([k, label, u]) => (
            <div key={k}><dt>{label}</dt><dd><b>{won(now[k])}{u}</b><span>어제 {won(yesterday[k])}{u} · 7일 하루 평균 {k === 'joins' ? (sum(last7, k) / 7).toFixed(1) : won(Math.round(sum(last7, k) / 7))}{u}</span></dd></div>
          ))}</dl>
          <p className="sub">방문자는 하루에 한 번만 세고, 페이지뷰는 화면을 옮길 때마다 셉니다.</p>
        </div>
      </section>
    </>
  )
}
