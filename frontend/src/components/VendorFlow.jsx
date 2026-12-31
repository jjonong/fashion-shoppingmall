import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { won } from '../api.js'
import Info from './Info.jsx'
import { man, sum } from './Treemap.jsx'
import { useStart } from './Motion.jsx'
import { chartFrames } from './chartFrames.js'

const SIDE = 200 // 양쪽 이름 자리
const SIDE_S = 96 // 폰에서 양쪽 이름 자리 (이름과 금액을 두 줄로)
const HIDE = 'desk-flow-hide' // 이 브라우저에서 숨긴 입점사
const RING = 3.5 // 테두리와 안쪽 점 사이 (사용자 요청: 넓게 미입력 시 투박해 보여서 바짝 붙임)
const EDGE = 20 // 캔버스를 그림보다 사방으로 넓히는 만큼: 맨 위·아래 원에서 퍼지는 고리가 잘리지 않게 (desk-motion.css의 canvas inset과 같은 값)
const STAGE = 1700 // 빛이 한 단계를 지나는 시간
const TAIL = 0.3 // 꼬리 길이 (선 길이의 비율)
const HOT = { gold: '165 104 15', grey: '134 124 106', red: '190 66 50' }

/** 회사 표시를 뺀 짧은 이름 */
const brief = (name) => name.replace(/\s*(주식회사|\(주\))\s*/, '')
/** 입점사별 합계, 많이 판 순 */
const sellersOf = (rows) => Object.entries(Object.groupBy(rows, (r) => r.sellerName)).map(([name, list]) => ({ name, amount: sum(list) })).sort((a, b) => b.amount - a.amount)

/** 주문 줄 → 지점과 선. short(폰)면 주문 상태 단계를 빼고 세 단계로 */
function graph(rows, short) {
  const nodes = [...sellersOf(rows).map((s, i) => ({ id: 's:' + s.name, col: 0, name: brief(s.name), tone: i ? 'grey' : 'gold' })), { id: 'all', col: 1, name: '전체 판매', tone: 'gold' },
    { id: 'ok', col: 2, name: '구매 확정', tone: 'gold' }, { id: 'go', col: 2, name: '진행 중', tone: 'grey' }, { id: 'back', col: 2, name: '취소 · 반품', tone: 'red' },
    ...[['pay', '입점사 몫', 'gold'], ['fee', '쇼핑몰 수수료', 'gold'], ['own', '자체 브랜드 매출', 'gold'], ['done', '배송 완료', 'grey'], ['ship', '배송 전 · 배송중', 'grey'], ['gone', '환불', 'red']].map(([id, name, tone]) => ({ id, col: short ? 2 : 3, name, tone }))]
  const amounts = new Map()
  const flow = (path, v) => v > 0 && path.slice(1).forEach((b, i) => { const k = path[i] + '>' + b; amounts.set(k, (amounts.get(k) || 0) + v) })
  for (const r of rows) {
    const from = ['s:' + r.sellerName, 'all']
    const to = (state, end, v) => flow([...from, ...(short ? [] : [state]), end], v)
    if (r.status === 'CONFIRMED') { if (r.own) to('ok', 'own', r.amount); else { to('ok', 'pay', r.amount - r.fee); to('ok', 'fee', r.fee) } }
    else if (r.status === 'CANCELLED' || r.status === 'RETURNED') to('back', 'gone', r.amount)
    else to('go', r.status === 'DELIVERED' ? 'done' : 'ship', r.amount)
  }
  const links = [...amounts].map(([k, amount]) => { const i = k.lastIndexOf('>'); return { a: k.slice(0, i), b: k.slice(i + 1), amount } })
  for (const n of nodes) n.amount = Math.max(sum(links.filter((l) => l.a === n.id)), sum(links.filter((l) => l.b === n.id)))
  return { nodes: nodes.filter((n) => n.amount > 0), links }
}

