import { useEffect, useRef, useState } from 'react'
import { won } from '../../api.js'

const H = 220
const PAD = { top: 24, right: 12, bottom: 28, left: 44 }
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
 * 하루 한 값 그래프 (한 계열이라 범례 없이 제목이 이름). bar = 막대(건수), 아니면 선 + 옅은 면.
 * 화면에 보이기 시작할 때, 그리고 탭·기간을 바꿀 때 바닥에서 올라옴(admin.css st-rise).
 * 마우스를 올리거나 ← → 로 날짜를 옮기면 그날 값, [표로 보기]면 같은 값을 표로.
 * @param rows [{ date, value }]  @param unit 건·명·뷰  @param today 마지막 날이 오늘이면 그 날짜 (금색으로 표시)
 */
export default function StatChart({ name, rows, unit, bar, today, table }) {
  const box = useRef(null)
  const [w, setW] = useState(0)
  const [at, setAt] = useState(null)
  useEffect(() => {
    const ob = new ResizeObserver(([e]) => setW(Math.round(e.contentRect.width)))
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

  const ticks = ticksOf(Math.max(...rows.map((r) => r.value)))
  const top = ticks.at(-1)
  const iw = w - PAD.left - PAD.right
  const ih = H - PAD.top - PAD.bottom
  const band = iw / rows.length
  const x = (i) => PAD.left + band * (i + 0.5)
  const y = (v) => PAD.top + ih - (v / top) * ih
  const base = PAD.top + ih
  const bw = Math.min(24, band * 0.6)
  const every = Math.ceil(rows.length / Math.max(1, Math.floor(iw / 48))) // 날짜 글자가 겹치지 않게
  const line = rows.map((r, i) => `${i ? 'L' : 'M'}${x(i)},${y(r.value)}`).join('')
  const color = (r) => (r.date === today ? 'var(--point)' : 'var(--ink)')
  const last = rows.length - 1
  const move = (e) => {
    const i = Math.floor((e.clientX - box.current.getBoundingClientRect().left - PAD.left) / band)
    setAt(i >= 0 && i <= last ? i : null)
  }
  const key = (e) => {
    const d = { ArrowLeft: -1, ArrowRight: 1 }[e.key]
    if (d) { e.preventDefault(); setAt((i) => Math.min(last, Math.max(0, (i ?? (d < 0 ? last + 1 : -1)) + d))) }
    if (e.key === 'Escape') setAt(null)
  }

  return (
    <div className="st-chart" ref={box}>
      {table ? (
        <div className="st-tb"><table className="tb"><thead><tr><th>날짜</th><th>{name}</th></tr></thead>
          <tbody>{rows.toReversed().map((r) => <tr key={r.date}><td>{full(r.date)}{r.date === today && ' · 오늘'}</td><td>{won(r.value)}{unit}</td></tr>)}</tbody></table></div>
      ) : w > 0 && (
        <>
          <svg width={w} height={H} role="img" tabIndex={0} aria-label={`${name} 그래프, ${full(rows[0].date)}부터 ${full(rows[last].date)}까지 합계 ${won(rows.reduce((a, r) => a + r.value, 0))}${unit}`}
            onPointerMove={move} onPointerDown={move} onPointerLeave={() => setAt(null)} onKeyDown={key} onBlur={() => setAt(null)}>
            {ticks.map((t) => <g key={t}><line x1={PAD.left} x2={w - PAD.right} y1={y(t)} y2={y(t)} className={t ? 'st-grid' : 'st-base'} /><text x={PAD.left - 10} y={y(t) + 4} textAnchor="end">{won(t)}</text></g>)}
            {rows.map((r, i) => (last - i) % every === 0 && <text key={r.date} x={x(i)} y={H - 8} textAnchor="middle" className={r.date === today ? 'st-now' : undefined}>{r.date === today ? '오늘' : md(r.date)}</text>)}
            {/* key가 바뀌면(탭·기간) 새로 그려져 다시 올라옴 */}
            <g key={name + rows[0].date + rows.length} className={seen ? 'st-play' : 'st-wait'} style={{ '--base': `${base}px` }}>
            {bar ? rows.map((r, i) => {
              if (!r.value) return null
              return <rect key={r.date} className="st-rise" style={{ animationDelay: `${Math.round((i / rows.length) * 400)}ms` }} x={x(i) - bw / 2} y={y(r.value)} width={bw} height={base - y(r.value)} fill={color(r)} opacity={at === null || at === i ? 1 : 0.35} />
            }) : <>
              <path d={`${line}L${x(last)},${base}L${x(0)},${base}z`} className="st-rise" fill="var(--ink)" opacity=".07" />
              <path d={line} className="st-rise" vectorEffect="non-scaling-stroke" fill="none" stroke="var(--ink)" strokeWidth="2" strokeLinejoin="round" strokeLinecap="round" />
              {at !== null && <line x1={x(at)} x2={x(at)} y1={PAD.top} y2={base} className="st-cross" />}
              <circle className="st-late" cx={x(last)} cy={y(rows[last].value)} r="4.5" fill={color(rows[last])} stroke="var(--white)" strokeWidth="2" />
              {at !== null && <circle cx={x(at)} cy={y(rows[at].value)} r="5" fill={color(rows[at])} stroke="var(--white)" strokeWidth="2" />}
            </>}
            {/* 마지막 날 값만 글자로 (나머지는 올려서 보거나 표로) */}
            {at === null && <text x={x(last)} y={y(rows[last].value) - 10} textAnchor="middle" className="st-v st-late">{won(rows[last].value)}</text>}
            </g>
          </svg>
          {at !== null && <div className="st-tip" role="status" style={{ left: Math.min(w - 74, Math.max(74, x(at))), top: Math.max(0, y(rows[at].value) - 66) }}><b>{won(rows[at].value)}{unit}</b><span>{full(rows[at].date)}</span></div>}
        </>
      )}
    </div>
  )
}
