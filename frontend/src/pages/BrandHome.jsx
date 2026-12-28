import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import BrandLike from '../components/BrandLike.jsx'
import ProductCard from '../components/ProductCard.jsx'
import NotFound from './NotFound.jsx'

const won = (n) => n.toLocaleString() + '원'

/** 배송비 한 줄: 기본 배송비 · 무료 배송 기준 · 지역 추가 */
function shippingText(s) {
  if (!s) return null
  const base = s.baseShippingFee === 0 ? '무료 배송' : `배송비 ${won(s.baseShippingFee)}` + (s.freeShippingMinAmount ? ` (${won(s.freeShippingMinAmount)} 이상 무료)` : '')
  const extra = s.jejuExtraFee || s.remoteExtraFee ? ` · 제주 ${won(s.jejuExtraFee)} · 도서산간 ${won(s.remoteExtraFee)} 추가` : ''
  return base + extra
}

/**
 * 브랜드관 (시안 brand.html): 배너(브랜드관 배너 이미지가 있는 브랜드만) · 브랜드 머리(로고 자리 글자·이름·소개·배송비·찜) ·
 * 카테고리(상품이 있는 카테고리만) · 정렬 · 상품 · 쪽. 카테고리·정렬·쪽은 주소에 두고 서버가 거름.
 */
export default function BrandHome() {
  const { brandId } = useParams()
  const { setCredits } = useApp()
  const [params] = useSearchParams()
  const qs = params.toString()
  const [d, setD] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(true)
  useTitle(d?.brand.brandNameEn ?? '브랜드')

  useEffect(() => {
    let alive = true
    setLoading(true)
    api(`/brands/${encodeURIComponent(brandId)}` + (qs ? '?' + qs : ''))
      .then((r) => { if (alive) { setD(r.data); setCredits(r.photoCredits); setError(null); window.scrollTo(0, 0) } })
      .catch((e) => alive && setError(e))
      .finally(() => alive && setLoading(false))
    return () => { alive = false }
  }, [brandId, qs, setCredits])

  if (error?.status === 404) return <NotFound />
  if (error) return <div className="wrap"><div className="msg err home-msg">{error.message}</div></div>
  if (!d) return <div className="wrap" />

  const b = d.brand
  const page = d.products
  const sort = page.cond.sort
  const catUrl = (code) => {
    const q = new URLSearchParams()
    if (code) q.set('category', code)
    if (sort && sort !== 'new') q.set('sort', sort)
    return `/brands/${b.brandId}` + (q.size ? '?' + q : '')
  }

  return (
    <div className={'bhome' + (loading ? ' loading' : '')}>
      {d.bannerUrl && (
        <section className="b-banner"><div className="im" style={{ background: 'var(--ink-2)' }}><img src={d.bannerUrl} alt="" /></div><div className="b-ban-tx"><b>{b.brandNameEn}</b></div></section>
      )}
      <div className="wrap">
        <div className="b-head">
          <div className="b-logo" aria-hidden="true">{b.logoUrl ? <img src={b.logoUrl} alt="" /> : b.initials}</div>
          <div className="b-tx">
            <h1>{b.brandNameEn}</h1>
            <p className="b-ko">{b.brandNameKo} · {b.typeName} 브랜드{d.sellerName && <> · 판매자 {d.sellerName}</>}</p>
            {b.description && <p>{b.description}</p>}
            {d.shipping && <p className="b-ship">{shippingText(d.shipping)}</p>}
          </div>
          <BrandLike key={b.brandId} brand={b} className="b-like" />
        </div>
        <div className="sortbar">
          <span className="b-cats">
            <Link to={catUrl(null)} className={'srt' + (!page.cond.category ? ' on' : '')}>전체 {d.productTotal}</Link>
            {d.categories.map((c) => (
              <Link key={c.categoryCode} to={catUrl(c.categoryCode)} className={'srt' + (page.cond.category === c.categoryCode ? ' on' : '')}>{c.categoryName} {c.productCount}</Link>
            ))}
          </span>
          <span className="r">{page.sortLinks.map((l) => <Link key={l.url} to={l.url} className={'srt' + (l.on ? ' on' : '')}>{l.label}</Link>)}</span>
        </div>
        {page.items.length === 0
          ? <p className="empty">지금 판매 중인 상품이 없습니다.</p>
          : <div className="grid g4">{page.items.map((p) => <ProductCard key={p.productCode} p={p} />)}</div>}
        {page.pageLinks.length > 0 && (
          <nav className="pager">{page.pageLinks.map((l) => <Link key={l.url + l.label} to={l.url} className={l.on ? 'on' : undefined}>{l.label}</Link>)}</nav>
        )}
      </div>
    </div>
  )
}