/** 자리 잡기. 원의 넓이와 선의 굵기가 금액에 비례. 선은 원의 가장자리에서 시작해 가장자리에서 끝남 */
function place(rows, w, h) {
  const short = w < 720
  const { nodes, links } = graph(rows, short)
  const last = short ? 2 : 3
  const total = nodes.find((n) => n.id === 'all').amount
  // 가장 큰 원의 반지름: 양 끝 단계의 원이 위아래로 닿지 않는 만큼까지
  const big = Math.min(short ? 24 : 40, h * 0.108, ...[0, last].map((c) => { const col = nodes.filter((n) => n.col === c); return col.length < 2 ? 99 : ((h - 50) / (col.length - 1)) * 0.46 / Math.sqrt(Math.max(...col.map((n) => n.amount)) / total) }))
  for (const n of nodes) n.r = Math.max(5.5, Math.sqrt(n.amount / total) * big)
  const left = short ? SIDE_S : SIDE, right = w - left
  const xs = short ? [left, w / 2, right] : [left, left + (right - left) * 0.33, left + (right - left) * 0.655, right]
  const STATE = { ok: 0.17, go: 0.52, back: 0.82 } // 이름을 원 아래에 적는 가운데 단계
  for (let c = 0; c <= last; c++) {
    const col = nodes.filter((n) => n.col === c), pad = Math.max(20, ...col.map((n) => n.r + 4))
    col.forEach((n, i) => { n.x = xs[c]; n.y = n.id === 'all' ? h / 2 - (short ? 0 : 14) : n.id in STATE ? h * STATE[n.id] : col.length > 1 ? pad + ((h - pad * 2) * i) / (col.length - 1) : h / 2 - (short ? 0 : 14) })
  }
  const at = new Map(nodes.map((n) => [n.id, n]))
  for (const l of links) {
    l.from = at.get(l.a); l.to = at.get(l.b); l.key = l.a + '>' + l.b
    l.w = 1.5 + (l.amount / total) * (short ? 5 : 8)
    const x0 = l.from.x + l.from.r, x1 = l.to.x - l.to.r, y0 = l.from.y, y1 = l.to.y, m = (x0 + x1) / 2
    l.d = `M${x0},${y0}C${m},${y0} ${m},${y1} ${x1},${y1}`
    l.pts = even(x0, y0, x1, y1)
  }
  return { nodes, links, total, short, last }
}

/** 곡선 위의 점 61개를 같은 간격으로 (빛이 늘 같은 빠르기로 가게) */
function even(x0, y0, x1, y1) {
  const raw = Array.from({ length: 201 }, (_, i) => { const t = i / 200; return [x0 + (x1 - x0) * (1.5 * t - 1.5 * t * t + t ** 3), y0 + (y1 - y0) * (3 * t * t - 2 * t ** 3)] })
  const len = [0]
  for (let i = 1; i < raw.length; i++) len.push(len[i - 1] + Math.hypot(raw[i][0] - raw[i - 1][0], raw[i][1] - raw[i - 1][1]))
  let k = 0
  return Array.from({ length: 61 }, (_, i) => { const want = (len[200] * i) / 60; while (k < 199 && len[k + 1] < want) k++; const u = (want - len[k]) / (len[k + 1] - len[k] || 1); return [raw[k][0] + (raw[k + 1][0] - raw[k][0]) * u, raw[k][1] + (raw[k + 1][1] - raw[k][1]) * u] })
}
const on = (pts, u) => { const p = Math.max(0, Math.min(1, u)) * 60, i = Math.min(59, Math.floor(p)), k = p - i; return [pts[i][0] + (pts[i + 1][0] - pts[i][0]) * k, pts[i][1] + (pts[i + 1][1] - pts[i][1]) * k] }

/** 선을 따라 흐르는 빛: 작은 점이 앞장서고 꼬리가 옅게 따라감. 한 단계가 끝나면 다음 단계가 이어받고, 닿은 원에는 옅은 고리가 퍼짐.
 *  캔버스 하나에 그리고 화면에 보일 때만 움직임. '동작 줄이기'면 없음 */
