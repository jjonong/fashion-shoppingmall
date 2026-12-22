import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import ProductCard from '../components/ProductCard.jsx'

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
 * 검색 결과 (시안 search.html): 큰 검색창 · 연관 검색어 · 결과 수 · 정렬 · 상품 · 쪽.
 * 정렬·쪽 주소(서버가 만듦)에는 in이 없어 검색 기록이 남지 않음. 받은 뒤 주소의 in은 지워 새로 고침해도 다시 남기지 않음.
 */
export default function Search() {
  const { setCredits } = useApp()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const qs = params.toString()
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
  return (
    <div className={'wrap srch' + (loading ? ' loading' : '')}>
      <form className="sq" role="search" onSubmit={submit}>
        <input type="search" value={q} onChange={(e) => setQ(e.target.value)} maxLength={50} placeholder="브랜드, 상품, 소재, 색상을 검색하세요" aria-label="검색어" />
        <button type="submit" className="btn blk">검색</button>
      </form>
      {error && <div className="msg err">{error}</div>}
      {res && res.related.length > 0 && (
        <div className="flt"><span className="sub">연관 검색어</span>
          {res.related.map((k) => <Link key={k} className="chip" to={searchUrl(k, 'RELATED')}>{k}</Link>)}</div>
      )}
      {res && !res.keyword && <h1 className="pt">검색</h1>}
      {page && (
        <>
          <h1 className="pt">{page.title} <small>상품 {page.total.toLocaleString()}개 · 상품 이름·브랜드·카테고리·소재·색상에서 찾음</small></h1>
          {page.total > 0 && <div className="sortbar">{page.sortLinks.map((l) => <Link key={l.url} to={l.url} className={'srt' + (l.on ? ' on' : '')}>{l.label}</Link>)}</div>}
          {page.total === 0
            ? <p className="empty">‘{res.keyword}’에 맞는 상품이 없습니다. 낱말을 줄이거나 다른 말로 찾아 보세요.</p>
            : <div className="grid g5">{page.items.map((p) => <ProductCard key={p.productCode} p={p} />)}</div>}
          {page.pageLinks.length > 0 && (
            <nav className="pager">{page.pageLinks.map((l) => <Link key={l.url + l.label} to={l.url} className={l.on ? 'on' : undefined}>{l.label}</Link>)}</nav>
          )}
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
