import { useState } from 'react'
import '../styles/brand-mark.css'

/** 영문명 낱말 첫 글자 2개 (ATELIER NOON → AN). 서버 BrandService.initials와 같은 규칙 */
const initials = (name) => {
  const w = (name || '').trim().split(/\s+/).filter(Boolean)
  return (w.length > 1 ? w[0][0] + w[1][0] : (w[0] || '').slice(0, 2)).toUpperCase()
}

/** 브랜드 로고 한 칸. 로고가 없거나 불러오지 못하면 영문명 첫 글자 */
export default function BrandMark({ name, logo, size = 32 }) {
  const [lost, setLost] = useState(null) // 불러오지 못한 주소
  const own = /^\/(?!\/)/.test(logo || '') && lost !== logo
  return <span className={'bm' + (own ? ' bm-img' : '')} style={{ '--s': size + 'px' }} title={name || undefined}>{own ? <img src={logo} alt={name || ''} onError={() => setLost(logo)} /> : initials(name)}</span>
}

/** 입점사 한 곳의 브랜드들: 로고 3개까지, 더 있으면 +n */
export function BrandMarks({ brands }) {
  if (!brands?.length) return '-'
  const rest = brands.slice(3)
  return <span className="bm-l">{brands.slice(0, 3).map((b) => <BrandMark key={b.brandId} name={b.brandNameEn} logo={b.logoUrl} />)}{rest.length > 0 && <small title={rest.map((b) => b.brandNameEn).join(', ')}>+{rest.length}</small>}</span>
}
