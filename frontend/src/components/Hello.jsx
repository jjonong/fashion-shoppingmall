import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { won } from '../api.js'
import { Count } from './Motion.jsx'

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

/** 할 일 버튼에 적을 말 */
const act = (label) => (/미답변/.test(label) ? '답변하기' : /지급/.test(label) ? '지급하기' : /검수/.test(label) ? '검수하기' : /주문|출고/.test(label) ? '준비하기' : /요청/.test(label) ? '처리하기' : '확인하기')

/**
 * 대시보드 맨 위 인사 상자 (운영자 페이지·브랜드 관리자 센터). 할 일이 있으면 많은 순으로 3개까지 버튼으로, 가장 많이 밀린 것은 붉게 채움.
 * @param name 로그인한 사람  @param jobs [{ label, count, to }] 지금 처리 대기 업무  @param trend { name, unit, days: [{ date, value }] } 아래에 깔 물결  @param cards 오늘 숫자들  @param goal 오른쪽에 놓는 매출 목표 (볼 수 있을 때만)
 */
export default function Hello({ name, jobs, trend, cards, goal }) {
  const now = new Date()
  const left = jobs.filter((j) => j.count > 0).toSorted((a, b) => b.count - a.count)
  const total = left.reduce((a, j) => a + j.count, 0)
  return (
    <section className="box hl" aria-label="오늘의 업무">
      <div className="hl-t">
        <h2><b>{name}</b>님, 안녕하십니까.</h2>
        <p>{now.getMonth() + 1}월 {now.getDate()}일 {'일월화수목금토'[now.getDay()]}요일 · {total ? <>처리 대기 업무가 <em><Count n={total} />건</em> 있습니다.</> : '처리 대기 중인 업무가 없습니다.'}</p>
        {left.length > 0 && <div className="hl-l">{left.slice(0, 3).map((j) => <Link key={j.label} to={j.to}><b>{won(j.count)}<small>건</small></b><span>{j.label}<em>{act(j.label)}</em></span><i aria-hidden="true"><svg viewBox="0 0 24 24"><path d="M5 12h14M13 6l6 6-6 6" /></svg></i></Link>)}</div>}
      </div>
      <div className="hl-n">{cards}</div>
      {goal}
      {trend?.days.length > 1 && <Wave {...trend} />}
    </section>
  )
}

/** 최근 30일 숫자에서 물결에 쓸 어제까지 14일 */
export const trendOf = (days, key, name, unit) => ({ name, unit, days: days.slice(-15, -1).map((d) => ({ date: d.date, value: d[key] })) })
