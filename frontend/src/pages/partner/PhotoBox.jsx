import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import Info from '../../components/Info.jsx'

const X = <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
export const SPARK = <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M11 3.5l1.9 5.1a3 3 0 001.8 1.8L19.800 12.300l-5.100 1.900a3 3 0 00-1.800 1.800L11 21l-1.900-5a3 3 0 00-1.800-1.800L2.200 12.300l5.100-1.900a3 3 0 001.800-1.800zM19 3v4M17 5h4" /></svg>

/** 상품 등록·수정의 왼쪽: 큰 사진 + 작은 사진 줄. 첫 장이 대표, 고른 사진의 컬러를 바꾸고, 작은 사진을 끌어(키보드는 방향키) 순서를 바꿈. children = 사진 아래에 붙는 것(AI로 채우기) */
export default function PhotoBox({ images, colors, uploading, scanning, onAdd, onMove, onRemove, onColor, list, children, ...mark }) {
  const [at, setAt] = useState(null) // 크게 볼 사진의 주소
  const [over, setOver] = useState(false)
  const i = Math.max(0, images.findIndex((x) => x.url === at))
  const img = images[i]
  const full = images.length >= 10
  const add = (files) => { const l = [...files].filter((f) => f.type.startsWith('image/')); if (l.length && !scanning) onAdd(l) }

  // ----- 끌어서 순서 변경: 끄는 동안은 모양만 옮기고, 놓을 때 한 번 바꿈 -----
  const row = useRef(null)
  const hold = useRef(null) // 누른 사진 { url, from, to, x, y, spots, dx, dy, on }
  const land = useRef(null) // 놓은 자리에서 새 자리로 미끄러짐
  const [drag, setDrag] = useState(null)
  const thumbs = () => [...row.current.querySelectorAll('button')]
  const down = (k) => (e) => {
    if (scanning || images.length < 2 || e.button !== 0) return
    hold.current = { url: images[k].url, from: k, to: k, x: e.clientX, y: e.clientY, spots: thumbs().map((b) => ({ x: b.offsetLeft, y: b.offsetTop })), on: false }
    e.currentTarget.setPointerCapture(e.pointerId)
  }
  const drift = (e) => {
    const h = hold.current
    if (!h) return
    h.dx = e.clientX - h.x
    h.dy = e.clientY - h.y
    if (!h.on && Math.hypot(h.dx, h.dy) < 5) return
    h.on = true
    const far = (s) => Math.hypot(s.x - h.spots[h.from].x - h.dx, s.y - h.spots[h.from].y - h.dy)
    h.to = h.spots.reduce((best, s, k) => (far(s) < far(h.spots[best]) ? k : best), h.from)
    setDrag({ ...h })
  }
  const drop = (keep) => {
    const h = hold.current
    hold.current = null
    setDrag(null)
    if (!h?.on) return
    const to = keep ? h.to : h.from
    land.current = { url: h.url, x: h.spots[h.from].x + h.dx - h.spots[to].x, y: h.spots[h.from].y + h.dy - h.spots[to].y }
    setAt(h.url)
    if (to !== h.from) onMove(h.from, to)
  }
  useLayoutEffect(() => {
    const l = land.current
    land.current = null
    if (!l || matchMedia('(prefers-reduced-motion:reduce)').matches) return
    thumbs()[images.findIndex((x) => x.url === l.url)]?.animate([{ translate: `${l.x}px ${l.y}px`, zIndex: 2 }, { translate: '0 0', zIndex: 2 }], { duration: 220, easing: 'cubic-bezier(.2,.8,.3,1)' })
  })
  const dragging = !!drag
  useEffect(() => {
    if (!dragging) return
    const esc = (e) => { if (e.key === 'Escape') drop(false) }
    addEventListener('keydown', esc)
    return () => removeEventListener('keydown', esc)
  }, [dragging])
  const shift = (k) => {
    if (!drag) return undefined
    if (k === drag.from) return { translate: `${drag.dx}px ${drag.dy}px` }
    const s = drag.from < k && k <= drag.to ? k - 1 : drag.to <= k && k < drag.from ? k + 1 : k
    return { translate: `${drag.spots[s].x - drag.spots[k].x}px ${drag.spots[s].y - drag.spots[k].y}px` }
  }
  // 끄는 동안에도 맨 앞자리에 올 사진에 왕관
  const first = !drag ? 0 : drag.to === 0 ? drag.from : drag.from === 0 ? 1 : 0
  const step = (k) => (e) => {
    const to = k + ({ ArrowLeft: -1, ArrowRight: 1 }[e.key] || 0)
    if (to === k || scanning) return
    e.preventDefault()
    if (to < 0 || to >= images.length) return
    setAt(images[k].url)
    onMove(k, to)
  }

  const input = <input type="file" accept="image/*" multiple disabled={scanning} className="ph-file" onChange={(e) => { add(e.target.files); e.target.value = '' }} aria-label="사진 등록" />
  return (
    <section className={'box ph' + (over ? ' over' : '')} {...mark}
      onDragOver={(e) => { if ([...e.dataTransfer.types].includes('Files')) { e.preventDefault(); setOver(!full && !e.target.closest('.lb')) } }}
      onDragLeave={(e) => { if (!e.currentTarget.contains(e.relatedTarget)) setOver(false) }}
      onDrop={(e) => { e.preventDefault(); setOver(false); add(e.dataTransfer.files) }}>
      <h3>이미지 <small>{images.length}/10</small> <Info>첫 번째 사진이 대표 이미지입니다. 썸네일을 드래그하여 순서를 변경할 수 있습니다. 컬러를 지정한 사진은 고객이 해당 컬러를 선택할 때 표시됩니다. 목록 이미지를 별도로 등록하지 않으면 대표 이미지가 사용됩니다.</Info></h3>
      {img ? (
        <div className={'ph-v' + (scanning ? ' scan' : '')}>
          <img src={img.preview} alt={`상품 사진 ${i + 1}`} />
          {i === 0 && <span className="ph-tag">대표</span>}
          <div className="ph-c">
            <select value={img.colorKey || ''} disabled={scanning} onChange={(e) => onColor(i, e.target.value || null)} aria-label="이 사진의 컬러">
              <option value="">모든 컬러</option>
              {colors.map((c) => <option key={c.key} value={c.key}>{c.name}</option>)}
            </select>
            <button type="button" onClick={() => { setAt((images[i + 1] || images[i - 1])?.url ?? null); onRemove(i) }} disabled={scanning} aria-label="이 사진 제거" title="제거">{X}</button>
          </div>
        </div>
      ) : (
        <label className="ph-v ph-0">{input}<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 16l4.500-4.500 4 4 2.500-2.500L20 18M4 5h16v14H4zM15 9h.01" /></svg><b>{uploading > 0 ? `업로드 중 ${uploading}장` : '사진을 드래그하거나 클릭하여 업로드'}</b><small>최대 10장</small></label>
      )}
      {img && (
        <div className={'ph-l' + (drag ? ' drag' : '')} ref={row}>
          {images.map((x, k) => (
            <button key={x.url} type="button" className={(k === i ? 'on' : '') + (drag?.from === k ? ' ph-up' : '')} style={shift(k)} onClick={() => setAt(x.url)} onKeyDown={step(k)}
              onPointerDown={down(k)} onPointerMove={drift} onPointerUp={() => drop(true)} onPointerCancel={() => drop(false)}
              aria-label={`사진 ${k + 1}${k === 0 ? ', 대표' : ''}. 방향키로 순서 변경`} aria-pressed={k === i}><img src={x.preview} alt="" draggable={false} />{k === first && <svg className="ph-top" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 18L3 8l5 4 4-7 4 7 5-4-1 10z" /></svg>}</button>
          ))}
          {!full && <label className="ph-a" title="사진 추가">{input}<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg></label>}
        </div>
      )}
      {uploading > 0 && img && <p className="ph-n" role="status">업로드 중 {uploading}장</p>}
      {children}
      {list}
    </section>
  )
}
