import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { won } from '../api.js'
import { Count, usePointer } from './Motion.jsx'

/** 유리 상자 하나 (비스듬히 본 육면체): 윗면 가운데 (x, y), 반 폭 a, 높이 h */
function Cube({ x, y, a, h, gold }) {
  const b = a * 0.52
  return (
    <g>
      <path d={`M${x - a},${y}L${x},${y + b}V${y + b + h}L${x - a},${y + h}z`} fill={gold ? 'url(#hl-g1)' : 'url(#hl-w1)'} />
      <path d={`M${x + a},${y}L${x},${y + b}V${y + b + h}L${x + a},${y + h}z`} fill={gold ? 'url(#hl-g2)' : 'url(#hl-w2)'} />
      <path d={`M${x},${y - b}L${x + a},${y}L${x},${y + b}L${x - a},${y}z`} fill={gold ? 'url(#hl-g0)' : 'url(#hl-w0)'} stroke="#fff" strokeOpacity=".9" strokeLinejoin="round" />
    </g>
  )
}

const Piece = ({ children }) => <svg viewBox="0 0 360 190">{children}</svg>

const Fill = ({ id, from, to, o = 1, p = 1 }) => <linearGradient id={id} x1="0" y1="0" x2="0" y2="1"><stop stopColor={from} stopOpacity={o} /><stop offset="1" stopColor={to} stopOpacity={p} /></linearGradient>

const RUN = { duration: 5500, delay: 900, iterations: Infinity, fill: 'backwards' }
const LAND = 0.76 // 한 바퀴 중 빛이 어제 자리에 닿는 때. 나머지는 쉼

/** 선 위 x 자리의 높이. 점 사이 곡선(가운데가 조절점)을 x로 풀어 빛이 늘 선 위에 있게 */
function heightAt(pts, x) {
  const i = Math.min(pts.length - 2, Math.max(0, pts.findIndex(([px]) => px > x) - 1))
  const [ax, ay] = pts[i], [bx, by] = pts[i + 1]
  const u = Math.min(1, Math.max(0, (x - ax) / (bx - ax)))
  let lo = 0, hi = 1
  for (let k = 0; k < 14; k++) { const t = (lo + hi) / 2; if (1.5 * t - 1.5 * t * t + t ** 3 < u) lo = t; else hi = t }
  return ay + (by - ay) * (3 * lo * lo - 2 * lo ** 3)
}

/** 물결 위를 지나가는 빛 한 점과 꼬리, 어제 자리에서 퍼지는 고리. 자리를 미리 다 계산해 두고 옮기기(transform)만 해서
 *  화면을 매번 다시 그리지 않음(그래픽이 약한 PC에서 끊기지 않게). '동작 줄이기'면 없음 */
function useRun(box, pts, end) {
  const key = pts.join()
  useEffect(() => {
    const el = box.current
    if (matchMedia('(prefers-reduced-motion:reduce)').matches) return undefined
    const dot = el.querySelector('.hl-dot'), ring = el.querySelector('.hl-ring')
    const lit = [...el.querySelectorAll('.hl-f u')].map((u) => u.animate([
      { transform: 'translateX(0)', opacity: 0 }, { opacity: 1, offset: 0.08 }, { opacity: 1, offset: LAND },
      { transform: `translateX(${(end / TAIL) * 100}%)`, opacity: 0, offset: LAND + 0.1 }, { transform: `translateX(${(end / TAIL) * 100}%)`, opacity: 0 },
    ].map((k, i) => (i === 2 ? { ...k, transform: `translateX(${(end / TAIL) * 100}%)` } : k)), RUN))
    lit.push(ring.animate([{ transform: 'scale(.4)', opacity: 0, offset: 0 }, { transform: 'scale(.4)', opacity: 0, offset: LAND - 0.001 }, { transform: 'scale(.4)', opacity: 0.8, offset: LAND }, { transform: 'scale(4.5)', opacity: 0, offset: 0.97 }, { transform: 'scale(4.5)', opacity: 0 }], RUN))
    let run = null
    const size = new ResizeObserver(() => {
      const w = el.clientWidth, h = el.clientHeight
      const at = (x) => `translate(${((x / 100) * w).toFixed(1)}px,${((heightAt(pts, x) / 100) * h).toFixed(1)}px)`
      const steps = Array.from({ length: 101 }, (_, i) => ({ transform: at((i / 100) * end), opacity: Math.min(1, i / 10), offset: (i / 100) * LAND }))
      const old = run
      run = dot.animate([...steps, { transform: at(end), opacity: 0, offset: LAND + 0.1 }, { transform: at(end), opacity: 0 }], RUN)
      run.currentTime = lit[0].currentTime
      old?.cancel()
    })
    size.observe(el)
    return () => { size.disconnect(); run?.cancel(); lit.forEach((a) => a.cancel()) }
  }, [key]) // eslint-disable-line react-hooks/exhaustive-deps
}

