import { Fragment, useCallback, useEffect, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { dt, useBrandQuery } from './PartnerApp.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

const CHIPS = [['', '전체'], ['APPROVED', '승인'], ['PENDING', '검수 대기'], ['REJECTED', '반려'], ['REJECTED_ONCE', '반려 이력 있음']]
/** 판매 상태 이름. 검수를 통과하기 전에는 '판매중'이어도 팔리지 않으므로 그렇게 적음 */
export const statusNames = (inspectStatus) => [['ACTIVE', inspectStatus === 'APPROVED' ? '판매중' : '승인 후 판매'], ['PAUSED', '판매 중지'], ['ENDED', '판매 종료']]

/**
 * 상품 관리 (시안 partner-products.html): 검수 상태·옵션 재고·검수 이력, 판매 상태 변경, [수정].
 * 승인·반려는 운영자 페이지(/admin/products)에서.
 */
export default function PartnerProducts() {
  const q = useBrandQuery()
  const [params, setParams] = useSearchParams()
  const inspect = params.get('inspect') || ''
  const page = Number(params.get('page')) || 1
  const query = params.get('q') || ''
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const location = useLocation()
  const [notice, setNotice] = useState(location.state?.msg ?? null) // 등록하고 넘어온 문장
  const [search, setSearch] = useState(query)
  const [open, setOpen] = useState([]) // 재고·이력을 펼친 상품 코드
  const toggle = (code) => setOpen((l) => (l.includes(code) ? l.filter((c) => c !== code) : [...l, code]))

  const load = useCallback(() => api(q('/partner/products', { inspect, page, q: query })).then((d) => { setData(d); setError(null) })
    .catch((e) => setError(e.message)), [q, inspect, page, query])
  useEffect(() => { load() }, [load])

  const go = (next) => {
    const p = new URLSearchParams()
    Object.entries({ inspect, q: query, ...next }).forEach(([k, v]) => { if (v) p.set(k, v) })
    setParams(p)
  }

  const act = async (fn, done) => {
    setNotice(null)
    setError(null)
    try {
      await fn()
      setNotice(done)
    } catch (e) {
      setError(e.message)
    }
    await load()
  }

  const setStatus = ({ productCode: code, inspectStatus }, status) => act(() => api(`/partner/products/${code}/status`, { method: 'POST', body: { status } }),
    `${code} 판매 상태를 ${statusNames(inspectStatus).find(([v]) => v === status)[1]}(으)로 변경했습니다.`)

  return (
    <>
      <h1 className="pt">상품 관리 <Info>검수 승인을 받은 판매 중 상품은 판매 시작일시부터 고객에게 공개됩니다.</Info></h1>
      <div className="flt">
        <div className="chips">
          {CHIPS.map(([v, label]) => <button key={v} type="button" className={'chip' + (inspect === v ? ' on' : '')} onClick={() => go({ inspect: v, page: '' })}>{label}</button>)}
        </div>
        <form className="p-search" onSubmit={(e) => { e.preventDefault(); go({ q: search.trim(), page: '' }) }}>
          <input className="in sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="상품 코드·이름·품번" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
        <Link className="btn blk pp-new" to="/partner/products/new">+ 상품 등록</Link>
      </div>
      {notice && <div className="msg">{notice}</div>}
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="p-count sub">{data.total}개</p>
          <div className="tb-scroll">
            <table className="tb p-tb pp-tb">
              <Cols w={['pic', 98, 0, 104, 112, 150, 62, 124, 88]} />
              <thead><tr><th></th><th>상품 코드</th><th>상품</th><th>판매가</th><th>검수</th><th>판매 상태</th><th>재고</th><th>찜 · 리뷰</th><th></th></tr></thead>
              <tbody>
                {data.products.length === 0 && <tr><td colSpan="9" className="sub">상품이 없습니다.</td></tr>}
                {data.products.map((p) => { const on = open.includes(p.productCode); return (
                  <Fragment key={p.productCode}>
                  <tr className={on ? 'pp-on-r' : undefined}>
                    <td><div className="thumb sm"><div className="im" style={{ background: 'var(--surface)' }}><img src={p.imageUrl} alt={p.productName} loading="lazy" /></div></div></td>
                    <td>{p.productCode}<br /><small className={p.visible ? 'pp-on' : 'sub'}>{p.visible ? '노출 중' : '노출 전'}</small></td>
                    <td style={{ textAlign: 'left' }}>
                      <span className="pp-name" title={p.productName}><b>{p.brandNameEn}</b> {p.productName}</span><small>{p.categoryName} · {p.gender}</small>
                      <button type="button" className="pp-more" aria-expanded={on} onClick={() => toggle(p.productCode)}>옵션 재고 · 검수 이력<svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 6l4 4 4-4" /></svg></button>
                    </td>
                    <td>{won(p.salePrice)}{p.listPrice > p.salePrice && <><br /><s className="sub">{won(p.listPrice)}</s></>}</td>
                    <td>
                      <span className={'st st-' + p.inspectStatus}>{p.inspectText}</span>
                      {p.inspectApprovedAt && <><br /><small>{p.inspectApprovedAt.slice(0, 10)}</small></>}
                      {p.rejectedOnce && p.inspectStatus !== 'REJECTED' && <><br /><small className="sub">반려 이력 있음</small></>}
                    </td>
                    <td>
                      <select className="p-brand" value={p.status} onChange={(e) => setStatus(p, e.target.value)} aria-label="판매 상태">
                        {statusNames(p.inspectStatus).map(([v, label]) => <option key={v} value={v}>{label}</option>)}
                      </select>
                    </td>
                    <td>{p.totalStock}</td>
                    <td>♡ {p.likeCount} · 리뷰 {p.reviewCount}</td>
                    <td><Link className="btn sm" to={`/partner/products/${p.productCode}`}>수정</Link></td>
                  </tr>
                  {/* 상품 줄 안에서 펼치면 사진과 칸 너비가 움직여서 아래에 따로 한 줄 */}
                  {on && (
                    <tr className="ad-open pp-open"><td colSpan="9">
                      <div className="pp-d">
                        <table className="tb mini">
                          <thead><tr><th></th>{p.sizes.map((s) => <th key={s}>{s}</th>)}</tr></thead>
                          <tbody>
                            {p.stock.map((c) => (
                              <tr key={c.colorName}><th>{c.colorName}</th>
                                {c.cells.map((cell, i) => <td key={i} className={cell && !cell.active ? 'pp-off' : ''}>{cell ? cell.stockQty : '-'}{cell && !cell.active && <small> 중지</small>}</td>)}
                              </tr>
                            ))}
                          </tbody>
                        </table>
                        <ol className="ih">
                          {p.history.map((h, i) => <li key={i}>{dt(h.at)} <b>{h.actionText}</b> {h.actorText}{h.reason && <> · {h.reason}</>}</li>)}
                        </ol>
                      </div>
                    </td></tr>
                  )}
                  </Fragment>
                ) })}
              </tbody>
            </table>
          </div>
          {data.pages > 1 && (
            <div className="pager">
              {Array.from({ length: data.pages }, (_, i) => i + 1).map((n) => <button key={n} type="button" className={n === data.page ? 'on' : ''} onClick={() => go({ page: String(n) })}>{n}</button>)}
            </div>
          )}
        </>
      )}
    </>
  )
}
