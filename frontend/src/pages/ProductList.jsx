import { Fragment, useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import ProductCard from '../components/ProductCard.jsx'
import { useHoverMenu } from '../components/CategoryMenu.jsx'
import TopButton from '../components/TopButton.jsx'
import PriceFilter, { parsePrice, priceCode } from '../components/PriceFilter.jsx'

/**
 * 가운데 카테고리. 단계가 깊어도 두 줄을 넘지 않음
 *   윗줄(크게)  1단. 올리면 하위를 모두 펼침(2단 하나에 한 줄, 최하단은 가로로)
 *   아랫줄(작게) 1단을 골랐으면 그 2단들, 2단·최하단을 골랐으면 「2단 이름 | 전체 · 최하단들」
 */
function CategoryRows({ nav }) {
  const menu = useHoverMenu()
  const isOn = (n) => n.on || n.open
  const top = nav.find(isOn)
  const mid = top?.children.find(isOn)
  const opened = nav.find((n) => n.children.length > 0 && n.label === menu.open)
  const link = (n, on, label = n.label) => <Link key={label + n.url} to={n.url} className={on ? 'on' : undefined} aria-current={n.on && on ? 'page' : undefined}>{label}</Link>
  return (
    <nav className="pl-cats" aria-label="카테고리">
      <div className="pl-first" {...menu.area}>
        <div className="pl-row">{nav.map((n) => (
          <Link key={n.url} to={n.url} className={isOn(n) ? 'on' : undefined} aria-current={n.on ? 'page' : undefined}
            {...(n.children.length > 0 ? menu.item(n.label, 'pl-drop') : { onPointerEnter: () => menu.set(null, 90) })}>{n.label}</Link>
        ))}</div>
        {opened && <div className="pl-drop" id="pl-drop" {...menu.panel}><div className="pl-drop-in">{opened.children.map((g) => (
          <div key={g.url} className="pl-line">
            <Link to={g.url} className={'pl-line-t' + (isOn(g) ? ' on' : '')}>{g.label}</Link>
            <div>{g.children.map((n) => link(n, n.on))}</div>
          </div>
        ))}</div></div>}
      </div>
      {/* 하위 메뉴가 없어도(전체) 자리는 늘 둠: 고를 때 아래 상품이 밀리지 않게 */}
      <div className="pl-sub">
        {mid ? <><b>{mid.label}</b>{link(mid, mid.on, '전체')}{mid.children.map((n) => link(n, n.on))}</> : top?.children.map((n) => link(n, false))}
      </div>
    </nav>
  )
}

/** 서브비주얼에 쓸 1단 메뉴 이름과 경로. EXCLUSIVE > WOMEN·MEN > 카테고리 끝까지, 셋 다 없으면 BEST 또는 NEW */
function visualOf({ cond, path }) {
  const q = new URLSearchParams()
  const crumbs = []
  // 앞 단계 조건을 이어받는 주소 (WOMEN › 의류의 '의류'는 여성 의류)
  const add = (label, key, value) => { q.set(key, value); crumbs.push([label, '/products?' + q]) }
  if (cond.exclusive) add('EXCLUSIVE', 'exclusive', 'Y')
  if (cond.gender) add(cond.gender, 'gender', cond.gender)
  path.forEach((c) => add(c.categoryName, 'category', c.categoryCode))
  if (crumbs.length === 0) crumbs.push(cond.sort === 'popular' ? ['BEST', '/products?sort=popular'] : ['NEW', '/products'])
  return { title: crumbs[0][0], crumbs }
}

// 목록 안에서 조건만 바꾸는 이동(적용·조건 빼기·정렬·쪽): 맨 위로 올리지 않고 상품이 시작되는 곳에 맞춤
const IN_LIST = { inList: true }

/** 지금 조건 cond에서 change만 바꾼 목록 주소 (쪽은 처음으로) */
function listUrl(cond, change) {
  const c = { ...cond, ...change }
  const q = new URLSearchParams()
  for (const key of ['category', 'gender', 'exclusive']) if (c[key]) q.set(key, c[key])
  if (c.sort !== 'new') q.set('sort', c.sort)
  for (const key of ['color', 'material']) c[key].forEach((v) => q.append(key, v))
  if (c.price) q.set('price', c.price)
  return '/products' + (q.size ? '?' + q : '')
}

/** 걸린 조건 [이름, 그 조건만 뺀 주소] */
function appliedOf({ cond, colors, materials }) {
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

/** 거르기 아이콘 (슬라이더 두 줄) */
const FilterIcon = () => (
  <svg width="22" height="22" viewBox="0 0 22 22" fill="none" stroke="currentColor" strokeWidth="1.5" aria-hidden="true">
    <path d="M2 7h9M17 7h3M2 15h3M11 15h9" /><circle cx="14" cy="7" r="3" /><circle cx="8" cy="15" r="3" />
  </svg>
)

/**
 * 상품 목록. 거르기·정렬·쪽은 주소(?category=OUTER&color=BLACK&sort=low&page=2)에 두고 서버가 SQL로 거름.
 * 주소가 바뀌면 /api/products에 같은 조건으로 다시 물어봄 (주소를 복사해 보내면 같은 목록이 보임).
 */
export default function ProductList() {
  const { setCredits, setVisual } = useApp()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const qs = params.toString()
  const [page, setPage] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const inList = useLocation().state?.inList
  const barRef = useRef(null)
  // 성별·색상·가격·소재 모두 고른 뒤 [적용]
  const [picked, setPicked] = useState({ gender: '', color: [], price: { min: '', max: '' }, material: [] })
  // 거르기는 콘텐츠 바깥 왼쪽 여백에서 스크롤을 따라오는 리모컨. 여백이 모자란 1200px 미만에서만 [필터] 버튼으로 여는 패널
  const [filterOpen, setFilterOpen] = useState(false)
  const [matOpen, setMatOpen] = useState(false) // 소재는 접어 두고, 고른 소재가 있으면 펼침
  const closeRef = useRef(null)
  useTitle(page?.title ?? '상품')

  useEffect(() => { setFilterOpen(false) }, [qs])
  useEffect(() => {
    if (!filterOpen) return undefined
    // 패널이 열린 동안 뒤 화면은 스크롤하지 않음, Esc로 닫음
    const esc = (e) => { if (e.key === 'Escape') setFilterOpen(false) }
    window.addEventListener('keydown', esc)
    document.body.style.overflow = 'hidden'
    closeRef.current?.focus()
    // 창을 넓히면 옆 리모컨으로 돌아가므로 닫음
    const wide = window.matchMedia('(min-width:1200px)')
    const close = () => { if (wide.matches) setFilterOpen(false) }
    wide.addEventListener('change', close)
    return () => { window.removeEventListener('keydown', esc); wide.removeEventListener('change', close); document.body.style.overflow = '' }
  }, [filterOpen])

  useEffect(() => {
    let alive = true
    setLoading(true)
    api('/products' + (qs ? '?' + qs : ''))
      .then((r) => {
        if (!alive) return
        setPage(r.data)
        setCredits(r.photoCredits)
        setVisual(visualOf(r.data))
        setPicked({ gender: r.data.cond.gender ?? '', color: r.data.cond.color, price: parsePrice(r.data.cond.price), material: r.data.cond.material })
        setError(null)
        if (r.data.cond.material.length > 0) setMatOpen(true)
        if (!inList) window.scrollTo(0, 0)
        else requestAnimationFrame(() => {
          const bar = barRef.current
          if (!bar) return
          const y = bar.getBoundingClientRect().top + window.scrollY - parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--hd-s')) - 20
          if (window.scrollY > y) window.scrollTo({ top: y, behavior: 'instant' })
        })
      })
      .catch((e) => alive && setError(e.message))
      .finally(() => alive && setLoading(false))
    return () => { alive = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [qs, setCredits, setVisual])
  useEffect(() => () => setVisual(null), [setVisual])

  if (error) return <div className="wrap"><div className="msg err home-msg">{error}</div></div>
  if (!page) return <div className="wrap plp" />

  const cond = page.cond
  const toggle = (key, value) => setPicked((old) => ({
    ...old, [key]: old[key].includes(value) ? old[key].filter((v) => v !== value) : [...old[key], value],
  }))
  const apply = (e) => {
    e.preventDefault()
    setFilterOpen(false)
    navigate(listUrl(cond, { ...picked, price: priceCode(picked.price) }), { state: IN_LIST })
  }

  const applied = appliedOf(page)
  const filterCount = cond.color.length + cond.material.length + (cond.price ? 1 : 0)

  return (
    <div className="wrap plp">
      <CategoryRows nav={page.categoryNav} />

      <div className="pl-bar" ref={barRef}>
        <span className="pl-total">{page.total}개 상품</span>
        {applied.length > 0 && <div className="pl-applied" aria-label="적용한 조건">{applied.map(([label, to]) => <Link key={label} to={to} state={IN_LIST} aria-label={label + ' 조건 빼기'}>{label}<i aria-hidden="true">✕</i></Link>)}</div>}
        <div className="pl-sort">{page.sortLinks.map((l) => <Link key={l.url} to={l.url} state={IN_LIST} className={'srt' + (l.on ? ' on' : '')}>{l.label}</Link>)}</div>
      </div>

      <div className="pl-body">
      {filterOpen && <div className="pl-dim" onClick={() => setFilterOpen(false)} />}
      <aside className={'pl-side' + (filterOpen ? ' open' : '')} aria-label="상품 거르기" {...(filterOpen && { role: 'dialog', 'aria-modal': true })}>
        <div className="pl-box">
        <div className="pl-side-h"><b>필터</b>{filterCount > 0 && <i>{filterCount}</i>}{cond.filtered && <Link className="pl-reset" to={page.resetUrl} state={IN_LIST}>초기화</Link>}<button ref={closeRef} type="button" className="lnk-btn" onClick={() => setFilterOpen(false)}>닫기 ✕</button></div>
        <div className="pl-side-in">
        <h3>성별</h3>
        <div className="pl-opts pl-opts-g">{[['', '전체'], ['WOMEN', 'WOMEN'], ['MEN', 'MEN']].map(([v, label]) => (
          <Fragment key={label}><input type="radio" className="tg" name="gender" id={'gd' + v} form="pl-filter" checked={picked.gender === v} onChange={() => setPicked((old) => ({ ...old, gender: v }))} /><label htmlFor={'gd' + v}>{label}</label></Fragment>
        ))}</div>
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
      <section className={loading ? 'loading' : undefined} aria-label="상품">
        {page.items.length === 0
          ? <p className="empty">조건에 맞는 상품이 없습니다.</p>
          : <div className="pl-grid">{page.items.map((p) => <ProductCard key={p.productCode} p={p} list />)}</div>}
        {page.pageLinks.length > 0 && (
          <nav className="pager" aria-label="쪽">{page.pageLinks.map((l) => <Link key={l.url + l.label} to={l.url} state={IN_LIST} className={l.on ? 'on' : undefined}>{l.label}</Link>)}</nav>
        )}
      </section>

      </div>

      <TopButton />
      <button type="button" className="pl-open" onClick={() => setFilterOpen(true)} aria-haspopup="dialog" aria-expanded={filterOpen}
        aria-label={'필터' + (filterCount > 0 ? ` ${filterCount}개 적용 중` : '')}><FilterIcon /><span>필터</span>{filterCount > 0 && <b>{filterCount}</b>}</button>
    </div>
  )
}
