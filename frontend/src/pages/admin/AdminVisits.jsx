import { useMemo, useState } from 'react'
import { won } from '../../api.js'
import { StatChart } from '../../components/StatChart.jsx'
import { MonthPick } from './AdminSales.jsx'
import { Table, useList } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'

const METRIC = [['visitors', '방문자', '명'], ['pageViews', '페이지뷰', '뷰'], ['joins', '가입자', '명']]
const short = (d) => `${Number(d.slice(5, 7))}/${Number(d.slice(8))}`

/** 날마다 값을 일요일부터 한 주씩 더함 (달의 처음과 끝은 남은 날만) */
function weeks(days) {
  const out = []
  for (const d of days) {
    if (!out.length || new Date(d.date + 'T00:00:00').getDay() === 0) out.push({ date: d.date, visitors: 0, pageViews: 0, joins: 0, paidOrders: 0 })
    const w = out.at(-1)
    for (const k of ['visitors', 'pageViews', 'joins', 'paidOrders']) w[k] += d[k]
    w.label = `${short(w.date)} ~ ${short(d.date)}`
  }
  return out
}

/** 방문 통계: 일·주 단위, 네모·막대 그래프, 접속 기기, 날짜별 표 */
export default function AdminVisits() {
  const { data, error } = useList('/admin/stats/visits', ['ym'])
  const [unit, setUnit] = useState('day')
  const [bar, setBar] = useState(false)
  const [key, setKey] = useState('visitors')
  const rows = useMemo(() => (data ? (unit === 'day' ? data.days : weeks(data.days)) : []), [data, unit])
  const [, name, u] = METRIC.find((m) => m[0] === key)
  const points = useMemo(() => rows.map((r) => ({ date: r.date, value: r[key], label: r.label })), [rows, key])
  const all = data?.channels.reduce((a, c) => a + c.visitors, 0)
  const toggle = (value, set, items, label) => <div className="chips" role="group" aria-label={label}>{items.map(([v, l]) => <button key={l} type="button" className={'chip' + (value === v ? ' on' : '')} aria-pressed={value === v} onClick={() => set(v)}>{l}</button>)}</div>
  return (
    <>
      <h1 className="pt">방문 통계 <Info>방문자 수는 1인당 하루 1회 집계합니다. 주간 방문자 수는 일별 방문자 수의 합계입니다. 방문 기록은 90일간 보관합니다{data?.from && ` (지금은 ${data.from}부터)`}.</Info></h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <MonthPick ym={data.ym} today={data.today} />
          <section className="box">
            <div className="st-h">
              <div className="st-tabs" role="tablist" aria-label="그래프 선택">{METRIC.map(([k, l]) => <button key={k} type="button" role="tab" aria-selected={k === key} className={k === key ? 'on' : undefined} onClick={() => setKey(k)}>{l}</button>)}</div>
              <div className="st-tools">{toggle(unit, setUnit, [['day', '일'], ['week', '주']], '단위')}{toggle(bar, setBar, [[false, '네모'], [true, '막대']], '그래프 모양')}</div>
            </div>
            <StatChart key={String(bar)} name={name} unit={u} bar={bar} rows={points} today={unit === 'day' ? data.today : undefined} />
          </section>
          <section className="box">
            <h3>접속 기기</h3>
            {data.channels.length === 0 ? <p className="sub">이 달의 방문 기록이 없습니다.</p> : (
              <ul className="ad-bars">{data.channels.map((c) => <li key={c.name}><div><span>{c.name}</span><i style={{ '--w': c.visitors / all }} /><b>{won(c.visitors)}명 <small>{Math.round((c.visitors / all) * 100)}%</small></b></div></li>)}</ul>
            )}
          </section>
          <section className="box">
            <h3>{unit === 'day' ? '날짜별' : '주별'}</h3>
            <Table cols={[0, 0, 0, 0, 0]} head={['기간', '방문자', '페이지뷰', '가입자', '결제 완료']} rows={rows} empty="기록이 없습니다.">
              {rows.toReversed().map((r) => <tr key={r.date}><td>{r.label || r.date}</td><td>{won(r.visitors)}</td><td>{won(r.pageViews)}</td><td>{won(r.joins)}</td><td>{won(r.paidOrders)}</td></tr>)}
            </Table>
          </section>
        </>
      )}
    </>
  )
}
