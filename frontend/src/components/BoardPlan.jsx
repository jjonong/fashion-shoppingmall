import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import Info from './Info.jsx'
import { openDialog } from './openDialog.js'

const COLS = 12
const ROWS = 3 // 원래 높이를 나타내는 칸 수
const MAX_ROWS = 8
const BAR = 'M5 20v-8M12 20V4M19 20v-6'
const BAG = 'M5 8h14l1 12H4zM9 8V7a3 3 0 016 0v1'
const LIST = 'M9 6h11M9 12h11M9 18h11M4.500 6h.01M4.500 12h.01M4.500 18h.01'
const CHAT = 'M4 5h16v11H11l-4 4v-4H4z'
const ICON = {
  hello: 'M4 11l8-7 8 7v9H4z', traffic: BAR, sales: BAR, paid: 'M3 6h18v12H3zM3 10h18M7 15h3', 'desk-ORDER': BAG, 'desk-CLAIM': 'M9 5L4 10l5 5M4 10h10a5 5 0 010 10h-3', 'desk-PRODUCT': 'M4 8l8-4 8 4v8l-8 4-8-4zM4 8l8 4 8-4M12 12v8',
  feedback: CHAT, hours: 'M12 3a9 9 0 100 18 9 9 0 000-18zM12 7v5l3 2', flow: 'M4 12h4l3-7 3 14 3-7h3', cats: 'M4 4h16v16H4zM13 4v16M13 12h7', vendors: 'M4 6c8 0 8 12 16 12M4 18c8 0 8-12 16-12',
  tops: 'M12 4l2.400 5 5.600.7-4.100 3.800 1.100 5.500-5-2.800-5 2.800 1.100-5.500L4 9.700 9.600 9z', stocks: 'M4 20h16M7 20v-5h4v5M13 20V9h4v11', 'recent-orders': BAG, 'recent-questions': CHAT, 'recent-reviews': 'M5 19l1-4L16 5l3 3L9 18z', todos: 'M4 7l2 2 3-4M4 16l2 2 3-4M13 7h7M13 16h7',
  inspects: 'M11 4a7 7 0 100 14 7 7 0 000-14zM16 16l4 4', settle: 'M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6',
}
const clamp = (n, a, b) => Math.min(b, Math.max(a, n))

/** 대시보드와 같은 규칙으로 앞에서부터 채움: 한 줄에 12칸, 넘치면 다음 줄, 줄 높이는 가장 큰 상자 (높이를 정한 상자만 제 높이) */
function lay(list, wOf, hOf) {
  const out = []
  let row = []
  let x = 0
  let y = 0
  const end = () => {
    const tall = Math.max(0, ...row.map((r) => r.h))
    row.forEach((r) => { if (!r.own) r.h = tall })
    y += tall
    row = []
    x = 0
  }
  for (const l of list) {
    const w = wOf(l)
    if (x + w > COLS) end()
    const r = { id: l.id, x, y, w, h: hOf(l), own: !!l.h }
    row.push(r)
    out.push(r)
    x += w
  }
  end()
  return { spots: out, rows: y }
}

/**
 * 화면 구성 팝업 (Board가 엶): 도트 위의 타일을 끌어 옮기고 모서리·변을 끌어 크기를 바꿈. 뺀 콘텐츠는 위에 모이고 누르면 돌아옴.
 * 가로는 대시보드와 같은 12칸, 세로는 원래 높이가 3칸이고 늘린 만큼 비례함. [완료]를 눌러야 바뀜.
 * @param list 지금 배치 [{ id, w, h?, off? }]  @param tall 상자마다 원래 높이(px)
 */
