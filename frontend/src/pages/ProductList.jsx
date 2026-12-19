import { Fragment, useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import ProductCard from '../components/ProductCard.jsx'
import PriceFilter, { parsePrice, priceCode } from '../components/PriceFilter.jsx'

/** 카테고리 한 칸: 이름을 누르면 그 카테고리로 이동, ＋/−는 이동 없이 하위를 펼치고 접음 */
function CategoryItem({ node }) {
  const [open, setOpen] = useState(node.open)
  useEffect(() => setOpen(node.open), [node.open, node.url])
  const hasChildren = node.children.length > 0
  return (
    <li>
      <div className="cat-row">
        <Link to={node.url} className={node.on ? 'on' : undefined}>{node.label}</Link>
        {hasChildren && <button type="button" className="cat-tg" onClick={() => setOpen(!open)} aria-expanded={open} aria-label={`${node.label} 하위 카테고리 ${open ? '접기' : '펼치기'}`}>{open ? '−' : '+'}</button>}
      </div>
      {hasChildren && open && <ul>{node.children.map((c) => <CategoryItem key={c.url} node={c} />)}</ul>}
    </li>
  )
}

/**
 * 상품 목록. 거르기·정렬·쪽은 주소(?category=OUTER&color=BLACK&sort=low&page=2)에 두고 서버가 SQL로 거름.
 * 주소가 바뀌면 /api/products에 같은 조건으로 다시 물어봄 (주소를 복사해 보내면 같은 목록이 보임).
 */
export default function ProductList() {
  const { setCredits } = useApp()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const qs = params.toString()
  const [page, setPage] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  // 색상·소재(여러 개)와 가격 범위는 고른 뒤 [적용]
  const [picked, setPicked] = useState({ color: [], price: { min: '', max: '' }, material: [] })
  // 좁은 화면(1024px 이하): 왼쪽 거르기를 [필터] 버튼으로 여는 전체 화면 패널로
  const [filterOpen, setFilterOpen] = useState(false)
  useTitle(page?.title ?? '상품')

  useEffect(() => { setFilterOpen(false) }, [qs])
  useEffect(() => {
    if (!filterOpen) return
    // 패널이 열린 동안 뒤 화면은 스크롤하지 않음, 창을 넓히면 패널을 닫음
    const wide = window.matchMedia('(min-width: 1025px)')
    const close = () => { if (wide.matches) setFilterOpen(false) }
    wide.addEventListener('change', close)
    document.body.style.overflow = 'hidden'
    return () => { wide.removeEventListener('change', close); document.body.style.overflow = '' }
  }, [filterOpen])

  useEffect(() => {
    let alive = true
    setLoading(true)
    api('/products' + (qs ? '?' + qs : ''))
      .then((r) => {
        if (!alive) return
        setPage(r.data)
        setCredits(r.photoCredits)
        setPicked({ color: r.data.cond.color, price: parsePrice(r.data.cond.price), material: r.data.cond.material })
        setError(null)
        window.scrollTo(0, 0)
      })
      .catch((e) => alive && setError(e.message))
      .finally(() => alive && setLoading(false))
    return () => { alive = false }
  }, [qs, setCredits])

  if (error) return <div className="wrap"><div className="msg err home-msg">{error}</div></div>
  if (!page) return <div className="wrap list" />

  const cond = page.cond
  const toggle = (key, value) => setPicked((old) => ({
    ...old, [key]: old[key].includes(value) ? old[key].filter((v) => v !== value) : [...old[key], value],
  }))
  const apply = (e) => {
    e.preventDefault()
    const q = new URLSearchParams()
    if (cond.category) q.set('category', cond.category)
    if (cond.gender) q.set('gender', cond.gender)
    if (cond.exclusive) q.set('exclusive', cond.exclusive)
    if (cond.sort !== 'new') q.set('sort', cond.sort)
    for (const key of ['color', 'material']) picked[key].forEach((v) => q.append(key, v))
    const price = priceCode(picked.price)
    if (price) q.set('price', price)
    navigate('/products' + (q.size ? '?' + q : ''))
  }

  const filterCount = cond.color.length + cond.material.length + (cond.price ? 1 : 0)

  return (
    <div className="wrap list">
      <aside className={'lnb' + (filterOpen ? ' open' : '')} aria-label="상품 거르기">
        <div className="lnb-h"><b>필터</b><button type="button" className="lnk-btn" onClick={() => setFilterOpen(false)}>닫기 ✕</button></div>
        <h3>CATEGORY</h3>
        <ul className="cat-nav">{page.categoryNav.map((n) => <CategoryItem key={n.url} node={n} />)}</ul>
        <h3>성별</h3>
        <div className="chips">{page.genderLinks.map((l) => <Link key={l.url} to={l.url} className={'chip' + (l.on ? ' on' : '')}>{l.label}</Link>)}</div>
        <form onSubmit={apply}>
          <h3>색상</h3>
          <div className="sw">{page.colors.map((c, i) => (
            <Fragment key={c.colorCode}><input type="checkbox" className="tg" id={'sw' + i} checked={picked.color.includes(c.colorCode)} onChange={() => toggle('color', c.colorCode)} /><label htmlFor={'sw' + i} title={c.colorName} style={{ background: c.hexCode }}></label></Fragment>
          ))}</div>
          <h3>가격</h3>
          <PriceFilter value={picked.price} onChange={(price) => setPicked((old) => ({ ...old, price }))} bounds={page.priceBounds} presets={page.prices} />
          <h3>소재</h3>
          <div className="chips">{page.materials.map((m, i) => (
            <Fragment key={m.materialCode}><input type="checkbox" className="tg" id={'mt' + i} checked={picked.material.includes(m.materialCode)} onChange={() => toggle('material', m.materialCode)} /><label htmlFor={'mt' + i} className="chip">{m.materialName}</label></Fragment>
          ))}</div>
          <div className="flt-btns"><button type="submit" className="btn blk sm">적용</button>{cond.filtered && <Link className="btn sm" to={page.resetUrl}>초기화</Link>}</div>
        </form>
      </aside>
      <section className={'list-main' + (loading ? ' loading' : '')}>
        <div className="crumb"><Link to="/">HOME</Link>{page.path.map((c) => <Fragment key={c.categoryCode}> › <Link to={'/products?category=' + c.categoryCode}>{c.categoryName}</Link></Fragment>)}</div>
        <h1 className="pt">{page.title} <small>{page.total}개 상품</small></h1>
        <div className="sortbar">
          <button type="button" className="btn sm flt-open" onClick={() => setFilterOpen(true)}>필터{filterCount > 0 && <> {filterCount}</>}</button>
          {page.sortLinks.map((l) => <Link key={l.url} to={l.url} className={'srt' + (l.on ? ' on' : '')}>{l.label}</Link>)}</div>
        {page.items.length === 0
          ? <p className="empty">조건에 맞는 상품이 없습니다.</p>
          : <div className="grid g4">{page.items.map((p) => <ProductCard key={p.productCode} p={p} />)}</div>}
        {page.pageLinks.length > 0 && (
          <nav className="pager">{page.pageLinks.map((l) => <Link key={l.url + l.label} to={l.url} className={l.on ? 'on' : undefined}>{l.label}</Link>)}</nav>
        )}
      </section>
    </div>
  )
}
