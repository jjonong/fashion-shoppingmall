import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { won } from '../api.js'
import { usePointer } from './Motion.jsx'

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

const Fill = ({ id, from, to, o = 1, p = 1 }) => <linearGradient id={id} x1="0" y1="0" x2="0" y2="1"><stop stopColor={from} stopOpacity={o} /><stop offset="1" stopColor={to} stopOpacity={p} /></linearGradient>

const RUN = 4200, REST = 1300 // 빛이 선을 한 번 지나는 시간, 끝에서 쉬는 시간 (ms)

/** 선 위 x 자리의 높이. 점 사이 곡선(가운데가 조절점)을 x로 풀어 빛이 늘 선 위에 있게 */
function heightAt(pts, x) {
  const i = Math.min(pts.length - 2, Math.max(0, pts.findIndex(([px]) => px > x) - 1))
  const [ax, ay] = pts[i], [bx, by] = pts[i + 1]
  const u = Math.min(1, Math.max(0, (x - ax) / (bx - ax)))
  let lo = 0, hi = 1
  for (let k = 0; k < 14; k++) { const t = (lo + hi) / 2; if (1.5 * t - 1.5 * t * t + t ** 3 < u) lo = t; else hi = t }
  return ay + (by - ay) * (3 * lo * lo - 2 * lo ** 3)
}

/** 물결 위를 흐르는 색과 빛: 선의 색이 왼쪽에서 오른쪽으로 흐르고, 빛 한 점이 꼬리를 끌며 지나가 어제 자리에서 퍼짐.
 *  값을 잘못 읽지 않게 선 모양은 움직이지 않음. 화면 밖이거나 '동작 줄이기'면 멈춤 */
function useFlow(box, pts, end) {
  const key = pts.join()
  useEffect(() => {
    const el = box.current
    if (matchMedia('(prefers-reduced-motion:reduce)').matches) return undefined
    const [flow, tail, glow, dot, ring] = ['#hl-flow', '#hl-tail', '#hl-glow', '.hl-dot', '.hl-ring'].map((q) => el.querySelector(q))
    let id = 0, w = el.clientWidth, h = el.clientHeight, start = null, arrived = false
    const tick = (now) => {
      id = requestAnimationFrame(tick)
      start ??= now + 900 // 선이 다 그려진 뒤 첫 빛
      flow.setAttribute('gradientTransform', `translate(${((now / 90) % 60).toFixed(2)} 0)`)
      const t = now - start
      if (t < 0) return
      const p = (t % (RUN + REST)) / RUN
      const x = Math.min(1, p) * end
      const fade = p < 1 ? Math.min(1, p * 8) : Math.max(0, 1 - (p - 1) * 6)
      tail.setAttribute('x1', x - 22); tail.setAttribute('x2', x + 0.01)
      glow.setAttribute('x1', x - 26); glow.setAttribute('x2', x + 10)
      for (const g of el.querySelectorAll('.hl-lit')) g.style.opacity = fade
      dot.style.transform = `translate(${(x / 100) * w}px,${(heightAt(pts, x) / 100) * h}px)`
      dot.style.opacity = fade
      if (p >= 1 && !arrived) { arrived = true; ring.animate([{ scale: 0.4, opacity: 0.7 }, { scale: 4.2, opacity: 0 }], { duration: 1100, easing: 'cubic-bezier(.22,1,.36,1)' }) }
      if (p < 1) arrived = false
    }
    const size = new ResizeObserver(() => { w = el.clientWidth; h = el.clientHeight })
    const io = new IntersectionObserver(([e]) => { cancelAnimationFrame(id); if (e.isIntersecting) id = requestAnimationFrame(tick) })
    size.observe(el); io.observe(el)
    return () => { cancelAnimationFrame(id); size.disconnect(); io.disconnect() }
  }, [key]) // eslint-disable-line react-hooks/exhaustive-deps
}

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
  useFlow(box, pts, end)
  return (
    <div className="hl-w">
      <p>최근 14일 {name} <b>{won(total)}{unit}</b></p>
      <div role="img" aria-label={`어제까지 14일 ${name} ${won(total)}${unit}`} ref={box} onPointerLeave={() => setAt(null)}>
        <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
          <defs>
            <Fill id="hl-wf" from="#C39F5D" to="#C39F5D" o={0.34} p={0.03} /><Fill id="hl-fade" from="#fff" to="#fff" p={0.05} />
            <mask id="hl-mask"><rect width="100" height="100" fill="url(#hl-fade)" /></mask>
            <linearGradient id="hl-flow" gradientUnits="userSpaceOnUse" x1="0" x2="60" y1="0" y2="0" spreadMethod="repeat"><stop stopColor="#C39F5D" /><stop offset=".3" stopColor="#8A682C" /><stop offset=".55" stopColor="#C39F5D" /><stop offset=".78" stopColor="#F0D59A" /><stop offset="1" stopColor="#C39F5D" /></linearGradient>
            <linearGradient id="hl-tail" gradientUnits="userSpaceOnUse" x1="-22" x2="0" y1="0" y2="0"><stop stopColor="#FFE9B8" stopOpacity="0" /><stop offset=".98" stopColor="#FFE9B8" /><stop offset="1" stopColor="#FFE9B8" stopOpacity="0" /></linearGradient>
            <linearGradient id="hl-glow" gradientUnits="userSpaceOnUse" x1="-36" x2="0" y1="0" y2="0"><stop stopColor="#DDB262" stopOpacity="0" /><stop offset=".72" stopColor="#DDB262" stopOpacity=".5" /><stop offset="1" stopColor="#DDB262" stopOpacity="0" /></linearGradient>
          </defs>
          <path d={line + 'V100H0Z'} fill="url(#hl-wf)" /><path d={line + 'V100H0Z'} fill="url(#hl-glow)" mask="url(#hl-mask)" className="hl-lit" />
          <path d={line} className="hl-line" /><path d={line} className="hl-line hl-tail hl-lit" />
        </svg>
        <span className="hl-end" style={spot} /><span className="hl-end hl-ring" style={spot} /><span className="hl-dot" />
        {days.map((d, i) => <i key={d.date} onPointerEnter={() => setAt(i)} />)}
        {at !== null && days[at] && <span className={'hl-tip' + (at < 2 ? ' hl-tl' : at > days.length - 3 ? ' hl-tr' : '')} style={{ left: px(at) + '%', top: py(days[at].value) + '%' }}><em>{day(days[at])} <b>{won(days[at].value)}{unit}</b></em></span>}
      </div>
    </div>
  )
}