function useStream(ref, plan, size, here) {
  const key = plan && plan.links.map((l) => l.d).join()
  const past = useRef(0) // 지금까지 흐른 시간: 화면을 벗어났다 돌아와도 처음부터가 아니라 이어서 흐름
  useEffect(() => {
    const cv = ref.current
    if (!here || !cv || !plan || matchMedia('(prefers-reduced-motion:reduce)').matches) return undefined
    const k = Math.min(2, devicePixelRatio || 1), g = cv.getContext('2d')
    cv.width = (size.w + EDGE * 2) * k; cv.height = (size.h + EDGE * 2) * k
    g.setTransform(k, 0, 0, k, EDGE * k, EDGE * k)
    const lap = STAGE * plan.last + 500
    const begin = 900
    const base = past.current
    const draw = (ms) => {
      const now = past.current = base + ms
      if (now < begin) return
      const t = (now - begin) % lap, first = now - begin < lap
      g.clearRect(-EDGE, -EDGE, size.w + EDGE * 2, size.h + EDGE * 2)
      for (const l of plan.links) {
        // 첫 바퀴가 아니면 앞 바퀴의 남은 꼬리도 이어서 그림
        for (const u of first ? [t / STAGE - l.from.col] : [t / STAGE - l.from.col, (t + lap) / STAGE - l.from.col]) {
          if (u <= 0 || u >= 1 + TAIL) continue
          g.lineWidth = l.w
          let p = on(l.pts, u - TAIL)
          for (let i = 1; i <= 26; i++) {
            const q = on(l.pts, u - TAIL + (TAIL * i) / 26)
            if (q[0] - p[0] > 0.01) { g.strokeStyle = `rgb(${HOT[l.to.tone]}/${(0.75 * (i / 26) ** 2).toFixed(3)})`; g.beginPath(); g.moveTo(p[0] - 0.4, p[1]); g.lineTo(q[0], q[1]); g.stroke() }
            p = q
          }
          if (u < 1) {
            const [x, y] = on(l.pts, u), r = l.w / 2 + 2.4
            g.fillStyle = `rgb(${HOT[l.to.tone]}/.18)`; g.beginPath(); g.arc(x, y, r + 3.5, 0, 7); g.fill()
            g.fillStyle = `rgb(${HOT[l.to.tone]})`; g.beginPath(); g.arc(x, y, r, 0, 7); g.fill()
          }
        }
      }
      for (const n of plan.nodes) {
        if (!n.col) continue
        const v = ((t - n.col * STAGE + lap) % lap) / 900
        if (v >= 1 || (first && t < n.col * STAGE)) continue
        g.strokeStyle = `rgb(${HOT[n.tone]}/${(0.4 * (1 - v)).toFixed(3)})`; g.lineWidth = 1.5
        g.beginPath(); g.arc(n.x, n.y, n.r + 1 + 9 * (1 - (1 - v) ** 3), 0, 7); g.stroke()
      }
    }
    const stop = chartFrames(draw, 30)
    return () => { stop(); g.clearRect(-EDGE, -EDGE, size.w + EDGE * 2, size.h + EDGE * 2) }
  }, [key, here]) // eslint-disable-line react-hooks/exhaustive-deps
}

