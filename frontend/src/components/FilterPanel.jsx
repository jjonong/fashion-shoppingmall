import { Fragment, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import PriceFilter, { parsePrice, priceCode } from './PriceFilter.jsx'

// 목록 안에서 조건만 바꾸는 이동(적용·조건 빼기·정렬·쪽): 맨 위로 올리지 않고 상품이 시작되는 곳에 맞춤
export const IN_LIST = { inList: true }

/** 상품이 시작되는 줄(개수·정렬)보다 아래를 보고 있었으면 그 줄로 올림 */
export function scrollToBar(ref) {
  requestAnimationFrame(() => {
    const bar = ref.current
    if (!bar) return
    const y = bar.getBoundingClientRect().top + window.scrollY - parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--hd-s')) - 20
    if (window.scrollY > y) window.scrollTo({ top: y, behavior: 'instant' })
  })
}

/** 지금 조건 cond에서 change만 바꾼 주소 (쪽은 처음으로). 검색 결과(cond.q)면 /search, 아니면 /products */
export function listUrl(cond, change) {
  const c = { ...cond, ...change }
  const q = new URLSearchParams()
  for (const key of ['q', 'category', 'gender', 'exclusive']) if (c[key]) q.set(key, c[key])
  if (c.sort !== 'new') q.set('sort', c.sort)
  for (const key of ['color', 'material']) c[key].forEach((v) => q.append(key, v))
  if (c.price) q.set('price', c.price)
  return (c.q ? '/search' : '/products') + (q.size ? '?' + q : '')
}

/** 걸린 조건 [이름, 그 조건만 뺀 주소] */
export function appliedOf({ cond, colors, materials }) {
  const list = []
  cond.color.forEach((v) => list.push([colors.find((x) => x.colorCode === v)?.colorName ?? v, listUrl(cond, { color: cond.color.filter((x) => x !== v) })]))
  if (cond.price) {
    const { min, max } = parsePrice(cond.price)
    const w = (n) => (n === '' ? '' : Number(n).toLocaleString('ko-KR'))
    list.push([max === '' ? `${w(min)}원~` : `${w(min)}~${w(max)}원`, listUrl(cond, { price: '' })])
  }
  cond.material.forEach((v) => list.push([materials.find((x) => x.materialCode === v)?.materialName ?? v, listUrl(cond, { material: cond.material.filter((x) => x !== v) })]))
  return list
}

/** 걸린 조건 글자들, 누르면 그 조건만 빠짐 */
export function Applied({ list }) {
  if (list.length === 0) return null
  return <div className="pl-applied" aria-label="적용한 조건">{list.map(([label, to]) => <Link key={label} to={to} state={IN_LIST} aria-label={label + ' 조건 빼기'}>{label}<i aria-hidden="true">✕</i></Link>)}</div>
}

/** 거르기 아이콘 (슬라이더 두 줄) */
const FilterIcon = () => (
  <svg width="22" height="22" viewBox="0 0 22 22" fill="none" stroke="currentColor" strokeWidth="1.5" aria-hidden="true">
    <path d="M2 7h9M17 7h3M2 15h3M11 15h9" /><circle cx="14" cy="7" r="3" /><circle cx="8" cy="15" r="3" />
  </svg>
)

/**
 * 거르기 (상품 목록·검색 결과가 같이 씀). 콘텐츠 바깥 왼쪽 여백에서 스크롤을 따라오는 리모컨이고,
 * 여백이 모자란 1200px 미만에서만 [필터] 버튼으로 여는 패널. 모두 고른 뒤 [적용]하면 onApply(주소).
 *
 * @param page        서버가 준 목록 (cond·colors·materials·priceBounds)
 * @param count       적용 중인 조건 수
 * @param resetUrl    초기화 주소 (없으면 초기화를 보이지 않음)
 * @param categories  고를 카테고리 [{ categoryCode, categoryName, productCount }] (검색 결과만, 하나뿐이면 보이지 않음. 목록은 위쪽 메뉴로 고름)
 */
export default function FilterPanel({ page, count, resetUrl, categories, onApply }) {
  const cond = page.cond
  const pickedOf = (c) => ({ category: c.category ?? '', gender: c.gender ?? '', color: c.color, price: parsePrice(c.price), material: c.material })
  const [picked, setPicked] = useState(() => pickedOf(cond))
  const [open, setOpen] = useState(false)
  const [matOpen, setMatOpen] = useState(cond.material.length > 0) // 소재는 접어 두고, 고른 소재가 있으면 펼침
  const closeRef = useRef(null)

  // 목록을 새로 받으면 그 조건으로 맞추고 패널은 닫음
  useEffect(() => {
    setPicked(pickedOf(cond))
    setOpen(false)
    if (cond.material.length > 0) setMatOpen(true)
  }, [cond])
  useEffect(() => {
    if (!open) return undefined
    // 패널이 열린 동안 뒤 화면은 스크롤하지 않음, Esc로 닫음
    const esc = (e) => { if (e.key === 'Escape') setOpen(false) }
    window.addEventListener('keydown', esc)
    document.body.style.overflow = 'hidden'
    closeRef.current?.focus()
    // 창을 넓히면 옆 리모컨으로 돌아가므로 닫음
    const wide = window.matchMedia('(min-width:1200px)')
    const close = () => { if (wide.matches) setOpen(false) }
    wide.addEventListener('change', close)
    return () => { window.removeEventListener('keydown', esc); wide.removeEventListener('change', close); document.body.style.overflow = '' }
  }, [open])

  const toggle = (key, value) => setPicked((old) => ({
    ...old, [key]: old[key].includes(value) ? old[key].filter((v) => v !== value) : [...old[key], value],
  }))
  const radio = (key, id, options) => options.map(([v, label, n]) => (
    <Fragment key={v}><input type="radio" className="tg" name={key} id={id + v} form="pl-filter" checked={picked[key] === v} onChange={() => setPicked((old) => ({ ...old, [key]: v }))} /><label htmlFor={id + v}>{label}{n != null && <small> {n}</small>}</label></Fragment>
  ))
  const apply = (e) => {
    e.preventDefault()
    setOpen(false)
    onApply(listUrl(cond, { ...picked, price: priceCode(picked.price) }))
  }

  return (
    <>
      {open && <div className="pl-dim" onClick={() => setOpen(false)} />}
      <aside className={'pl-side' + (open ? ' open' : '')} aria-label="상품 거르기" {...(open && { role: 'dialog', 'aria-modal': true })}>
        <div className="pl-box">
        <div className="pl-side-h"><b>필터</b>{count > 0 && <i>{count}</i>}{resetUrl && <Link className="pl-reset" to={resetUrl} state={IN_LIST}>초기화</Link>}<button ref={closeRef} type="button" className="lnk-btn" onClick={() => setOpen(false)}>닫기 ✕</button></div>
        <div className="pl-side-in">
        {categories?.length > 1 && <>
          <h3>카테고리</h3>
          <div className="pl-opts">{radio('category', 'ct', [['', '전체'], ...categories.map((c) => [c.categoryCode, c.categoryName, c.productCount])])}</div>
        </>}
        <h3>성별</h3>
        <div className="pl-opts pl-opts-g">{radio('gender', 'gd', [['', '전체'], ['WOMEN', 'WOMEN'], ['MEN', 'MEN']])}</div>
        <form id="pl-filter" onSubmit={apply}>
          <h3>색상</h3>
          <div className="sw">{page.colors.map((c, i) => (
            <Fragment key={c.colorCode}><input type="checkbox" className="tg" id={'sw' + i} checked={picked.color.includes(c.colorCode)} onChange={() => toggle('color', c.colorCode)} /><label htmlFor={'sw' + i} title={c.colorName} style={{ background: c.hexCode }}></label></Fragment>
          ))}</div>
          <h3>가격</h3>
          <PriceFilter value={picked.price} onChange={(price) => setPicked((old) => ({ ...old, price }))} bounds={page.priceBounds} />
          <h3><button type="button" className="pl-fold" onClick={() => setMatOpen(!matOpen)} aria-expanded={matOpen}>소재{!matOpen && picked.material.length > 0 && <small>{picked.material.length}개 선택</small>}<i aria-hidden="true"></i></button></h3>
          {matOpen && <div className="pl-opts">{page.materials.map((m, i) => (
            <Fragment key={m.materialCode}><input type="checkbox" className="tg" id={'mt' + i} checked={picked.material.includes(m.materialCode)} onChange={() => toggle('material', m.materialCode)} /><label htmlFor={'mt' + i}>{m.materialName}</label></Fragment>
          ))}</div>}
        </form>
        </div>
        <div className="flt-btns"><button type="submit" form="pl-filter" className="btn blk sm">적용</button></div>
        </div>
      </aside>
      <button type="button" className="pl-open" onClick={() => setOpen(true)} aria-haspopup="dialog" aria-expanded={open}
        aria-label={'필터' + (count > 0 ? ` ${count}개 적용 중` : '')}><FilterIcon /><span>필터</span>{count > 0 && <b>{count}</b>}</button>
    </>
  )
}
