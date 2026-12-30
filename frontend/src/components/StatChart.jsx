import { useContext, useEffect, useMemo, useRef, useState } from 'react'
import { won } from '../api.js'
import { BLOCK_H, BLOCK_PAD, BlockChart } from './BlockChart.jsx'
import { BoxFit } from './Board.jsx'
import Info from './Info.jsx'

const DESK_H = 190 // 대시보드에서는 첫 화면에 더 많이 보이게 낮게
const WEEK = '일월화수목금토'
const md = (d) => `${Number(d.slice(5, 7))}/${Number(d.slice(8))}`
const full = (d) => `${Number(d.slice(5, 7))}월 ${Number(d.slice(8))}일 (${WEEK[new Date(d + 'T00:00:00').getDay()]})`

/** 눈금: 0부터 4칸 안팎, 1·2·2.5·5 단위의 정수 (모두 0이면 0~4) */
function ticksOf(max) {
  const raw = Math.max(max, 4) / 4
  const p = 10 ** Math.floor(Math.log10(raw))
  const step = Math.max(1, (p < 10 ? [1, 2, 5, 10] : [1, 2, 2.5, 5, 10]).map((k) => k * p).find((s) => s >= raw))
  const n = Math.ceil(Math.max(max, 4) / step)
  return Array.from({ length: n + 1 }, (_, i) => i * step)
}

/**
 * 하루 한 값 그래프. bar = 가는 막대(건수), 아니면 네모를 쌓은 그래프. 7일 전 값이 있으면 옆에 회색으로.
 * 화면에 보이기 시작할 때, 그리고 탭·기간을 바꿀 때 막대는 바닥에서 올라오고 네모는 한 칸씩 채워짐(stat.css).
 * 마우스를 올리거나 ← → 로 날짜를 옮기면 그날 값, [표로 보기]면 같은 값을 표로.
 * @param rows [{ date, value, label }] label = 날짜 대신 보일 이름 (주 단위 등), prev = 7일 전 값  @param unit 건·명·뷰  @param today 마지막 날이 오늘이면 그 날짜 (글자를 진하게)
 */
export function StatChart({ name, rows, unit, bar, today, table }) {
  const box = useRef(null)
  const fit = useContext(BoxFit) // null = 대시보드 밖, 참 = 대시보드에서 상자 높이를 정함(그 높이에 맞춤)
  const [w, setW] = useState(0)
  const [tall, setTall] = useState(BLOCK_H)
  const h = fit ? Math.max(150, tall) : fit === null ? BLOCK_H : DESK_H
  const [at, setAt] = useState(null)
  useEffect(() => {
    const ob = new ResizeObserver(([e]) => { setW(Math.round(e.contentRect.width)); setTall(Math.floor(e.contentRect.height)) })
    ob.observe(box.current)
    return () => ob.disconnect()
  }, [])
  const [seen, setSeen] = useState(false)
  useEffect(() => {
    const ob = new IntersectionObserver(([e]) => { if (e.isIntersecting) { setSeen(true); ob.disconnect() } }, { threshold: 0.4 })
    ob.observe(box.current)
    return () => ob.disconnect()
  }, [])
  useEffect(() => { setAt(null) }, [rows])

  const ticks = ticksOf(Math.max(...rows.map((r) => Math.max(r.value, r.prev || 0))))
  const top = ticks.at(-1)
  const { left } = BLOCK_PAD
  const band = (w - left - BLOCK_PAD.right) / rows.length
  const x = (i) => left + band * (i + 0.5)
  const last = rows.length - 1
  const move = (e) => {
    const i = Math.floor((e.clientX - box.current.getBoundingClientRect().left - left) / band)
    setAt(i >= 0 && i <= last ? i : null)
  }
  const key = (e) => {
    const d = { ArrowLeft: -1, ArrowRight: 1 }[e.key]
    if (d) { e.preventDefault(); setAt((i) => Math.min(last, Math.max(0, (i ?? (d < 0 ? last + 1 : -1)) + d))) }
    if (e.key === 'Escape') setAt(null)
  }

  const tickText = (t) => (top < 10000 ? won(t) : t ? won(t / 10000) + '만' : 0)
  const twin = rows.some((r) => r.prev !== undefined)
  // 설명 상자는 막대를 가리지 않게 옆에
  const tipLeft = at === null ? 0 : x(at) > w / 2 ? x(at) - 86 : x(at) + 86

  return (
    <div className="st-chart" ref={box}>
      {twin && !table && <p className="bk-key"><span>{name}</span><span className="prev">7일 전</span></p>}
      {table ? (
        <div className="st-tb"><table className="tb"><thead><tr><th>날짜</th><th>{name}</th>{twin && <th>7일 전</th>}</tr></thead>
          <tbody>{rows.toReversed().map((r) => <tr key={r.date}><td>{r.label || full(r.date)}{r.date === today && ' · 오늘'}</td><td>{won(r.value)}{unit}</td>{twin && <td>{won(r.prev)}{unit}</td>}</tr>)}</tbody></table></div>
      ) : w > 0 && (
        <>
          <svg width={w} height={h} role="img" tabIndex={0} aria-label={`${name} 그래프, ${full(rows[0].date)}부터 ${full(rows[last].date)}까지 합계 ${won(rows.reduce((a, r) => a + r.value, 0))}${unit}`}
            onPointerMove={move} onPointerDown={move} onPointerLeave={() => setAt(null)} onKeyDown={key} onBlur={() => setAt(null)}>
            <BlockChart {...{ w, h, rows, ticks, bar, today, at, seen, name, tickText }} dateText={md} />
          </svg>
          {!bar && seen && at === null && <div className="bk-pass" key={rows[0].date + rows.length} aria-hidden="true" style={{ left, right: BLOCK_PAD.right, top: BLOCK_PAD.top, height: h - BLOCK_PAD.top - BLOCK_PAD.bottom }}>{rows.map((r, i) => <i key={r.date} style={{ '--d': `${1.6 + (i / rows.length) * 2.4}s` }} />)}</div>}
          {at !== null && <div className="st-tip" role="status" style={{ left: tipLeft, top: 4 }}><b>{won(rows[at].value)}{unit}</b><span>{rows[at].label || full(rows[at].date)}</span>{twin && <span className="prev">7일 전 {won(rows[at].prev)}{unit}</span>}</div>}
        </>
      )}
    </div>
  )
}

