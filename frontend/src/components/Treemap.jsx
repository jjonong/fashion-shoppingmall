import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { won } from '../api.js'
import { Count } from './Motion.jsx'

const GAP = 4
const HEAD = 38 // 묶음 제목 줄
const SPLIT = 28 // 묶음 사이: 색이 아니라 넓은 틈으로 구분
/** 칸 크기에 맞는 글자 단계: l(아주 큼) m(보통) s(작음) x(이름만), 이름도 안 들어가면 null */
const fit = ({ w, h, item }) => {
  const need = room(item.name)
  if (w >= 200 && h >= 150) return 'l'
  if (w >= Math.max(104, need * 1.17 + 12) && h >= 92) return 'm'
  if (w >= Math.max(52, need) && h >= 50) return 's'
  return w >= need && h >= 24 ? 'x' : null
}
const room = (name) => [...name].reduce((a, ch) => a + (ch === '·' ? 4 : 11), 12) // 이름이 들어가는 칸 너비 (12px 글자 + 좌우 여백)
export const sum = (list) => list.reduce((a, c) => a + c.amount, 0)

/** 금액만큼의 넓이로 자리를 나눔 (squarify: 되도록 정사각형에 가깝게). list는 금액이 큰 순 → [{ item, x, y, w, h }] */
function squarify(list, x, y, w, h) {
  const out = []
  let rest = [...list], left = sum(list)
  while (rest.length && w > 0 && h > 0) {
    const side = Math.min(w, h), unit = (w * h) / left
    const worst = (row) => { const s = sum(row) * unit; return Math.max(...row.map((c) => { const a = c.amount * unit; return Math.max((side * side * a) / (s * s), (s * s) / (side * side * a)) })) }
    let n = 1
    while (n < rest.length && worst(rest.slice(0, n + 1)) <= worst(rest.slice(0, n))) n++
    const row = rest.slice(0, n), total = sum(row), thick = (total * unit) / side
    let at = 0
    for (const item of row) {
      const len = (item.amount / total) * side
      out.push(w >= h ? { item, x, y: y + at, w: thick, h: len } : { item, x: x + at, y, w: len, h: thick })
      at += len
    }
    if (w >= h) { x += thick; w -= thick } else { y += thick; h -= thick }
    rest = rest.slice(n)
    left -= total
  }
  return out
}

/** 증감: 오르면 진한 금색, 내리면 붉은색 */
const Note = ({ children }) => children && <span className={children.startsWith('▼') ? 'tm-dn' : 'tm-up'}>{children}</span>
/** 큰 금액은 만원으로 */
export const man = (n) => (n >= 10000 ? won(Math.round(n / 10000)) + '만원' : won(n) + '원')

/**
 * 트리맵: 넓을수록 많이 팔림. 따뜻한 회색 칸에 검은 글자이고, 묶음마다 1위 칸(tm-top)만 금색 (사용자가 시안 4가지 가운데 고름).
 * 화면에 들어오면 큰 칸부터 피어나고, 보이는 동안 가끔 빛이 훑고 지나감. 올리면 그 칸만 어두워지고(사용자 요청: 확대하거나 다른 칸을 바꾸지 않음) 말풍선이 커서를 따라다님.
 * @param groups [{ name, list: [{ name, quantity, amount, note?: 증감, sub?: 아주 큰 칸에 보일 설명 }] }], 묶음도 칸도 금액 큰 순
 * @param onPick 묶음이나 칸을 누르면 (묶음 이름)
 */
