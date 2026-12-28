import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import ProductCard from '../components/ProductCard.jsx'
import RecentPanel from '../components/RecentPanel.jsx'
import { useHoverMenu } from '../components/CategoryMenu.jsx'
import FilterPanel, { Applied, IN_LIST, appliedOf, scrollToBar } from '../components/FilterPanel.jsx'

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
  useTitle(page?.title ?? '상품')

  useEffect(() => {
    let alive = true
    setLoading(true)
    api('/products' + (qs ? '?' + qs : ''))
      .then((r) => {
        if (!alive) return
        setPage(r.data)
        setCredits(r.photoCredits)
        setVisual(visualOf(r.data))
        setError(null)
        if (!inList) window.scrollTo(0, 0)
        else scrollToBar(barRef)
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
  const applied = appliedOf(page)
  const filterCount = cond.color.length + cond.material.length + (cond.price ? 1 : 0)

  return (
    <div className="wrap plp">
      <CategoryRows nav={page.categoryNav} />

      <div className="pl-bar" ref={barRef}>
        <span className="pl-total">{page.total}개 상품</span>
        <Applied list={applied} />
        <div className="pl-sort">{page.sortLinks.map((l) => <Link key={l.url} to={l.url} state={IN_LIST} className={'srt' + (l.on ? ' on' : '')}>{l.label}</Link>)}</div>
      </div>

      <div className="pl-body">
      <FilterPanel page={page} count={filterCount} resetUrl={cond.filtered ? page.resetUrl : null} onApply={(url) => navigate(url, { state: IN_LIST })} />
      <section className={loading ? 'loading' : undefined} aria-label="상품">
        {page.items.length === 0
          ? <p className="empty">조건에 맞는 상품이 없습니다.</p>
          : <div className="pl-grid">{page.items.map((p) => <ProductCard key={p.productCode} p={p} list />)}</div>}
        {page.pageLinks.length > 0 && (
          <nav className="pager" aria-label="쪽">{page.pageLinks.map((l) => <Link key={l.url + l.label} to={l.url} state={IN_LIST} className={l.on ? 'on' : undefined}>{l.label}</Link>)}</nav>
        )}
      </section>
      <RecentPanel />
      </div>
    </div>
  )
}
