import { memo, useId } from 'react'
import { won } from '../api.js'
import { Count } from './Motion.jsx'

const PAD = { top: 28, right: 12, bottom: 32, left: 52 }
const CELL = 10 // 네모 한 칸과 사이 간격

/** 이 그래프가 날짜 칸을 찾을 때 쓰는 안쪽 여백 */
export const BLOCK_PAD = PAD
export const BLOCK_H = 264

/** 0~1 사이의 뒤섞인 수. 같은 칸은 늘 같은 값이라 다시 그려도 순서가 바뀌지 않음 */
export const mix = (n) => { const v = Math.sin(n * 12.9898) * 43758.5453; return v - Math.floor(v) }

/** 하루치 네모 칸. 화면에 나올 때 여기저기서 한 칸씩 색이 채워짐 (stat.css bk-fill, --d = 켜지는 때). seed = 묶음마다 다른 수 */
const Cells = memo(function Cells({ x0, base, cols, rows, cw, ch, seed, className }) {
  return Array.from({ length: cols * rows }, (_, i) => {
    const c = i % cols, r = Math.floor(i / cols)
    return <rect key={i} x={x0 + c * cw + 0.75} y={base - (r + 1) * ch + 0.75} width={cw - 1.5} height={ch - 1.5} className={className} style={{ '--d': `${Math.round(mix(seed * 1000 + i + 1) * 1100)}ms` }} />
  })
})

/**
 * 운영자 페이지·브랜드 관리자 센터 그래프 모양: 네모를 쌓은 그래프(기본) 또는 가는 막대(bar).
 * 회색은 7일 전 같은 요일의 실제 값(prev), 금색은 그날 값. 네모 수는 눈금에 맞춘 어림이라 정확한 값은 올려서 보거나 표로.
 */