const TAIL = 22 // 빛 꼬리 길이 (그래프 폭의 %)
const mask = (body) => ({ '--mask': `url("data:image/svg+xml,${encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" preserveAspectRatio="none">${body}</svg>`)}")` })

/** 인사 상자 아래에 깔리는 물결: 어제까지 14일의 실제 값 (오늘은 아직 덜 찬 값이라 뺌). 올리면 그날 값 */
function Wave({ name, unit, days }) {
  const [at, setAt] = useState(null)
  const max = Math.max(...days.map((d) => d.value), 1)
  const px = (i) => ((i + 0.5) / days.length) * 100
  const py = (v) => 92 - (v / max) * 80
  const pts = [[0, py(days[0].value)], ...days.map((d, i) => [px(i), py(d.value)]), [100, py(days.at(-1).value)]]
  const line = 'M' + pts[0].join() + pts.slice(1).map(([x, y], i) => { const [a, b] = pts[i]; const c = (a + x) / 2; return `C${c},${b} ${c},${y} ${x},${y}` }).join('')
  const day = (d) => `${Number(d.date.slice(5, 7))}/${Number(d.date.slice(8))}`
  const total = days.reduce((a, d) => a + d.value, 0)
  const box = useRef(null)
  const end = px(days.length - 1)
  const spot = { left: end + '%', top: py(days.at(-1).value) + '%' }
  useRun(box, pts, end)
  return (
    <div className="hl-w">
      <p>최근 14일 {name} <b>{won(total)}{unit}</b></p>
      <div role="img" aria-label={`어제까지 14일 ${name} ${won(total)}${unit}`} ref={box} onPointerLeave={() => setAt(null)}>
        {/* 선·면 모양으로 오려 낸 창 뒤로 색 띠(b)와 빛(u)이 지나감 */}
        <div className="hl-draw" aria-hidden="true">
          <span className="hl-f" style={mask(`<linearGradient id="g" x2="0" y2="1"><stop stop-opacity=".5"/><stop offset="1" stop-opacity=".04"/></linearGradient><path d="${line}V100H0Z" fill="url(#g)"/><g fill="none" stroke="#000" stroke-linejoin="round"><path d="${line}" stroke-width="11" stroke-opacity=".16" vector-effect="non-scaling-stroke"/><path d="${line}" stroke-width="3.5" vector-effect="non-scaling-stroke"/></g>`)}><b /><u /></span>
        </div>
        <span className="hl-end" style={spot} /><span className="hl-end hl-ring" style={spot} /><span className="hl-dot" />
        {days.map((d, i) => <i key={d.date} onPointerEnter={() => setAt(i)} />)}
        {at !== null && days[at] && <span className={'hl-tip' + (at < 2 ? ' hl-tl' : at > days.length - 3 ? ' hl-tr' : '')} style={{ left: px(at) + '%', top: py(days[at].value) + '%' }}><em>{day(days[at])} <b>{won(days[at].value)}{unit}</b></em></span>}
      </div>
    </div>
  )
}