// 기간: 오늘부터 거꾸로 [며칠 전부터, 며칠 전까지)
const RANGES = [['prev7', '지난 7일', 14, 7], ['last7', '최근 7일', 7, 0], ['last30', '최근 30일', 30, 0]]

const cut = (days, from, to) => days.slice(days.length - from, days.length - to)
const sum = (days, key) => days.reduce((a, d) => a + d[key], 0)

function Ranges({ value, onChange, table, onTable }) {
  return (
    <div className="st-tools">
      <div className="chips" role="group" aria-label="기간">{RANGES.map(([k, label]) => <button key={k} type="button" className={'chip' + (value === k ? ' on' : '')} aria-pressed={value === k} onClick={() => onChange(k)}>{label}</button>)}</div>
      <button type="button" className="lnk-btn" aria-pressed={table} onClick={() => onTable(!table)}>{table ? '그래프로 보기' : '표로 보기'}</button>
    </div>
  )
}

/** 기간·표 보기를 고르는 도구와 고른 기간의 값 */
function useRange(days, key) {
  const [range, setRange] = useState('last7')
  const [table, setTable] = useState(false)
  const [, , from, to] = RANGES.find((r) => r[0] === range)
  // 7일 전 값은 보이는 날 모두에 있을 때만 (30일은 앞쪽 7일이 비어서 넣지 않음)
  const rows = useMemo(() => {
    const start = days.length - from
    return cut(days, from, to).map((d, i) => ({ date: d.date, value: d[key], prev: start >= 7 ? days[start + i - 7][key] : undefined }))
  }, [days, from, to, key])
  return { rows, table, tools: <Ranges value={range} onChange={setRange} table={table} onTable={setTable} /> }
}

/** 결제완료건수 상자: 막대그래프 + 오늘 리포트 */
export function PaidOrders({ days }) {
  const { rows, table, tools } = useRange(days, 'paidOrders')
  const now = days.at(-1)
  const count = (list) => won(sum(list, 'paidOrders'))
  return (
    <section className="box st-box">
      <div>
        <div className="st-h"><h3>결제완료건수</h3>{tools}</div>
        <StatChart name="결제완료건수" unit="건" bar rows={rows} today={now.date} table={table} />
      </div>
      <div className="st-rep">
        <h3>오늘 리포트</h3>
        <dl>
          <div><dt>오늘</dt><dd><b>{won(now.paidOrders)}건</b><span>어제 {won(days.at(-2).paidOrders)}건</span></dd></div>
          <div><dt>최근 7일</dt><dd><b>{count(cut(days, 7, 0))}건</b><span>지난 7일 {count(cut(days, 14, 7))}건</span></dd></div>
          <div><dt>최근 30일</dt><dd><b>{count(days)}건</b><span>하루 평균 {(sum(days, 'paidOrders') / days.length).toFixed(1)}건</span></dd></div>
        </dl>
      </div>
    </section>
  )
}

/** 탭으로 값을 바꿔 보는 선그래프 상자. metrics = [[값 이름, 화면 이름, 단위, 하루 평균을 소수로]], note = 세는 기준 안내 */
export function TabChart({ days, metrics, note }) {
  const [tab, setTab] = useState(metrics[0][0])
  const [, name, unit] = metrics.find((m) => m[0] === tab)
  const { rows, table, tools } = useRange(days, tab)
  const now = days.at(-1)
  const last7 = cut(days, 7, 0)
  return (
    <section className="box st-box">
      <div>
        <div className="st-h">
          <div className="st-tt"><div className="st-tabs" role="tablist" aria-label="그래프 고르기">{metrics.map(([k, label]) => <button key={k} type="button" role="tab" aria-selected={tab === k} className={tab === k ? 'on' : undefined} onClick={() => setTab(k)}>{label}</button>)}</div>{note && <Info>{note}</Info>}</div>
          {tools}
        </div>
        <StatChart name={name} unit={unit} rows={rows} today={now.date} table={table} />
      </div>
      <div className="st-rep">
        <h3>오늘 리포트</h3>
        <dl>{metrics.map(([k, label, u, small]) => (
          <div key={k}><dt>{label}</dt><dd><b>{won(now[k])}{u}</b><span>어제 {won(days.at(-2)[k])}{u} · 7일 하루 평균 {small ? (sum(last7, k) / 7).toFixed(1) : won(Math.round(sum(last7, k) / 7))}{u}</span></dd></div>
        ))}</dl>
      </div>
    </section>
  )
}