export function BlockChart({ w, h = BLOCK_H, rows, ticks, bar, today, at, seen, name, dateText, tickText }) {
  const id = useId()
  const top = ticks.at(-1)
  const iw = w - PAD.left - PAD.right
  const ih = h - PAD.top - PAD.bottom
  const base = PAD.top + ih
  const band = iw / rows.length
  const x = (i) => PAD.left + band * (i + 0.5)
  const y = (v) => base - (v / top) * ih
  const last = rows.length - 1
  const every = Math.ceil(rows.length / Math.max(1, Math.floor(iw / 48))) // 날짜 글자가 겹치지 않게
  const twin = rows.some((r) => r.prev !== undefined)
  const cols = Math.max(1, Math.round(band / CELL))
  const cw = band / cols
  const lines = Math.round(ih / CELL)
  const ch = ih / lines
  const count = (v) => (v ? Math.max(1, Math.round((v / top) * lines)) : 0)
  const used = Math.min(14, cols > 3 ? cols - 1 : cols) // 하루가 쓰는 칸 수 (날짜 사이 한 칸 띄움)
  const before = twin && used > 2 ? Math.floor(used / 3) : 0
  const from = (i) => PAD.left + i * band + Math.floor((cols - used) / 2) * cw
  const rod = Math.min(6, band * 0.4)
  // 마지막 날 숫자는 회색 막대를 피해 그날 값 위에
  const labelX = bar ? x(last) + 4 : from(last) + ((before + used) / 2) * cw
  const gap = twin ? Math.min(rod / 2 + 2, band / 4) : 0

  const atX = at === null ? 0 : bar ? x(at) + gap : from(at) + ((before + used) / 2) * cw // 그날 값(금색)의 가운데

  return (
    <>
      {ticks.map((t) => (
        <g key={t}>
          <text x={PAD.left - 18} y={y(t) + 4} textAnchor="end">{tickText(t)}</text>
          <circle cx={PAD.left - 9} cy={y(t)} r="1.5" className="bk-dot" />
          {bar && <line x1={PAD.left - 4} x2={w - PAD.right} y1={y(t)} y2={y(t)} className="bk-line" />}
        </g>
      ))}
      {!bar && (
        <>
          <defs><pattern id={id} x={PAD.left} y={PAD.top} width={cw} height={ch} patternUnits="userSpaceOnUse"><rect x=".75" y=".75" width={cw - 1.5} height={ch - 1.5} className="bk-empty" /></pattern></defs>
          <rect x={PAD.left} y={PAD.top} width={iw} height={ih} fill={`url(#${id})`} />
        </>
      )}
      {rows.map((r, i) => (last - i) % every === 0 && <text key={r.date} x={x(i)} y={h - 8} textAnchor="middle" className={r.date === today || at === i ? 'st-now' : undefined}>{r.date === today ? '오늘' : dateText(r.date)}</text>)}
      <g key={name + bar + rows.map((r) => r.date + r.value)} className={seen ? 'st-play' : 'st-wait'} style={{ '--base': `${base}px` }}>
        {rows.map((r, i) => (
          <g key={r.date} className={bar ? 'st-rise' : undefined} style={{ animationDelay: `${Math.round((i / rows.length) * 400)}ms` }}>
            <g opacity={at === null || at === i ? 1 : 0.4}>
              {bar ? (
                <>
                  {r.prev > 0 && <line x1={x(i) - gap} x2={x(i) - gap} y1={base - rod / 2} y2={Math.min(base - rod / 2, y(r.prev) + rod / 2)} strokeWidth={rod} className="bk-rod bk-prev" />}
                  {r.value > 0 && <line x1={x(i) + gap} x2={x(i) + gap} y1={base - rod / 2} y2={Math.min(base - rod / 2, y(r.value) + rod / 2)} strokeWidth={rod} className="bk-rod" />}
                </>
              ) : (
                <>
                  {before > 0 && r.prev > 0 && <Cells {...{ base, cw, ch }} x0={from(i)} cols={before} rows={count(r.prev)} seed={i * 2} className="bk-prev" />}
                  {r.value > 0 && <Cells {...{ base, cw, ch }} x0={from(i) + before * cw} cols={used - before} rows={count(r.value)} seed={i * 2 + 1} className="bk-cell" />}
                </>
              )}
            </g>
          </g>
        ))}
        {at !== null && (
          <>
            <line x1={atX} x2={atX} y1={PAD.top} y2={base} className="bk-cross" />
            <circle cx={atX} cy={y(rows[at].value)} r="4.5" className="bk-at" />
          </>
        )}
        {at === null && <text x={Math.min(labelX, w - 24)} y={y(rows[last].value) - 10} textAnchor={bar && twin ? 'start' : 'middle'} className="st-v st-late">{won(rows[last].value)}</text>}
      </g>
    </>
  )
}

/** 숫자 카드에 넣는 작은 막대: 최근 며칠, 마지막 날(오늘)만 금색 */
function MiniBars({ values }) {
  const max = Math.max(...values, 1)
  return (
    <svg className="bk-mini" width={values.length * 8 - 4} height="36" aria-hidden="true">
      {values.map((v, i) => <line key={i} x1={i * 8 + 2} x2={i * 8 + 2} y1="35" y2={33 - (v / max) * 32} className={i === values.length - 1 ? 'on' : undefined} />)}
    </svg>
  )
}

/** 숫자 카드: 오늘 값 + 최근 7일 작은 막대, 아래 칸은 어제와 비교 */
export function StatCard({ name, n, unit, values, foot, icon }) {
  return (
    <div className="ad-card">
      <div><span>{name}</span>{icon && <i className="gl-ic" aria-hidden="true">{icon}</i>}<b><Count n={n} /><small>{unit}</small></b>{values && <MiniBars values={values} />}</div>
      <p>{foot}</p>
    </div>
  )
}

/** 어제와의 차이: +3, −1, 0 */
export const diff = (n) => (n > 0 ? '+' : n < 0 ? '−' : '') + won(Math.abs(n))