/**
 * 대시보드 맨 위 인사 상자 (운영자 페이지·브랜드 관리자 센터). 할 일이 있으면 많은 순으로 3개까지 바로가기.
 * @param name 로그인한 사람  @param jobs [{ label, count, to }] 지금 처리할 일  @param trend { name, unit, days: [{ date, value }] } 아래에 깔 물결  @param cards 안에 넣는 오늘 숫자 카드들
 */
export default function Hello({ name, jobs, trend, cards }) {
  const now = new Date()
  const left = jobs.filter((j) => j.count > 0).toSorted((a, b) => b.count - a.count)
  const total = left.reduce((a, j) => a + j.count, 0)
  const art = useRef(null)
  // 유리 상자 그림: 마우스 쪽으로 조각마다 다른 깊이만큼 움직임 (-1~1, 거리는 admin-theme.css의 --k)
  // 움직임은 CSS가 이어 주므로(transition) 자리는 0.1초마다만 알려 줌
  const told = useRef(0)
  usePointer(useCallback((x, y) => {
    if (performance.now() - told.current < 100) return
    told.current = performance.now()
    art.current.style.setProperty('--mx', ((x / window.innerWidth) * 2 - 1).toFixed(3))
    art.current.style.setProperty('--my', ((y / window.innerHeight) * 2 - 1).toFixed(3))
  }, []))
  return (
    <section className="box hl" aria-label="오늘 할 일">
      <div className="hl-t">
        <p>{now.getMonth() + 1}월 {now.getDate()}일 {'일월화수목금토'[now.getDay()]}요일</p>
        <h2>{name}님, 안녕하세요. <br />{total ? <>처리할 일이 <em><Count n={total} />건</em> 있습니다.</> : '밀린 일이 없습니다.'}</h2>
        {left.length > 0 && <div className="hl-l">{left.slice(0, 3).map((j) => <Link key={j.label} to={j.to}>{j.label}<b>{won(j.count)}</b></Link>)}</div>}
      </div>
      {/* 조각마다 따로 된 그림: 움직일 때 다시 그리지 않고 옮기기만 하게 */}
      <div className="hl-art" ref={art} aria-hidden="true">
        <Piece><defs>
          <Fill id="hl-w0" from="#fff" to="#F3EDE1" /><Fill id="hl-w1" from="#EFE8DA" to="#FBF9F4" p={0.35} /><Fill id="hl-w2" from="#E2D8C5" to="#F5F0E6" p={0.4} />
          <Fill id="hl-g0" from="#EBD6AA" to="#D1AE6C" o={0.95} /><Fill id="hl-g1" from="#C39F5D" to="#EBDCBC" o={0.85} p={0.35} /><Fill id="hl-g2" from="#AE8A48" to="#DDC799" o={0.85} p={0.35} />
        </defs><Cube x={92} y={92} a={62} h={52} /></Piece>
        <Piece><Cube x={268} y={98} a={58} h={46} /></Piece>
        <Piece><Cube x={180} y={118} a={46} h={30} gold /></Piece>
        <Piece>
          <path d="M112,56L180,92V104L112,68z" fill="url(#hl-w1)" /><path d="M248,56L180,92V104L248,68z" fill="url(#hl-w2)" />
          <path d="M180,20L248,56L180,92L112,56z" fill="url(#hl-w0)" stroke="#fff" strokeLinejoin="round" />
          <path d="M158,62v-12M176,68v-26M194,64v-18" transform="translate(4 0)" stroke="url(#hl-g1)" strokeWidth="9" strokeLinecap="round" />
        </Piece>
        <Piece><Cube x={312} y={52} a={20} h={16} gold /></Piece>
      </div>
      <div className="hl-n">{cards}</div>
      {trend?.days.length > 1 && <Wave {...trend} />}
    </section>
  )
}

/** 최근 30일 숫자에서 물결에 쓸 어제까지 14일 */
export const trendOf = (days, key, name, unit) => ({ name, unit, days: days.slice(-15, -1).map((d) => ({ date: d.date, value: d[key] })) })