/**
 * 대시보드 맨 위 인사 상자 (운영자 페이지·브랜드 관리자 센터). 할 일이 있으면 많은 순으로 3개까지 바로가기.
 * @param name 로그인한 사람  @param jobs [{ label, count, to }] 지금 처리할 일  @param trend { name, unit, days: [{ date, value }] } 아래에 깔 물결
 */
export default function Hello({ name, jobs, trend }) {
  const now = new Date()
  const left = jobs.filter((j) => j.count > 0).toSorted((a, b) => b.count - a.count)
  const total = left.reduce((a, j) => a + j.count, 0)
  const art = useRef(null)
  // 유리 상자 그림: 마우스 쪽으로 조각마다 다른 깊이만큼 움직임 (-1~1, 거리는 admin-theme.css의 --k)
  usePointer(useCallback((x, y) => {
    art.current.style.setProperty('--mx', ((x / window.innerWidth) * 2 - 1).toFixed(3))
    art.current.style.setProperty('--my', ((y / window.innerHeight) * 2 - 1).toFixed(3))
  }, []))
  return (
    <section className="box hl" aria-label="오늘 할 일">
      <div className="hl-t">
        <p>{now.getMonth() + 1}월 {now.getDate()}일 {'일월화수목금토'[now.getDay()]}요일</p>
        <h2>{name}님, 안녕하세요.<br />{total ? <>처리할 일이 <em>{won(total)}건</em> 있습니다.</> : '밀린 일이 없습니다.'}</h2>
        {left.length > 0 && <div className="hl-l">{left.slice(0, 3).map((j) => <Link key={j.label} to={j.to}>{j.label}<b>{won(j.count)}</b></Link>)}</div>}
      </div>
      <svg className="hl-art" ref={art} viewBox="0 0 360 190" aria-hidden="true">
        <defs>
          <Fill id="hl-w0" from="#fff" to="#F3EDE1" /><Fill id="hl-w1" from="#EFE8DA" to="#FBF9F4" p={0.35} /><Fill id="hl-w2" from="#E2D8C5" to="#F5F0E6" p={0.4} />
          <Fill id="hl-g0" from="#EBD6AA" to="#D1AE6C" o={0.95} /><Fill id="hl-g1" from="#C39F5D" to="#EBDCBC" o={0.85} p={0.35} /><Fill id="hl-g2" from="#AE8A48" to="#DDC799" o={0.85} p={0.35} />
        </defs>
        <Cube x={92} y={92} a={62} h={52} />
        <Cube x={268} y={98} a={58} h={46} />
        <Cube x={180} y={118} a={46} h={30} gold />
        <g>
          <path d="M112,56L180,92V104L112,68z" fill="url(#hl-w1)" /><path d="M248,56L180,92V104L248,68z" fill="url(#hl-w2)" />
          <path d="M180,20L248,56L180,92L112,56z" fill="url(#hl-w0)" stroke="#fff" strokeLinejoin="round" />
          <path d="M158,62v-12M176,68v-26M194,64v-18" transform="translate(4 0)" stroke="url(#hl-g1)" strokeWidth="9" strokeLinecap="round" />
        </g>
        <Cube x={312} y={52} a={20} h={16} gold />
      </svg>
      {trend?.days.length > 1 && <Wave {...trend} />}
    </section>
  )
}

/** 최근 30일 숫자에서 물결에 쓸 어제까지 14일 */
export const trendOf = (days, key, name, unit) => ({ name, unit, days: days.slice(-15, -1).map((d) => ({ date: d.date, value: d[key] })) })
