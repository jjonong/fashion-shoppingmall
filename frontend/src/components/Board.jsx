import { createContext, useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { usePointer } from './Motion.jsx'
import BoardPlan from './BoardPlan.jsx'

/** 상자 높이를 직접 정했으면 true: 그래프가 상자 높이에 맞춰 늘어남 (StatChart) */
export const BoxFit = createContext(null)

const COLS = 12
const GAP = 12 // board-dense.css의 상자 간격과 같게
const MIN_H = 120
const LIGHT = 180 // 마우스 빛의 반지름 (board.css .bd-glow b)
const CORNERS = [['tl', -1, -1], ['tr', 1, -1], ['bl', -1, 1], ['br', 1, 1]] // 이름, 가로·세로로 커지는 방향
const clamp = (n, a, b) => Math.min(b, Math.max(a, n))
const still = () => matchMedia('(prefers-reduced-motion:reduce)').matches
const wide = () => window.innerWidth > 1024

/** 저장한 배치를 지금 상자에 맞춤: 없어진 상자(권한이 바뀜)는 빼고, 새로 생긴 상자는 원래 앞 상자 뒤에 */
function arrange(items, saved) {
  const list = saved.filter((s) => items.some((i) => i.id === s.id)).map((s) => ({ ...s, w: Math.max(s.w, items.find((i) => i.id === s.id).min) }))
  items.forEach((item, n) => {
    if (!list.some((l) => l.id === item.id)) list.splice(n ? list.findIndex((l) => l.id === items[n - 1].id) + 1 : 0, 0, { id: item.id, w: item.w })
  })
  return list
}

function load(key) {
  try {
    const v = JSON.parse(localStorage.getItem(key))
    return Array.isArray(v) ? v.filter((s) => s && typeof s.id === 'string' && Number.isInteger(s.w) && s.w > 0 && s.w <= COLS && (s.h === undefined || Number.isFinite(s.h))) : []
  } catch { return [] }
}

// 용수철: [당기는 힘, 멈추는 힘]. 멈추는 힘이 약할수록 지나쳤다가 돌아옴. 손에 잡힌 것(hold·size)은 늦게 따라오면 렉처럼 느껴져 바짝 붙임(늦는 시간 = 멈추는 힘 ÷ 당기는 힘)
const SPRING = { settle: [260, 21], hold: [3200, 76], size: [2400, 68], scale: [420, 17] }
const newBody = () => ({ x: 0, y: 0, w: 0, s: 1, vx: 0, vy: 0, vw: 0, vs: 0 })

/** 한 값을 dt초만큼 용수철로 옮김 */
function pull(b, k, v, to, [stiff, damp], dt) {
  b[v] += ((to - b[k]) * stiff - b[v] * damp) * dt
  b[k] += b[v] * dt
}

/**
 * 상자를 끌어서 옮기고 크기를 바꾸는 대시보드 (운영자 페이지·브랜드 관리자 센터). 늘 움직일 수 있음:
 * 네 구석의 안쪽 면을 끌면 옮기고, 구석의 모서리 선을 끌면 크기가 바뀐다. 상자 안쪽은 원래대로 눌러짐.
 * 움직임은 용수철(라이브러리 없음)이라 옮기는 동안 다른 상자가 비켜나고, 놓으면 살짝 지나쳤다가 자리를 잡음.
 * 배치는 이 브라우저에 계정마다 저장(localStorage). 폭은 12칸 중 몇 칸, 높이는 정하지 않으면 내용만큼.
 * 1024 이하에서는 폭을 한 줄에 한두 개로 정리해 보여 주고 순서·높이만 바꿈.
 * [화면 구성](BoardPlan.jsx): 무엇을 볼지 고르고 도트 위의 타일을 옮기고 크기를 바꿔 한꺼번에 배치하는 팝업. 안 보는 상자는 배치에 off로 남아 자리를 기억함
 * @param live 오른쪽 위에 놓는 실시간 표시 (useLive.jsx). 배치를 바꿨으면 그 옆에 [기본 배치로]
 * @param name 저장 이름 (화면 + 계정)  @param items [{ id, title, w: 기본 칸 수, min: 가장 좁은 칸 수, el }]
 */
export default function Board({ title, name, items, live }) {
  const key = 'hmall-board-' + name
  const [saved, setSaved] = useState(() => load(key))
  const [act, setAct] = useState(null) // 지금 끄는 상자 { id, kind: 'move' | 'size' }
  const [said, setSaid] = useState('')
  const [plan, setPlan] = useState(null) // 화면 구성 팝업을 열 때 잰 상자마다 원래 높이
  const grid = useRef(null)
  const bodies = useRef(new Map()) // 상자마다 제자리에서 벗어난 거리·속도
  const spots = useRef(new Map()) // 상자마다 마지막으로 놓인 자리 (움직임 제외)
  const hand = useRef(null) // 끄는 동안의 손 위치
  const frame = useRef(0)
  // 마우스를 따라 변하는 테두리 색의 자리 (board.css). 상자를 끄는 동안은 쉼
  const rest = useRef(0)
  const rims = useRef(null) // 빛이 쓰는 상자 자리(문서 기준). 움직일 때마다 재면 끊겨서, 배치나 크기가 바뀔 때만 다시 잼
  usePointer(useCallback((x, y, scrolling) => {
    // 마우스·스크롤이 움직이는 동안 배경 금빛은 잠깐 멈춤 (화면 전체를 함께 다시 그려 끊기지 않게, admin-theme.css)
    const app = grid.current.closest('.ad-app')
    if (x === null) {
      clearTimeout(rest.current)
      app.classList.toggle('bg-rest', scrolling)
      for (const r of rims.current || []) {
        if (r.on) { r.on = false; r.el.classList.remove('on') }
      }
      return
    }
    const px = x + scrollX, py = y + scrollY // 변경 전에 한 번만 읽음 (바꾸고 읽기를 되풀이하면 그때마다 화면을 다시 계산함)
    if (!app.classList.contains('bg-rest')) app.classList.add('bg-rest')
    clearTimeout(rest.current)
    rest.current = setTimeout(() => app.classList.remove('bg-rest'), 500)
    if (!grid.current.matches(':hover') || grid.current.matches('.bd-on,[data-live]')) return
    if (!rims.current) {
      const g = grid.current.getBoundingClientRect()
      rims.current = [...grid.current.children].map((c) => ({ el: c.querySelector('.bd-glow'), x: g.left + scrollX + c.offsetLeft, y: g.top + scrollY + c.offsetTop, w: c.offsetWidth, h: c.offsetHeight }))
    }
    for (const r of rims.current) {
      const dx = px - r.x, dy = py - r.y
      // 테두리에서 가장 가까운 거리 (밖이면 음수). 상자 한가운데면 빛이 테두리에 닿지 않으니 끔
      const deep = Math.min(dx, r.w - dx, dy, r.h - dy)
      const near = deep > -LIGHT && deep < LIGHT
      if (near !== r.on) { r.on = near; r.el.classList.toggle('on', near) }
      if (near) r.el.firstChild.style.transform = `translate(${dx + 1}px,${dy + 1}px)`
    }
  }, []))
  const list = arrange(items, saved)
  // 태그 순서는 처음 그린 대로 두고 보이는 순서(order)만 바꿈: 태그를 옮기면 등장 효과가 다시 재생되고 상자 안 스크롤도 처음으로 돌아감
  const [first] = useState(() => list.map((l) => l.id))
  const nth = (id) => (first.includes(id) ? first.indexOf(id) : first.length)
  const now = useRef(list)
  now.current = list
  const of = (id) => items.find((i) => i.id === id)
  const box = (id) => [...grid.current.children].find((b) => b.dataset.id === id)
  const body = (id) => bodies.current.get(id) || bodies.current.set(id, newBody()).get(id)
  const place = (el) => ({ x: el.offsetLeft, y: el.offsetTop, w: el.offsetWidth, h: el.offsetHeight })

  const paint = (el, b, me) => {
    const tilt = me === 'move' ? clamp(b.vx * 0.0016, -3, 3) : 0
    const rest = !me && Math.abs(b.x) + Math.abs(b.y) < 0.3 && Math.abs(b.s - 1) < 0.0008
    el.style.transform = rest ? '' : `translate(${b.x.toFixed(2)}px,${b.y.toFixed(2)}px) rotate(${tilt.toFixed(2)}deg) scale(${b.s.toFixed(4)})`
    el.firstChild.style.width = Math.abs(b.w) < 0.3 && me !== 'size' ? '' : `calc(100% + ${b.w.toFixed(1)}px)`
  }

  /** 움직일 것이 남아 있는 동안만 도는 계산 */
  const run = useCallback(() => {
    if (frame.current || !grid.current) return
    let last = performance.now()
    grid.current.dataset.live = '' // 움직이는 동안만 상자를 따로 층으로 (board.css): 안 그러면 매 프레임 화면 전체를 다시 그려 끊김
    const tick = (t) => {
      frame.current = 0
      if (!grid.current) return
      let left = clamp((t - last) / 1000, 0.004, 0.05)
      last = t
      const g = hand.current
      let busy = !!g
      const steps = Math.ceil(left / 0.008)
      left /= steps
      // 자리를 모두 읽은 뒤에 한꺼번에 옮김: 읽고 쓰기를 섞으면 상자마다 화면 계산을 다시 함
      const moving = [...grid.current.children].filter((el) => bodies.current.has(el.dataset.id)).map((el) => [el, place(el)])
      for (const [el, spot] of moving) {
        const id = el.dataset.id
        const b = bodies.current.get(id)
        const me = g?.id === id ? g.kind : null
        let to = { x: 0, y: 0, w: 0 }
        if (me === 'move') to = { x: g.x - g.grabX - spot.x, y: g.y - g.grabY - spot.y, w: 0 }
        if (me === 'size') {
          const w = g.width - spot.w
          to = { w, x: (g.sx > 0 ? g.at.x : g.at.x + g.at.w - g.width) - spot.x, y: (g.sy > 0 ? g.at.y : g.at.y + g.at.h - spot.h) - spot.y }
        }
        if (still()) Object.assign(b, newBody(), to)
        else {
          for (let i = 0; i < steps; i++) {
            const s = me === 'move' ? SPRING.hold : me === 'size' ? SPRING.size : SPRING.settle
            pull(b, 'x', 'vx', to.x, s, left)
            pull(b, 'y', 'vy', to.y, s, left)
            pull(b, 'w', 'vw', to.w, s, left)
            pull(b, 's', 'vs', me === 'move' ? 1.03 : 1, SPRING.scale, left)
          }
        }
        const quiet = Math.abs(b.x) + Math.abs(b.y) + Math.abs(b.w) < 0.3 && Math.abs(b.vx) + Math.abs(b.vy) + Math.abs(b.vw) < 4 && Math.abs(b.s - 1) + Math.abs(b.vs) < 0.004
        if (!me && quiet) {
          bodies.current.delete(id)
          el.classList.remove('bd-fly')
          paint(el, newBody(), null)
        } else { busy = true; paint(el, b, me) }
      }
      if (busy) frame.current = requestAnimationFrame(tick)
      else delete grid.current.dataset.live
    }
    frame.current = requestAnimationFrame(tick)
  }, [])

  // 배치가 바뀌면 예전 자리에서 출발해 새 자리로
  useLayoutEffect(() => {
    let moved = false
    rims.current = null
    for (const el of grid.current.children) {
      const was = spots.current.get(el.dataset.id)
      const spot = place(el)
      spots.current.set(el.dataset.id, spot)
      if (!was || (was.x === spot.x && was.y === spot.y && was.w === spot.w)) continue
      const b = body(el.dataset.id)
      b.x += was.x - spot.x
      b.y += was.y - spot.y
      b.w += was.w - spot.w
      moved = true
      paint(el, b, hand.current?.id === el.dataset.id ? hand.current.kind : null)
    }
    if (moved) run()
  }, [saved, run])

  // 창 크기나 내용이 바뀌어 자리가 달라진 것은 움직임 없이 새 자리로 기억
  useEffect(() => {
    const ob = new ResizeObserver(() => { rims.current = null; if (!hand.current && grid.current) for (const el of grid.current.children) spots.current.set(el.dataset.id, place(el)) })
    ob.observe(grid.current)
    const app = grid.current.closest('.ad-app')
    return () => { ob.disconnect(); cancelAnimationFrame(frame.current); frame.current = 0; clearTimeout(rest.current); app?.classList.remove('bg-rest') }
  }, [])

  const keep = (next) => { try { localStorage.setItem(key, JSON.stringify(next)) } catch { /* 저장소를 못 쓰면 이번 화면에서만 */ } }
  const show = (next) => { now.current = next; setSaved(next) }
  const reorder = (id, to) => {
    const next = now.current.filter((l) => l.id !== id)
    next.splice(clamp(to, 0, next.length), 0, now.current.find((l) => l.id === id))
    return next
  }
  const patch = (id, p) => now.current.map((l) => (l.id === id ? { ...l, ...p } : l))

  /** 누르고 있는 동안 on(화면 좌표), 놓거나 취소하면 end(취소). 화면 끝에 닿으면 스크롤 */
  const track = (e, on, end) => {
    let p = { x: e.clientX, y: e.clientY }
    const go = (ev) => { if (ev.pointerId === e.pointerId) { p = { x: ev.clientX, y: ev.clientY }; on(p) } }
    const timer = setInterval(() => {
      const d = p.y < 90 ? -14 : p.y > window.innerHeight - 40 ? 14 : 0
      if (d) { window.scrollBy(0, d); on(p) }
    }, 16)
    const stop = (cancel) => {
      clearInterval(timer)
      window.removeEventListener('pointermove', go)
      window.removeEventListener('pointerup', up)
      window.removeEventListener('pointercancel', off)
      window.removeEventListener('keydown', esc)
      end(cancel)
    }
    const up = (ev) => { if (ev.pointerId === e.pointerId) stop(false) }
    const off = (ev) => { if (ev.pointerId === e.pointerId) stop(true) }
    const esc = (ev) => { if (ev.key === 'Escape') stop(true) }
    window.addEventListener('pointermove', go)
    window.addEventListener('pointerup', up)
    window.addEventListener('pointercancel', off)
    window.addEventListener('keydown', esc)
  }
  /** 화면 좌표 → 격자 안 좌표 */
  const inside = (p) => { const r = grid.current.getBoundingClientRect(); return { x: p.x - r.left, y: p.y - r.top } }

  const begin = (id, kind, sx, sy) => (e) => {
    if (e.button !== 0 || hand.current) return
    e.preventDefault()
    e.stopPropagation()
    const before = saved
    const el = box(id)
    const spot = place(el)
    const from = inside({ x: e.clientX, y: e.clientY })
    const b = body(id)
    const l = now.current.find((x) => x.id === id)
    setAct({ id, kind })
    if (kind === 'move') {
      hand.current = { id, kind, ...from, grabX: from.x - spot.x - b.x, grabY: from.y - spot.y - b.y }
      b.vs = 1.2
    } else hand.current = { id, kind, sx, sy, at: spot, width: spot.w }
    run()

    let turned = { at: from, time: 0 } // 마지막으로 자리를 바꾼 곳: 크기가 다른 상자끼리 왔다 갔다 하지 않게
    const onMove = (p) => {
      const q = inside(p)
      Object.assign(hand.current, q)
      const t = performance.now()
      if (t - turned.time < 140 || Math.hypot(q.x - turned.at.x, q.y - turned.at.y) < 14) return
      const mine = place(el)
      if (q.x > mine.x && q.x < mine.x + mine.w && q.y > mine.y && q.y < mine.y + mine.h) return
      let best = null
      for (const other of grid.current.children) {
        if (other === el) continue
        const r = place(other)
        const far = Math.hypot(Math.max(r.x - q.x, 0, q.x - r.x - r.w), Math.max(r.y - q.y, 0, q.y - r.y - r.h))
        if (!best || far < best.far) best = { far, r, id: other.dataset.id }
      }
      if (!best) return
      const { r } = best
      const line = r.w > grid.current.clientWidth * 0.7 // 한 줄을 다 쓰는 상자는 위·아래, 나머지는 왼쪽·오른쪽
      const after = line ? q.y > r.y + r.h / 2 : q.x > r.x + r.w / 2
      const rest = now.current.filter((x) => x.id !== id)
      const next = reorder(id, rest.findIndex((x) => x.id === best.id) + (after ? 1 : 0))
      if (next.every((x, i) => x.id === now.current[i].id)) return
      turned = { at: q, time: t }
      show(next)
    }
    const onSize = (p) => {
      const q = inside(p)
      const col = (grid.current.clientWidth + GAP) / COLS
      const least = of(id).min * col - GAP
      const most = grid.current.clientWidth
      const raw = spot.w + (q.x - from.x) * sx
      // 더 줄이거나 늘릴 수 없으면 고무줄처럼 조금만 따라옴
      if (wide()) hand.current.width = raw < least ? least - Math.sqrt(least - raw) * 3 : raw > most ? most + Math.sqrt(raw - most) * 2 : raw
      const w = wide() ? clamp(Math.round((raw + GAP) / col), of(id).min, COLS) : l.w
      const dy = (q.y - from.y) * sy
      const h = l.h !== undefined || Math.abs(dy) > 12 ? Math.max(MIN_H, Math.round(spot.h + dy)) : undefined
      const was = now.current.find((x) => x.id === id)
      if (was.w !== w || was.h !== h) show(patch(id, { w, h }))
    }
    track(e, kind === 'move' ? onMove : onSize, (cancel) => {
      hand.current = null
      setAct(null)
      const me = body(id)
      me.vs -= kind === 'move' ? 1.6 : 0.5 // 놓을 때 살짝 눌렸다가 돌아옴
      box(id)?.classList.add('bd-fly')
      const done = now.current.map((x) => (x.id === id && x.h ? { ...x, h: Math.round(x.h / 10) * 10 } : x))
      const changed = done.some((x, i) => x.id !== list[i]?.id || x.w !== list[i]?.w || x.h !== list[i]?.h)
      if (cancel) show(before)
      else if (changed) { show(done); keep(done); setSaid(`${of(id).title} 상자를 ${kind === 'move' ? '옮겼습니다' : '크기를 변경했습니다'}.`) }
      run()
    })
  }

  /** 상자에 초점을 두고 Alt + 방향키로 옮기고, Alt + Shift + 방향키로 크기를 바꿈 */
  const keys = (id) => (e) => {
    const d = { ArrowLeft: [-1, 0], ArrowUp: [0, -1], ArrowRight: [1, 0], ArrowDown: [0, 1] }[e.key]
    if (!d || !e.altKey || e.target !== e.currentTarget) return
    e.preventDefault()
    const l = list.find((x) => x.id === id)
    let next = null
    if (!e.shiftKey) {
      const seen = list.filter((x) => !x.off)
      const to = seen[seen.indexOf(l) + d[0] + d[1]] // 숨긴 상자는 건너뜀
      if (to) next = reorder(id, list.filter((x) => x !== l).indexOf(to) + (d[0] + d[1] > 0 ? 1 : 0))
    } else if (d[1]) next = patch(id, { h: Math.max(MIN_H, Math.round(box(id).offsetHeight / 10) * 10 + d[1] * 20) })
    else if (wide()) next = patch(id, { w: clamp(l.w + d[0], of(id).min, COLS) })
    if (!next) return
    show(next)
    keep(next)
    setSaid(`${of(id).title}: ${next.findIndex((x) => x.id === id) + 1}번째`)
  }
  const back = (id) => { const next = patch(id, { w: of(id).w, h: undefined }); show(next); keep(next) }
  const reset = () => {
    show([])
    try { localStorage.removeItem(key) } catch { /* 저장소를 못 쓰면 지울 것도 없음 */ }
    setSaid('기본 배치로 되돌렸습니다.')
  }

  const seen = list.filter((l) => !l.off)
  const changed = list.some((l, i) => l.id !== items[i].id || l.w !== items[i].w || l.h || l.off)
  // 높이를 정해 둔 상자는 잠깐 풀어서 원래 높이를 잼 (팝업에서 원래 높이 = 3칸)
  const open = () => setPlan(Object.fromEntries([...grid.current.children].map((el) => {
    const { height } = el.style
    el.style.height = ''
    el.classList.remove('bd-h')
    const tall = el.offsetHeight
    el.style.height = height
    if (height) el.classList.add('bd-h')
    return [el.dataset.id, tall]
  })))
  const done = (next) => {
    setPlan(null)
    if (next.every((l, i) => l.id === items[i].id && l.w === items[i].w && !l.h && !l.off)) return reset()
    show(next)
    keep(next)
    return setSaid('화면 구성을 저장했습니다.')
  }

  return (
    <>
      <h1 className="mo-sr">{title}</h1>
      <div className="bd-now">
        <button type="button" className="bd-reset" onClick={open} title="대시보드 표시 항목 및 배치 설정"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 4h7v9H4zM15 4h5v5h-5zM15 13h5v7h-5zM4 17h7v3H4z" /></svg><span>화면 구성</span></button>
        {changed && <button type="button" className="bd-reset" onClick={reset} title="상자 자리와 크기를 처음대로"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 5v5h5M4.6 10A8 8 0 1112 20a8 8 0 01-7.4-5" /></svg><span>기본 배치로</span></button>}
        {live}
      </div>
      <p className="bd-said" role="status">{said}</p>
      <div className={'bd' + (act ? ' bd-on' : '') + (seen[0] && seen[0].id !== items[0].id ? ' bd-gap' : '')} ref={grid}>
        {list.map((l, i) => ({ ...l, i })).filter((l) => !l.off).sort((a, b) => nth(a.id) - nth(b.id)).map(({ id, w, h, i }) => (
          <div key={id} data-id={id} className={['bd-i', w <= 3 ? 'bd-s' : w <= 6 ? 'bd-m' : '', h && 'bd-h', act?.id === id && 'bd-' + act.kind].filter(Boolean).join(' ')} style={{ '--w': w, '--i': Math.min(nth(id), 12), order: i, height: h }}>
            <div className="bd-c" tabIndex={0} role="group" aria-label={`${of(id).title} 상자. Alt와 방향키로 옮기고 Alt, Shift와 방향키로 크기를 바꿉니다.`} onKeyDown={keys(id)}>
              <i className="bd-glow" aria-hidden="true"><b /></i><i className="bd-ping" aria-hidden="true" />
              <BoxFit.Provider value={!!h}>{of(id).el}</BoxFit.Provider>
              {CORNERS.map(([c, sx, sy]) => (
                <span key={c} className={'bd-k bd-' + c} aria-hidden="true">
                  <i className="bd-face" title="끌어서 옮기기" onPointerDown={begin(id, 'move')} />
                  <i className="bd-edge" title="끌어서 크기 변경 · 두 번 눌러 원래 크기로" onPointerDown={begin(id, 'size', sx, sy)} onDoubleClick={() => back(id)}><svg width="26" height="26" viewBox="0 0 26 26"><path d="M24 2V14A10 10 0 0114 24H2" /></svg></i>
                </span>
              ))}
            </div>
          </div>
        ))}
      </div>
      {seen.length === 0 && <p className="bd-none">표시할 콘텐츠가 없습니다. 오른쪽 위 [화면 구성]에서 선택해 주십시오.</p>}
      {plan && <BoardPlan items={items} list={list} tall={plan} minH={MIN_H} onDone={done} onClose={() => setPlan(null)} />}
    </>
  )
}