export default function Treemap({ groups: given, onPick }) {
  const el = useRef(null)
  const bubble = useRef(null)
  const sweep = useRef(null)
  const mouse = useRef([0, 0])
  const [size, setSize] = useState(null)
  const [at, setAt] = useState(null) // 올린 칸 key
  const [seen, setSeen] = useState(false) // 한 번이라도 보였는지
  const [here, setHere] = useState(false) // 지금 보이는지: 화면 밖에서는 빛을 쉼
  useEffect(() => {
    const ro = new ResizeObserver(() => el.current && setSize({ w: el.current.clientWidth, h: el.current.clientHeight }))
    ro.observe(el.current)
    const io = new IntersectionObserver(([e]) => { setHere(e.isIntersecting); if (e.isIntersecting) setSeen(true) }, { threshold: 0.25 })
    io.observe(el.current)
    return () => { ro.disconnect(); io.disconnect() }
  }, [])
  // 빛: 10초마다 한 번 지나가고 그 사이에는 완전히 멈춤 (CSS 반복 재생은 쉬는 동안에도 화면을 계속 다시 그려서 쓰지 않음)
  useEffect(() => {
    if (!here || matchMedia('(prefers-reduced-motion:reduce)').matches) return undefined
    const go = () => sweep.current.animate([{ opacity: 1, transform: 'translateX(-120%) skewX(-12deg)' }, { opacity: 1, transform: 'translateX(280%) skewX(-12deg)' }], { duration: 2600, easing: 'ease-in-out' })
    const first = setTimeout(go, 2000)
    const id = setInterval(go, 10000)
    return () => { clearTimeout(first); clearInterval(id) }
  }, [here])
  /** 말풍선을 커서 오른쪽 위에. 오른쪽이 모자라면 왼쪽, 위가 모자라면 아래 */
  const follow = () => {
    const b = bubble.current
    if (!b) return
    const [x, y] = mouse.current, w = b.offsetWidth, h = b.offsetHeight, wide = el.current.clientWidth
    const left = x + 16 + w <= wide ? x + 16 : x - 16 - w
    b.style.transform = `translate(${Math.max(0, Math.min(wide - w, left))}px,${y - h - 12 < 0 ? y + 22 : y - h - 12}px)`
  }
  useLayoutEffect(follow, [at])
  const move = (e) => { const r = el.current.getBoundingClientRect(); mouse.current = [e.clientX - r.left, e.clientY - r.top]; follow() }
  const groups = given.map((g) => ({ ...g, amount: sum(g.list) }))
  const total = sum(groups)
  const max = Math.max(...groups.flatMap((g) => g.list.map((c) => c.amount)), 1)
  const tenth = (n) => Math.round((n / total) * 1000) // 0.1% 단위
  const show = (t) => (t < 100 ? (t / 10).toFixed(1) : Math.round(t / 10))
  const pct = (n) => show(tenth(n)) + '%'
  const boxes = size ? squarify(groups, 0, 0, size.w + SPLIT, size.h + SPLIT).map((g) => ({ ...g, w: g.w - SPLIT, h: g.h - SPLIT })) : []
  const cells = boxes.flatMap((g) => squarify(g.item.list, g.x, g.y + HEAD, g.w + GAP, g.h - HEAD + GAP).map((c) => ({ ...c, w: c.w - GAP, h: c.h - GAP, top: c.item === g.item.list[0], group: g.item.name, key: g.item.name + '/' + c.item.name })))
  const rank = [...cells].sort((a, b) => b.item.amount - a.item.amount).map((c) => c.key) // 큰 칸부터 피어남
  const tip = cells.find((c) => c.key === at)
  const pick = onPick && ((name) => () => onPick(name))
  return (
    <div className={'tm-map' + (seen ? ' tm-seen' : '') + (onPick ? ' tm-go' : '')} ref={el} onPointerMove={move} onPointerLeave={() => setAt(null)}>
      {boxes.map((g) => (
        <div key={g.item.name} className="tm-g" aria-hidden="true" onPointerEnter={() => setAt(null)} onClick={pick?.(g.item.name)} style={{ left: g.x, top: g.y, width: Math.max(0, g.w), height: Math.max(0, g.h) }}>
          <p><b>{g.item.name}</b>{g.w > 40 + room(g.item.name) * 1.4 && <strong>{pct(g.item.amount)}</strong>}{g.w > 260 && <small>{man(g.item.amount)}</small>}</p>
        </div>
      ))}
      <ul>{cells.map((c) => {
        const f = fit(c), r = c.item
        return (
          <li key={c.key} data-f={f} data-t={Math.max(1, Math.ceil(Math.sqrt(r.amount / max) * 4))} className={[c.top && 'tm-top', at === c.key && 'tm-at'].filter(Boolean).join(' ') || undefined} onPointerEnter={(e) => { move(e); setAt(c.key) }} onClick={pick?.(c.group)}
            style={{ left: c.x, top: c.y, width: Math.max(0, c.w), height: Math.max(0, c.h), '--d': `${Math.min(rank.indexOf(c.key) * 45, 1100)}ms` }}>
            <span className="mo-sr">{c.group} {r.name} {won(r.amount)}원, {won(r.quantity)}개, {pct(r.amount)}{r.note && `, ${r.note}`}</span>
            {f && <b aria-hidden="true">{r.name}</b>}
            {f === 'l' && r.sub && <small className="tm-sub" aria-hidden="true">{r.sub}</small>}
            {f && f !== 'x' && <em aria-hidden="true"><Count n={tenth(r.amount)} show={show} /><i>%</i></em>}
            {(f === 'l' || f === 'm') && <small aria-hidden="true"><span className="tm-won">{man(r.amount)}</span>{f === 'l' && <span>{won(r.quantity)}개</span>}{c.w > 150 && <Note>{r.note}</Note>}</small>}
          </li>
        )
      })}</ul>
      <div className="tm-light" aria-hidden="true"><i className="tm-sweep" ref={sweep} /></div>
      {tip && <p className="dc-tip tm-tip" aria-hidden="true" ref={bubble}><span className="tm-tag">{tip.group}</span><b>{tip.item.name}</b>{won(tip.item.amount)}원 <small>{won(tip.item.quantity)}개 · {pct(tip.item.amount)}</small><Note>{tip.item.note}</Note></p>}
    </div>
  )
}
