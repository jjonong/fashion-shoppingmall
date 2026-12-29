import { createContext, useLayoutEffect, useRef, useState } from 'react'

/** 상자 높이를 직접 정했으면 true: 그래프가 상자 높이에 맞춰 늘어남 (StatChart) */
export const BoxFit = createContext(false)

const COLS = 12
const GAP = 20
const MIN_H = 120
const clamp = (n, a, b) => Math.min(b, Math.max(a, n))

/** 저장한 배치를 지금 상자에 맞춤: 없어진 상자(권한이 바뀜)는 빼고, 새로 생긴 상자는 원래 앞 상자 뒤에 */
function arrange(items, saved) {
  const list = saved.filter((s) => items.some((i) => i.id === s.id)).map((s) => ({ ...s }))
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

/**
 * 상자를 끌어서 옮기고 크기를 바꾸는 대시보드 (운영자 페이지·브랜드 관리자 센터). [화면 편집]을 켠 동안만 움직임.
 * 배치는 이 브라우저에 계정마다 저장(localStorage). 폭은 12칸 중 몇 칸, 높이는 정하지 않으면 내용만큼.
 * 1024 이하에서는 폭을 한 줄에 한두 개로 정리해 보여 주고 순서·높이만 바꿈.
 * @param name 저장 이름 (화면 + 계정)  @param items [{ id, title, w: 기본 칸 수, min: 가장 좁은 칸 수, el }]
 */
export default function Board({ title, name, items }) {
  const key = 'hmall-board-' + name
  const [saved, setSaved] = useState(() => load(key))
  const [edit, setEdit] = useState(false)
  const [drag, setDrag] = useState(null) // { id, dx, dy, over, after, flat }
  const [size, setSize] = useState(null) // 크기를 바꾸는 중인 상자
  const [said, setSaid] = useState('')
  const grid = useRef(null)
  const held = useRef(null) // 방향키로 옮긴 상자: 자리가 바뀌어도 손잡이에 초점을 남김
  const rects = useRef(null) // 옮기기 전 자리 (미끄러지는 효과)
  const list = arrange(items, saved)
  const of = (id) => items.find((i) => i.id === id)
  const boxes = () => [...grid.current.children]

  const save = (next) => {
    rects.current = new Map(boxes().map((b) => [b.dataset.id, b.getBoundingClientRect()]))
    setSaved(next)
    try { localStorage.setItem(key, JSON.stringify(next)) } catch { /* 저장소를 못 쓰면 이번 화면에서만 */ }
  }
  useLayoutEffect(() => {
    if (held.current) boxes().find((b) => b.dataset.id === held.current)?.querySelector('.bd-grip')?.focus()
    held.current = null
    const before = rects.current
    rects.current = null
    if (!before || size || matchMedia('(prefers-reduced-motion:reduce)').matches) return
    boxes().forEach((b) => {
      const a = before.get(b.dataset.id)
      const z = b.getBoundingClientRect()
      if (a && (a.left !== z.left || a.top !== z.top)) b.animate([{ transform: `translate(${a.left - z.left}px,${a.top - z.top}px)` }, { transform: 'none' }], { duration: 260, easing: 'cubic-bezier(.22,1,.36,1)' })
    })
  }, [saved, size])

  const move = (id, to) => {
    const next = list.filter((l) => l.id !== id)
    next.splice(clamp(to, 0, next.length), 0, list.find((l) => l.id === id))
    save(next)
    setSaid(`${of(id).title} 상자를 ${next.findIndex((l) => l.id === id) + 1}번째로 옮겼습니다.`)
  }
  const resize = (id, patch) => save(list.map((l) => (l.id === id ? { ...l, ...patch } : l)))
  const wide = () => window.innerWidth > 1024

  /** 누르고 있는 동안 on(움직인 가로, 세로, 화면 좌표), 놓으면 end(취소했는지). 화면 끝에 닿으면 스크롤 */
  const track = (e, on, end) => {
    e.preventDefault()
    e.stopPropagation()
    const from = { x: e.clientX, y: e.clientY + window.scrollY }
    let now = { x: e.clientX, y: e.clientY }
    const run = () => on(now.x - from.x, now.y + window.scrollY - from.y, now)
    const go = (ev) => { if (ev.pointerId === e.pointerId) { now = { x: ev.clientX, y: ev.clientY }; run() } }
    const timer = setInterval(() => {
      const d = now.y < 90 ? -14 : now.y > window.innerHeight - 50 ? 14 : 0
      if (d) { window.scrollBy(0, d); run() }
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
    const off = () => stop(true)
    const esc = (ev) => { if (ev.key === 'Escape') stop(true) }
    window.addEventListener('pointermove', go)
    window.addEventListener('pointerup', up)
    window.addEventListener('pointercancel', off)
    window.addEventListener('keydown', esc)
  }

  const startMove = (id) => (e) => {
    if (e.button !== 0) return
    let spot = null
    track(e, (dx, dy, p) => {
      const board = grid.current.getBoundingClientRect()
      let best = null
      boxes().filter((b) => b.dataset.id !== id).forEach((b) => {
        const r = b.getBoundingClientRect()
        const far = Math.hypot(Math.max(r.left - p.x, 0, p.x - r.right), Math.max(r.top - p.y, 0, p.y - r.bottom))
        if (!best || far < best.far) best = { far, r, over: b.dataset.id }
      })
      if (best) {
        const flat = best.r.width > board.width * 0.7 // 한 줄을 다 쓰는 상자는 위·아래, 나머지는 왼쪽·오른쪽
        spot = { over: best.over, flat, after: flat ? p.y > best.r.top + best.r.height / 2 : p.x > best.r.left + best.r.width / 2 }
      }
      setDrag({ id, dx, dy, ...spot })
    }, (cancel) => {
      setDrag(null)
      if (cancel || !spot) return
      const rest = list.filter((l) => l.id !== id)
      move(id, rest.findIndex((l) => l.id === spot.over) + (spot.after ? 1 : 0))
    })
  }

  const startSize = (id) => (e) => {
    if (e.button !== 0) return
    const box = e.currentTarget.closest('.bd-i').getBoundingClientRect()
    const col = (grid.current.clientWidth + GAP) / COLS
    const was = list.find((l) => l.id === id)
    setSize(id)
    track(e, (dx, dy) => {
      const patch = {}
      if (wide()) patch.w = clamp(Math.round((box.width + GAP + dx) / col), of(id).min, COLS)
      if (Math.abs(dy) > 12) patch.h = Math.max(MIN_H, Math.round((box.height + dy) / 10) * 10)
      resize(id, { ...was, ...patch })
    }, (cancel) => { if (cancel) resize(id, { h: undefined, ...was }); setSize(null) })
  }

  /** 방향키로 옮기고, Shift + 방향키로 크기를 바꿈 */
  const keys = (id) => (e) => {
    const d = { ArrowLeft: [-1, 0], ArrowUp: [0, -1], ArrowRight: [1, 0], ArrowDown: [0, 1] }[e.key]
    if (!d) return
    e.preventDefault()
    const l = list.find((x) => x.id === id)
    held.current = id
    if (!e.shiftKey) { move(id, list.indexOf(l) + d[0] + d[1]); return }
    if (d[0] && wide()) resize(id, { w: clamp(l.w + d[0], of(id).min, COLS) })
    if (d[1]) resize(id, { h: Math.max(MIN_H, Math.round(e.currentTarget.closest('.bd-i').offsetHeight / 10) * 10 + d[1] * 20) })
  }
  const reset = () => {
    save([])
    try { localStorage.removeItem(key) } catch { /* 저장소를 못 쓰면 지울 것도 없음 */ }
    setSaid('기본 배치로 되돌렸습니다.')
  }

  return (
    <>
      <div className="bd-head">
        <h1 className="pt">{title}</h1>
        {edit && <button type="button" className="btn sm" onClick={reset} disabled={!saved.length}>기본 배치로</button>}
        <button type="button" className={'btn sm' + (edit ? ' blk' : '')} aria-pressed={edit} onClick={() => setEdit(!edit)}>{edit ? '완료' : '화면 편집'}</button>
      </div>
      {edit && <p className="bd-tip">상자를 끌어서 옮기고, 오른쪽 아래 모서리를 끌어 크기를 바꾸세요. 모서리를 두 번 누르면 원래 크기로 돌아갑니다. 배치는 이 브라우저에 저장됩니다.</p>}
      <p className="bd-said" role="status">{said}</p>
      <div className={'bd' + (edit ? ' edit' : '')} ref={grid}>
        {list.map(({ id, w, h }) => {
          const item = of(id)
          const lift = drag?.id === id
          const cls = ['bd-i', w <= 3 ? 'bd-s' : w <= 6 ? 'bd-m' : '', h && 'bd-h', lift && 'bd-lift', size === id && 'bd-size', drag?.over === id && `bd-to-${drag.flat ? 'y' : 'x'}${drag.after ? '2' : '1'}`].filter(Boolean).join(' ')
          return (
            <div key={id} data-id={id} className={cls} style={{ '--w': w, height: h, transform: lift ? `translate(${drag.dx}px,${drag.dy}px)` : undefined }}>
              <div className="bd-c" inert={edit}><BoxFit.Provider value={!!h}>{item.el}</BoxFit.Provider></div>
              {edit && (
                <div className="bd-o" onPointerDown={(e) => e.pointerType === 'mouse' && startMove(id)(e)}>
                  <button type="button" className="bd-grip" onPointerDown={startMove(id)} onKeyDown={keys(id)} aria-label={`${item.title} 상자. 방향키로 옮기고 Shift와 방향키로 크기를 바꿉니다.`}>
                    <svg width="8" height="14" aria-hidden="true">{[1, 7].map((x) => [1, 7, 13].map((y) => <circle key={x + '-' + y} cx={x} cy={y} r="1" />))}</svg>{item.title}
                  </button>
                  <span className="bd-corner" title="끌어서 크기 바꾸기 · 두 번 눌러 원래 크기로" onPointerDown={startSize(id)} onDoubleClick={() => resize(id, { w: item.w, h: undefined })} />
                </div>
              )}
            </div>
          )
        })}
      </div>
    </>
  )
}