export default function BoardPlan({ items, list: first, tall, minH, onDone, onClose }) {
  const [list, setList] = useState(first)
  const [act, setAct] = useState(null) // 끄는 상자 { id, kind, x, y } (격자 안 px)
  const [cell, setCell] = useState(0)
  const [out, setOut] = useState(false) // 끄는 타일이 빼 두는 곳 위에 있는지
  const tray = useRef(null)
  const [screen] = useState(() => (innerWidth > 1024 ? 'wide' : innerWidth > 768 ? 'mid' : 'phone'))
  const box = useRef(null)
  const view = useRef(null)
  const map = useRef(null)
  const down = useRef(false)
  const now = useRef(list)
  useEffect(() => { now.current = list }, [list])
  const wide = screen === 'wide'
  const pad = screen === 'phone' ? 5 : 8 // 칸 안에서 타일이 물러나는 만큼 (타일 사이는 이 두 배)
  const line = screen === 'phone' ? cell : cell * 0.75 // 세로 한 칸: 도트 세 개 (휴대폰은 두 개)
  const of = (id) => items.find((i) => i.id === id)
  const wOf = (l) => (wide ? l.w : screen === 'mid' ? (l.w <= 6 ? 6 : 12) : l.w <= 3 ? 6 : 12)
  const hOf = (l) => (wide && l.h && tall[l.id] ? clamp(Math.round((l.h / tall[l.id]) * ROWS), 2, MAX_ROWS) : ROWS)
  const seen = list.filter((l) => !l.off)
  const { spots, rows } = lay(seen, wOf, hOf)
  const same = (a, b) => a.length === b.length && a.every((l, i) => l.id === b[i].id && l.w === b[i].w && l.h === b[i].h && !l.off === !b[i].off)
  const base = items.map((i) => ({ id: i.id, w: i.w }))
  const dirty = !same(list, first)

  useEffect(() => openDialog(box.current), [])
  useLayoutEffect(() => {
    const ob = new ResizeObserver(([e]) => setCell(e.contentRect.width / COLS))
    ob.observe(map.current)
    return () => ob.disconnect()
  }, [])
  useEffect(() => {
    const key = (e) => { if (e.key === 'Escape' && !e.isComposing) { e.preventDefault(); if (!map.current.dataset.on) onClose() } }
    window.addEventListener('keydown', key)
    return () => window.removeEventListener('keydown', key)
  }, [onClose])

  const change = (next) => { now.current = next; setList(next) }
  const patch = (id, p) => now.current.map((l) => (l.id === id ? { ...l, ...p } : l))
  const move = (id, to, after) => {
    const rest = now.current.filter((l) => l.id !== id)
    rest.splice(rest.findIndex((l) => l.id === to) + (after ? 1 : 0), 0, now.current.find((l) => l.id === id))
    return rest
  }
  // 세 칸이면 원래 높이라 따로 정하지 않음. 빼 두었던 것은 잰 높이가 없어 300px로 봄
  const size = (id, cells) => (cells === ROWS ? undefined : Math.max(minH, Math.round(((tall[id] || 300) * cells) / ROWS)))

  const begin = (id, kind) => (e) => {
    if (e.button !== 0 || map.current.dataset.on) return
    e.preventDefault()
    e.stopPropagation()
    const before = now.current
    const at = (p) => { const r = map.current.getBoundingClientRect(); return { x: p.x - r.left, y: p.y - r.top } }
    let p = { x: e.clientX, y: e.clientY }
    const from = at(p)
    let away = false
    const mine = spots.find((s) => s.id === id)
    const l0 = before.find((l) => l.id === id)
    const grab = { x: from.x - mine.x * cell, y: from.y - mine.y * line }
    let last = { at: from, time: 0 }
    map.current.dataset.on = kind
    setAct({ id, kind, x: mine.x * cell, y: mine.y * line })
    const on = () => {
      const q = at(p)
      if (kind !== 'move') {
        const dx = kind === 'tall' ? 0 : Math.round((q.x - from.x) / cell)
        const dy = kind === 'wide' ? 0 : Math.round((q.y - from.y) / line)
        const w = wide ? clamp(l0.w + dx, of(id).min, COLS) : l0.w
        const h = dy ? size(id, clamp(hOf(l0) + dy, 2, MAX_ROWS)) : l0.h
        const l = now.current.find((x) => x.id === id)
        if (l.w !== w || l.h !== h) change(patch(id, { w, h }))
        return
      }
      setAct({ id, kind, x: q.x - grab.x, y: q.y - grab.y })
      away = p.y < tray.current.getBoundingClientRect().bottom
      setOut(away)
      if (away) return
      const t = performance.now()
      // 크기가 다른 상자끼리 왔다 갔다 하지 않게: 조금 움직였을 때만, 제자리 위가 아닐 때만 바꿈
      if (t - last.time < 140 || Math.hypot(q.x - last.at.x, q.y - last.at.y) < 10) return
      const { spots: here } = lay(now.current.filter((l) => !l.off), wOf, hOf)
      const c = { x: q.x / cell, y: q.y / line }
      const far = (s) => Math.hypot(Math.max(s.x - c.x, 0, c.x - s.x - s.w), Math.max(s.y - c.y, 0, c.y - s.y - s.h))
      if (far(here.find((s) => s.id === id)) === 0) return
      const near = here.filter((s) => s.id !== id).sort((a, b) => far(a) - far(b))[0]
      if (!near) return
      const next = move(id, near.id, near.w > 8 ? c.y > near.y + near.h / 2 : c.x > near.x + near.w / 2)
      if (next.every((l, i) => l.id === now.current[i].id)) return
      last = { at: q, time: t }
      change(next)
    }
    const go = (ev) => { if (ev.pointerId === e.pointerId) { p = { x: ev.clientX, y: ev.clientY }; on() } }
    const timer = setInterval(() => {
      const r = view.current.getBoundingClientRect()
      const d = away ? 0 : p.y < r.top + 40 ? -10 : p.y > r.bottom - 40 ? 10 : 0
      if (d) { view.current.scrollTop += d; on() }
    }, 16)
    const stop = (cancel) => {
      clearInterval(timer)
      window.removeEventListener('pointermove', go)
      window.removeEventListener('pointerup', up)
      window.removeEventListener('pointercancel', off)
      window.removeEventListener('keydown', esc, true)
      if (cancel) change(before)
      else if (away) change(patch(id, { off: true }))
      setOut(false)
      setAct(null)
      if (map.current) delete map.current.dataset.on
    }
    const up = (ev) => { if (ev.pointerId === e.pointerId) stop(false) }
    const off = (ev) => { if (ev.pointerId === e.pointerId) stop(true) }
    const esc = (ev) => { if (ev.key === 'Escape') { ev.preventDefault(); ev.stopImmediatePropagation(); stop(true) } }
    window.addEventListener('pointermove', go)
    window.addEventListener('pointerup', up)
    window.addEventListener('pointercancel', off)
    window.addEventListener('keydown', esc, true)
  }
  /** 상자에 초점을 두고 방향키로 옮기고, Shift + 방향키로 크기를 바꿈 */
  const keys = (id) => (e) => {
    const d = { ArrowLeft: [-1, 0], ArrowUp: [0, -1], ArrowRight: [1, 0], ArrowDown: [0, 1] }[e.key]
    if (!d || e.target !== e.currentTarget) return
    e.preventDefault()
    const s = spots.find((x) => x.id === id)
    if (e.shiftKey) return change(patch(id, d[0] ? (wide ? { w: clamp(s.w + d[0], of(id).min, COLS) } : {}) : { h: size(id, clamp(s.h + d[1], 2, MAX_ROWS)) }))
    const to = seen[seen.findIndex((l) => l.id === id) + d[0] + d[1]]
    return to && change(move(id, to.id, d[0] + d[1] > 0))
  }
  const nudge = () => { if (!matchMedia('(prefers-reduced-motion:reduce)').matches) box.current.animate([{ scale: 1 }, { scale: 1.012 }, { scale: 1 }], { duration: 260, easing: 'ease-out' }) }

  return (
    <dialog ref={box} className="nsw bp" aria-labelledby="bp-t" closedby="none" onCancel={(e) => e.preventDefault()}
      onPointerDown={(e) => { down.current = e.target === e.currentTarget }} onClick={(e) => { if (e.target === e.currentTarget && down.current) { if (dirty) nudge(); else onClose() } }}>
      <div className="nsw-in">
        <header>
          <h2 id="bp-t">화면 구성 <Info>타일을 드래그하면 위치가 변경됩니다. 오른쪽 하단 모서리를 드래그하면 크기가 조정되며, 두 번 누르면 기본 크기로 복원됩니다. ×를 선택하거나 타일을 상단으로 이동하면 숨김 처리됩니다.</Info></h2>
          <button type="button" className="nsw-x" onClick={onClose} aria-label="닫기"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg></button>
        </header>
        <div className={'bp-t' + (out ? ' over' : '')} ref={tray}>
          <span>숨긴 콘텐츠</span>
          {list.filter((l) => l.off).map((l) => <button key={l.id} type="button" onClick={() => change(patch(l.id, { off: undefined }))} aria-label={of(l.id).title + ' 보이기'}><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M8 3v10M3 8h10" /></svg>{of(l.id).title}</button>)}
          {seen.length === list.length && <small>{out ? '이 영역으로 이동하면 숨김 처리됩니다' : '없음'}</small>}
        </div>
          <div className="bp-v" ref={view}>
            <div className="bp-m" ref={map} style={{ '--c': cell + 'px', height: Math.max(rows, 9) * line }}>
              {act?.kind === 'move' && spots.filter((s) => s.id === act.id).map((s) => <i key="slot" className="bp-slot" style={{ transform: `translate(${s.x * cell + pad}px,${s.y * line + pad}px)`, width: s.w * cell - pad * 2, height: s.h * line - pad * 2 }} />)}
              {/* 태그 순서는 그대로 두고 자리만 바꿔야 미끄러지듯 움직임 */}
              {cell > 0 && [...spots].sort((a, b) => items.findIndex((i) => i.id === a.id) - items.findIndex((i) => i.id === b.id)).map((s) => {
                const held = act?.id === s.id && act.kind === 'move'
                return (
                  <div key={s.id} data-id={s.id} className={'bp-i' + (act?.id === s.id ? ' on' : '') + (held ? ' held' : '') + (s.h < ROWS ? ' low' : '')} tabIndex={0} role="group" aria-label={`${of(s.id).title}. 방향키로 위치를 변경하고 Shift와 방향키로 크기를 조정합니다.`} onKeyDown={keys(s.id)}
                    onPointerDown={(e) => e.pointerType === 'mouse' && begin(s.id, 'move')(e)}
                    style={{ transform: held ? `translate(${act.x + pad}px,${act.y + pad}px) rotate(-1.2deg) scale(1.02)` : `translate(${s.x * cell + pad}px,${s.y * line + pad}px)`, width: s.w * cell - pad * 2, height: s.h * line - pad * 2 }}>
                    <svg className="bp-g" viewBox="0 0 24 24" aria-hidden="true"><path d={ICON[s.id] || LIST} /></svg>
                    <b onPointerDown={begin(s.id, 'move')}>{of(s.id).title}</b>
                    <button type="button" className="bp-x" onPointerDown={(e) => e.stopPropagation()} onClick={() => change(patch(s.id, { off: true }))} aria-label={of(s.id).title + ' 숨기기'} title="숨기기"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg></button>
                    {wide && <i className="bp-ew" onPointerDown={begin(s.id, 'wide')} />}
                    {wide && <i className="bp-ns" onPointerDown={begin(s.id, 'tall')} />}
                    {wide && <i className="bp-c" title="끌어서 크기 변경 · 두 번 눌러 원래 크기로" onPointerDown={begin(s.id, 'size')} onDoubleClick={() => change(patch(s.id, { w: of(s.id).w, h: undefined }))}><svg viewBox="0 0 12 12" aria-hidden="true"><path d="M10 2v4a4 4 0 01-4 4H2" /></svg></i>}
                  </div>
                )
              })}
              {seen.length === 0 && <p>상단에서 표시할 콘텐츠를 선택해 주십시오.</p>}
            </div>
          </div>
        <div className="nsw-f">
          <p>{!same(list, base) && <button type="button" className="bp-re" onClick={() => change(base)}>기본 배치로</button>}</p>
          <button type="button" className="btn" onClick={onClose}>취소</button>
          <button type="button" className="btn blk" onClick={() => onDone(list)}>완료</button>
        </div>
      </div>
    </dialog>
  )
}
