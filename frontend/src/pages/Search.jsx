import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import ProductCard from '../components/ProductCard.jsx'
import RecentPanel from '../components/RecentPanel.jsx'
import FilterPanel, { Applied, IN_LIST, appliedOf, listUrl, scrollToBar } from '../components/FilterPanel.jsx'

/** 검색 화면 주소: 새로 검색할 때만 in(TYPED/RELATED/POPULAR)을 붙여 서버가 검색 기록을 남김 */
// 같은 새 검색 주소를 곧바로 다시 부르면(개발 모드 StrictMode의 두 번 실행 등) 두 번째는 in을 빼고 보내 검색 기록이 한 번만 남게
let lastLogged = { qs: null, at: 0 }
function requestQuery(params) {
  const qs = params.toString()
  if (!params.has('in')) return qs
  if (lastLogged.qs === qs && Date.now() - lastLogged.at < 3000) {
    const next = new URLSearchParams(params)
    next.delete('in')
    return next.toString()
  }
  lastLogged = { qs, at: Date.now() }
  return qs
}

export const searchUrl = (q, input = 'TYPED') => '/search?q=' + encodeURIComponent(q.trim()) + '&in=' + input

/**
 * 검색 결과 (시안 search.html): 큰 검색창 · 연관 검색어 · 거르기(상품 목록과 같은 리모컨 + 카테고리) · 결과 수 · 정렬 · 상품 · 쪽.
 * 거르기는 이 검색어 안에서만이고, 새로 검색하면 풀림.
 * 정렬·쪽 주소(서버가 만듦)에는 in이 없어 검색 기록이 남지 않음. 받은 뒤 주소의 in은 지워 새로 고침해도 다시 남기지 않음.
 */
export default function Search() {
  const { setCredits } = useApp()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const qs = params.toString()
  const inList = useLocation().state?.inList
  const barRef = useRef(null)
  const [res, setRes] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(true)
  const [q, setQ] = useState(params.get('q') ?? '')
  useTitle(res?.keyword ? `‘${res.keyword}’ 검색` : '검색')

  useEffect(() => { setQ(params.get('q') ?? '') }, [params])
  useEffect(() => {
    let alive = true
    setLoading(true)
    const query = requestQuery(params)
    api('/search' + (query ? '?' + query : ''))
      .then((r) => {
        if (!alive) return
        setRes(r.data)
        setCredits(r.photoCredits)
        setError(null)
        if (params.has('in')) {
          const next = new URLSearchParams(params)
          next.delete('in')
          navigate('/search?' + next, { replace: true })
        } else if (inList) {
          scrollToBar(barRef)
        } else {
          window.scrollTo(0, 0)
        }
      })
      .catch((e) => alive && setError(e.message))
      .finally(() => alive && setLoading(false))
    return () => { alive = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [qs, setCredits])

  const submit = (e) => {
    e.preventDefault()
    if (q.trim()) navigate(searchUrl(q))
  }

  const page = res?.page
  const cond = page?.cond
  const applied = page ? [
    ...(cond.category ? [[res.categories.find((c) => c.categoryCode === cond.category)?.categoryName ?? page.path.at(-1)?.categoryName ?? cond.category, listUrl(cond, { category: '' })]] : []),
    ...(cond.gender ? [[cond.gender, listUrl(cond, { gender: '' })]] : []),
    ...appliedOf(page),
  ] : []
  const resetUrl = applied.length > 0 ? listUrl(cond, { category: '', gender: '', color: [], material: [], price: '' }) : null
  const found = res?.categories.length > 0 // 거르기 전에 검색어에 맞는 상품이 있는지
  return (
    <div className={'wrap srch' + (found ? ' plp' : '')}>
      <form className="sq" role="search" onSubmit={submit}>
        <input type="search" value={q} onChange={(e) => setQ(e.target.value)} maxLength={50} placeholder="브랜드, 상품, 소재, 색상을 검색하세요" aria-label="검색어" />
        <button type="submit" className="btn blk">검색</button>
      </form>
      {error && <div className="msg err">{error}</div>}
      {res && res.related.length > 0 && (
        <div className="flt"><span className="sub">연관 검색어</span>
          {res.related.map((k) => <Link key={k} className="chip" to={searchUrl(k, 'RELATED')}>{k}</Link>)}</div>
      )}

      {page && (
        <>
          <h2 className="pt">{page.title} <small>상품 {page.total.toLocaleString()}개 · 상품 이름·브랜드·카테고리·소재·색상에서 찾음</small></h2>
          {!found && <p className="empty">‘{res.keyword}’에 대한 검색 결과가 없습니다.<br />검색어를 줄이거나 다른 키워드로 검색해 보세요.</p>}
          {found && <>
            <div className="pl-bar" ref={barRef}>
              <Applied list={applied} />
              <div className="pl-sort">{page.sortLinks.map((l) => <Link key={l.url} to={l.url} state={IN_LIST} className={'srt' + (l.on ? ' on' : '')}>{l.label}</Link>)}</div>
            </div>
            <div className="pl-body">
              <FilterPanel page={page} count={applied.length} resetUrl={resetUrl} categories={res.categories} onApply={(url) => navigate(url, { state: IN_LIST })} />
              <section className={loading ? 'loading' : undefined} aria-label="상품">
                {page.total === 0
                  ? <p className="empty">선택한 조건에 맞는 상품이 없습니다. <Link to={resetUrl} state={IN_LIST}><u>필터 초기화</u></Link></p>
                  : <div className="pl-grid">{page.items.map((p) => <ProductCard key={p.productCode} p={p} list />)}</div>}
                {page.pageLinks.length > 0 && (
                  <nav className="pager" aria-label="쪽">{page.pageLinks.map((l) => <Link key={l.url + l.label} to={l.url} state={IN_LIST} className={l.on ? 'on' : undefined}>{l.label}</Link>)}</nav>
                )}
              </section>
              <RecentPanel />
            </div>
          </>}
        </>
      )}
      {res && res.popular.length > 0 && (
        <section className="srch-pop">
          <h2 className="sub">인기 검색어</h2>
          <ol>{res.popular.map((k, i) => <li key={k}><Link to={searchUrl(k, 'POPULAR')}><b>{i + 1}</b>{k}</Link></li>)}</ol>
        </section>
      )}
    </div>
  )
}
