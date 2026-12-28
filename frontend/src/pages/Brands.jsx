import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import BrandLike from '../components/BrandLike.jsx'

const TYPES = [[null, '전체'], ['DESIGNER', '디자이너'], ['IMPORT', '수입'], ['OWN', '자체']]
const LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('')

/** 브랜드 목록 (시안 brands.html): 유형 칩 · A~Z 바로가기 · 브랜드 줄(로고·이름·소개·상품 미리 보기·찜) */
export default function Brands() {
  const { setCredits } = useApp()
  const [params] = useSearchParams()
  const type = params.get('type')
  const [d, setD] = useState(null)
  const [error, setError] = useState(null)
  useTitle('브랜드')

  useEffect(() => {
    let alive = true
    api('/brands' + (type ? '?type=' + encodeURIComponent(type) : ''))
      .then((r) => { if (alive) { setD(r.data); setCredits(r.photoCredits); setError(null) } })
      .catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [type, setCredits])

  if (error) return <div className="wrap"><div className="msg err home-msg">{error}</div></div>
  if (!d) return <div className="wrap" />

  // 글자마다 그 글자로 시작하는 첫 브랜드에 바로가기 자리
  const first = {}
  d.brands.forEach((r) => {
    const ch = r.brand.brandNameEn.charAt(0).toUpperCase()
    if (!first[ch]) first[ch] = r.brand.brandId
  })

  return (
    <div className="wrap blist">
      <h2 className="pt">{d.total}개 입점 브랜드</h2>
      <div className="flt">
        <div className="chips">{TYPES.map(([v, label]) => (
          <Link key={label} to={v ? '/brands?type=' + v : '/brands'} className={'chip' + (d.type === v ? ' on' : '')}>{label}</Link>
        ))}</div>
        <div className="az">{LETTERS.map((ch) => first[ch]
          ? <a key={ch} href={'#az-' + ch} onClick={(e) => { e.preventDefault(); document.getElementById('az-' + ch)?.scrollIntoView({ behavior: 'smooth' }) }}>{ch}</a>
          : <span key={ch}>{ch}</span>)}</div>
      </div>
      {d.brands.length === 0 && <p className="empty">이 유형의 브랜드가 없습니다.</p>}
      {d.brands.map((r) => {
        const b = r.brand
        const ch = b.brandNameEn.charAt(0).toUpperCase()
        return (
          <div key={b.brandId} className="brow" id={first[ch] === b.brandId ? 'az-' + ch : undefined}>
            <Link to={'/brands/' + b.brandId} className="b-logo" data-cursor="VIEW" data-cursor-tone="dark" aria-hidden="true" tabIndex={-1}>{b.logoUrl ? <img src={b.logoUrl} alt="" /> : b.initials}</Link>
            <Link to={'/brands/' + b.brandId} className="brow-n" data-cursor="VIEW" data-cursor-tone="dark"><b>{b.brandNameEn}</b><span>{b.brandNameKo} · {b.typeName} · 상품 {r.productCount}</span><small>{b.description}</small></Link>
            <div className="brow-p">{r.preview.map((p) => (
              <Link key={p.productCode} to={'/products/' + p.productCode} title={p.productName}>
                <div className="im" style={{ background: p.bgColor ?? 'var(--surface)' }}><img src={p.imageUrl} alt={p.productName} loading="lazy" /></div>
              </Link>
            ))}</div>
            <BrandLike brand={b} />
          </div>
        )
      })}
    </div>
  )
}