/** 보일 입점사 선택: 누르면 목록이 열리고 바깥을 누르거나 Esc로 닫힘 */
function Picker({ sellers, hide, onChange }) {
  const [open, setOpen] = useState(false)
  const el = useRef(null)
  useEffect(() => {
    if (!open) return undefined
    const out = (e) => { if (!el.current.contains(e.target)) setOpen(false) }
    const esc = (e) => { if (e.key === 'Escape') { setOpen(false); el.current.querySelector('button').focus() } }
    document.addEventListener('pointerdown', out)
    document.addEventListener('keydown', esc)
    return () => { document.removeEventListener('pointerdown', out); document.removeEventListener('keydown', esc) }
  }, [open])
  const shown = sellers.filter((s) => !hide.includes(s.name)).length
  const all = shown === sellers.length
  return (
    <div className="vf-pick" ref={el}>
      <button type="button" aria-expanded={open} onClick={() => setOpen(!open)}>입점사 <b>{all ? '전체' : `${shown}/${sellers.length}곳`}</b><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 9l6 6 6-6" /></svg></button>
      {open && (
        <div role="group" aria-label="보일 입점사">
          <label className="vf-every"><input type="checkbox" checked={all} ref={(i) => { if (i) i.indeterminate = shown > 0 && !all }} onChange={() => onChange(all ? sellers.map((s) => s.name) : [])} /><span>전체 선택</span></label>
          {sellers.map((s) => <label key={s.name}><input type="checkbox" checked={!hide.includes(s.name)} onChange={() => onChange(hide.includes(s.name) ? hide.filter((n) => n !== s.name) : [...hide, s.name])} /><span>{brief(s.name)}</span><small>{man(s.amount)}</small></label>)}
        </div>
      )}
    </div>
  )
}

/**
 * 입점사별 흐름 (운영자 대시보드): 입점사 → 전체 → 주문 상태 → 나눠지는 곳. 원이 크고 선이 굵을수록 큰 금액.
 * 점과 선으로 그리고 빛이 선을 따라 흐름 (사용자가 띠 그림 대신 고름. 띠 안에 무늬·모래를 흘리면 부담스러움). 올린 선이나 원만 달라지고 말풍선이 커서를 따라다님.
 * 입점사는 모두 보이고, 고르면 고른 곳만으로 다시 계산 (숨긴 곳은 이 브라우저에 기억. 새 입점사는 보임).
 * @param rows [{ sellerName, own, status, amount, fee }]
 */
