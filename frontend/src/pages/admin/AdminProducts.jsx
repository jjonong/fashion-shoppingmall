import { useEffect, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'

const CHIPS = [['', '검수 대기'], ['REJECTED', '반려'], ['APPROVED', '승인'], ['ALL', '전체']]

/** 상품 검수 목록: 검수 대기는 오래 기다린 순 */
export default function AdminProducts() {
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const q = params.get('q') || ''
  const page = params.get('page') || '1'
  const location = useLocation()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [search, setSearch] = useState(q)

  useEffect(() => {
    let alive = true
    api('/admin/products?' + new URLSearchParams({ status, q, page })).then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [status, q, page])

  const go = (n) => setParams(Object.fromEntries(Object.entries({ status, q, ...n }).filter(([, v]) => v)))
  return (
    <>
      <h1 className="pt">상품 검수</h1>
      <div className="flt">
        <div className="chips">{CHIPS.map(([v, l]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v })}>{l}</button>)}</div>
        <form className="p-search" onSubmit={(e) => { e.preventDefault(); go({ q: search.trim() }) }}>
          <input className="in sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="상품 코드·이름·품번·브랜드" aria-label="상품 찾기" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
      </div>
      {location.state?.msg && <div className="msg">{location.state.msg}</div>}
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="p-count sub">{won(data.total)}개</p>
          <div className="tb-scroll">
            <table className="tb p-tb">
              <thead><tr><th></th><th>상품</th><th>브랜드</th><th>판매가</th><th>검수 요청</th><th>판매 시작</th><th>검수</th><th></th></tr></thead>
              <tbody>
                {data.rows.length === 0 && <tr><td colSpan="8" className="sub">상품이 없습니다.</td></tr>}
                {data.rows.map(({ row: r, inspectText, imageUrl }) => (
                  <tr key={r.productCode}>
                    <td><div className="thumb sm"><div className="im"><img src={imageUrl} alt="" loading="lazy" /></div></div></td>
                    <td className="ad-l">{r.productName}<br /><small>{r.productCode} · {r.categoryName}</small></td>
                    <td>{r.brandNameEn}<br /><small>{r.sellerName}</small></td>
                    <td>{won(r.salePrice)}</td>
                    <td>{at(r.requestedAt)}{r.rejectCount > 0 && <><br /><small>반려 {r.rejectCount}번</small></>}</td>
                    <td>{at(r.saleStartedAt)}</td>
                    <td><span className={'st st-' + r.inspectStatus}>{inspectText}</span></td>
                    <td><Link className="btn sm" to={`/admin/products/${r.productCode}`}>{r.inspectStatus === 'PENDING' ? '검수' : '보기'}</Link></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
