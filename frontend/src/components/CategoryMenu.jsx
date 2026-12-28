import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { api } from '../api.js'
import { menuPhoto } from './menuPhotos.js'

/**
 * 마우스를 올리면 열리는 메뉴의 열림 상태. 스쳐 지나갈 때 번쩍이지 않게 조금 기다렸다 열고, 비스듬히 내려가도 닫히지 않게 조금 기다렸다 닫음.
 * 손가락(터치)은 올리기가 없으므로 누르면 그대로 이동. 화면을 옮기면 닫힘.
 */
export function useHoverMenu() {
  const [open, setOpen] = useState(null)
  const timer = useRef(0)
  const location = useLocation()
  const set = useCallback((key, wait = 0) => {
    clearTimeout(timer.current)
    if (wait) timer.current = setTimeout(() => setOpen(key), wait)
    else setOpen(key)
  }, [])
  useEffect(() => { set(null) }, [location, set])
  useEffect(() => () => clearTimeout(timer.current), [])
  const mouse = (fn) => (e) => { if (e.pointerType === 'mouse' && window.matchMedia('(min-width:1025px)').matches) fn() }
  return {
    open,
    set,
    /** 메뉴 글자에 붙임: 올리면 열림, 키보드는 ↓로 열고 첫 줄로 들어감 */
    item: (key, panelId) => ({
      onPointerEnter: mouse(() => set(key, 90)),
      onKeyDown: (e) => {
        if (e.key !== 'ArrowDown' || !window.matchMedia('(min-width:1025px)').matches) return
        e.preventDefault()
        set(key)
        setTimeout(() => document.querySelector(`#${panelId} a`)?.focus(), 60)
      },
      'aria-expanded': open === key,
    }),
    /** 글자와 펼침을 함께 감싼 칸에 붙임 */
    area: {
      onPointerLeave: mouse(() => set(null, 180)),
      onKeyDown: (e) => { if (e.key === 'Escape') set(null) },
      onBlur: (e) => { if (e.relatedTarget && !e.currentTarget.contains(e.relatedTarget)) set(null) },
    },
    panel: { onPointerEnter: mouse(() => clearTimeout(timer.current)) },
  }
}

/** 2단 제목 + 그 아래 최하단 목록 (한 단에 하나씩) */
export function CategoryColumns({ groups, urlOf = (n) => n.url }) {
  return (
    <div className="cm-cols">{groups.map((g) => (
      <div key={g.url}>
        <Link className={'cm-t' + (g.on || g.open ? ' on' : '')} to={urlOf(g)}>{g.label}</Link>
        <ul>{g.children.map((c) => <li key={c.url}><Link className={c.on ? 'on' : undefined} to={urlOf(c)}>{c.label}</Link></li>)}</ul>
      </div>
    ))}</div>
  )
}

// 헤더 메뉴에 쓸 카테고리·브랜드는 처음 올릴 때 한 번만 받아 둠
let menuData = null
const loadMenu = () => {
  menuData ??= Promise.all([api('/products'), api('/brands')])
    .then(([p, b]) => ({ cats: p.data.categoryNav.filter((n) => n.children.length > 0), brands: b.data.brands.map((r) => r.brand) }))
    .catch((e) => { menuData = null; throw e })
  return menuData
}

const BRAND_TYPES = [['', '전체 브랜드'], ['?type=DESIGNER', '디자이너'], ['?type=IMPORT', '수입'], ['?type=OWN', '자체']]

/** 헤더 메뉴의 펼침. query = 그 메뉴의 조건(gender=WOMEN 등), 카테고리를 고르면 조건이 이어짐. brand면 브랜드 목록. open이 false면 위로 올라가며 닫히는 중 */
export function MegaMenu({ id, menu, open, ...area }) {
  const [data, setData] = useState(null)
  const [cat, setCat] = useState(0)
  useEffect(() => {
    let alive = true
    loadMenu().then((d) => { if (alive) setData(d) }).catch(() => {})
    return () => { alive = false }
  }, [])
  useEffect(() => { setCat(0) }, [menu])
  if (!data) return null
  const urlOf = (n) => n.url + (menu.query ? '&' + menu.query : '')
  // 오른쪽 사진: 왼쪽에서 가리킨 분류의 사진 (누르면 그 분류로)
  const pics = menu.brand
    ? BRAND_TYPES.map(([q, label]) => ({ to: '/brands' + q, label, src: menuPhoto(menu.label, q.replace('?type=', '')) }))
    : data.cats.map((c) => ({ to: urlOf(c), label: c.label, src: menuPhoto(menu.label, new URLSearchParams(c.url.split('?')[1]).get('category')) }))
  const pic = pics[cat] ?? pics[0]
  return (
    <div className={'mega' + (open ? ' mega-show' : '')} id={id} inert={!open} {...area}><div className="mega-bg"><div className="wrap mega-in">
      {menu.brand
        ? <div className="mega-l">{BRAND_TYPES.map(([q, label], i) => <Link key={q} to={'/brands' + q} className={i === cat ? 'on' : undefined} onPointerEnter={() => setCat(i)} onFocus={() => setCat(i)}>{label}</Link>)}</div>
        : <div className="mega-l">
          <Link to={menu.to}>{menu.label} 전체</Link>
          {data.cats.map((c, i) => <Link key={c.url} to={urlOf(c)} className={i === cat ? 'on' : undefined} onPointerEnter={() => setCat(i)} onFocus={() => setCat(i)}>{c.label}</Link>)}
        </div>}
      {/* 모든 분류의 목록을 같은 자리에 겹쳐 두고 고른 것만 보임: 높이가 늘 가장 긴 분류에 맞아 메뉴·사진 크기가 그대로 */}
      <div className="mega-c">
        {data.cats.map((c, i) => <div key={c.url} className={!menu.brand && i === cat ? 'on' : undefined}><CategoryColumns groups={c.children} urlOf={urlOf} /></div>)}
        {menu.brand && <div className="on"><div className="mega-b">{data.brands.map((b) => <Link key={b.brandId} to={'/brands/' + b.brandId}><b>{b.brandNameEn}</b><span>{b.brandNameKo}</span></Link>)}</div></div>}
      </div>
      {pic.src && <Link key={menu.label} className="mega-pic" to={pic.to}>
        {/* 네 장을 겹쳐 두고 고른 것만 보이게: 바꿀 때 빈칸이 깜빡이지 않음 */}
        {pics.map((p) => p.src && <img key={p.to} className={p === pic ? 'on' : undefined} src={p.src} alt="" />)}
        <span>{pic.label}</span>
      </Link>}
    </div></div></div>
  )
}