export default function VendorFlow({ rows: every }) {
  const [hide, setHide] = useState(() => { try { return JSON.parse(localStorage.getItem(HIDE)) || [] } catch { return [] } })
  const pick = (names) => { setHide(names); setTip(null); try { localStorage.setItem(HIDE, JSON.stringify(names)) } catch { /* 저장 못 해도 이번에는 적용됨 */ } }
  const sellers = useMemo(() => sellersOf(every), [every])
  const rows = useMemo(() => every.filter((r) => !hide.includes(r.sellerName)), [every, hide])
  const root = useRef(null)
  const el = useRef(null)
  const canvas = useRef(null)
  const bubble = useRef(null)
  const mouse = useRef([0, 0])
  const [size, setSize] = useState(null)
  const [tip, setTip] = useState(null) // 올린 선이나 원의 key
  const [here, setHere] = useState(false)
  const empty = rows.length === 0
  const seen = useStart(root)
  useEffect(() => {
    if (empty) return undefined
    const ro = new ResizeObserver(() => setSize({ w: el.current.clientWidth, h: el.current.clientHeight }))
    ro.observe(el.current)
    const io = new IntersectionObserver(([e]) => setHere(e.isIntersecting))
    io.observe(el.current.parentElement) // 펼치기 전에는 그림이 가려져 있어(clip-path) 그림 자체로는 보이는지 알 수 없음
    return () => { ro.disconnect(); io.disconnect() }
  }, [empty])
  // 말풍선이 바뀔 때마다 각 곡선의 길이와 경로를 다시 계산하지 않는다.
  const plan = useMemo(() => size?.w && rows.length ? place(rows, size.w, size.h) : null, [rows, size])
  useStream(canvas, plan, size, here)
  const follow = () => {
    const b = bubble.current
    if (!b) return
    const [x, y] = mouse.current, w = b.offsetWidth, h = b.offsetHeight, wide = el.current.clientWidth
    b.style.transform = `translate(${Math.max(0, Math.min(wide - w, x + 16 + w <= wide ? x + 16 : x - 16 - w))}px,${y - h - 12 < 0 ? y + 22 : y - h - 12}px)`
  }
  useLayoutEffect(follow, [tip])
  const move = (e) => { const r = el.current.getBoundingClientRect(); mouse.current = [e.clientX - r.left, e.clientY - r.top]; follow() }
  const over = (key) => ({ onPointerEnter: (e) => { move(e); setTip(key) }, onPointerLeave: () => setTip(null) })
  /** 이름 자리: 양 끝은 원 바깥쪽 옆, 가운데는 원 아래 (폰의 가운데 원은 안에 '전체'만) */
  const label = (n) => {
    if (n.id === 'all' && plan.short) return { left: n.x, top: n.y, translate: '-50% -50%' }
    if (n.col > 0 && n.col < plan.last) return { left: n.x, top: n.y + n.r + 7, translate: '-50% 0' }
    return { [n.col ? 'left' : 'right']: (n.col ? n.x : size.w - n.x) + n.r + (plan.short ? 7 : 13), top: n.y, translate: '0 -50%' }
  }
  const line = plan?.links.find((l) => l.key === tip), spot = plan?.nodes.find((n) => n.id === tip)
  return (
    <section className="box vf" ref={root}>
      <h3>입점사별 흐름 <small>최근 30일 {won(sum(rows))}원</small><Info>원의 크기와 선의 굵기는 할인 전 판매 금액에 비례합니다. 입점사 배분액과 수수료는 수수료율에 따른 예상 금액이며 쿠폰, 부가세, 배송비를 반영한 실제 정산액과 다릅니다.</Info>{every.length > 0 && <Picker sellers={sellers} hide={hide} onChange={pick} />}</h3>
      {empty ? <p className="sub">{every.length ? '표시할 입점사를 선택해 주십시오.' : '최근 30일 동안 팔린 상품이 없습니다.'}</p> : (
        <div className={'vf-map' + (seen ? ' vf-seen' : '')} style={{ '--rows': new Set(rows.map((r) => r.sellerName)).size }} ref={el} onPointerMove={move} onPointerLeave={() => setTip(null)}>
          {plan && <>
            <svg aria-hidden="true" width={size.w} height={size.h}>
              {plan.links.map((l) => <g key={l.key} className={'vf-line vf-' + l.to.tone} {...over(l.key)}><path d={l.d} strokeWidth={l.w} /><path className="vf-hit" d={l.d} /></g>)}
            </svg>
            <canvas ref={canvas} aria-hidden="true" />
            <svg aria-hidden="true" className="vf-spots" width={size.w} height={size.h}>
              {plan.nodes.map((n) => (
                <g key={n.id} className={'vf-spot vf-' + n.tone} {...over(n.id)}>
                  <circle className="vf-wave" cx={n.x} cy={n.y} r={n.r} />
                  <circle className="vf-ring" cx={n.x} cy={n.y} r={n.r - 0.75} />
                  <circle className="vf-core" cx={n.x} cy={n.y} r={n.r - RING} />
                  <circle className="vf-hit" cx={n.x} cy={n.y} r={Math.max(14, n.r + 3)} />
                </g>
              ))}
            </svg>
            <ul>{plan.nodes.map((n) => <li key={n.id} style={label(n)} className={`vf-${n.tone}` + (n.id === 'all' ? (plan.short ? ' vf-in' : ' vf-all') : plan.short ? ' vf-two' : n.col === 2 && !plan.short ? ' vf-mid' : '')}><span>{n.id === 'all' && plan.short ? '전체' : n.name}</span><b>{man(n.amount)}</b></li>)}</ul>
            {(line || spot) && <p className="dc-tip tm-tip" aria-hidden="true" ref={bubble}>{line && <span className="tm-tag">{line.from.name}</span>}<b>{line ? line.to.name : spot.name}</b>{won((line || spot).amount)}원 <small>{(((line || spot).amount / plan.total) * 100).toFixed(1)}%</small></p>}
          </>}
        </div>
      )}
    </section>
  )
}
