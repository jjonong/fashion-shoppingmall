import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { dt, useBrandQuery, usePartner } from './PartnerApp.jsx'

const CHIPS = [['', '전체'], ['APPROVED', '승인'], ['PENDING', '검수 대기'], ['REJECTED', '반려'], ['REJECTED_ONCE', '반려 이력 있음']]
const STATUS = [['ACTIVE', '판매중'], ['PAUSED', '판매 중지'], ['ENDED', '판매 종료']]

/**
 * 상품 관리 (시안 partner-products.html): 검수 상태·옵션 재고·검수 이력, 판매 상태 바꾸기, [수정].
 * 운영자 페이지가 없어 검수 대기 상품에는 연습용 [운영자 승인]·[반려] 버튼.
 */
export default function PartnerProducts() {
  const { demo } = usePartner()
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
  const [rejecting, setRejecting] = useState(null) // 반려 사유를 적는 상품 코드
  const [reason, setReason] = useState('')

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

  const setStatus = (code, status) => act(() => api(`/partner/products/${code}/status`, { method: 'POST', body: { status } }),
    `${code} 판매 상태를 ${STATUS.find(([v]) => v === status)[1]}(으)로 바꿨습니다.`)
  const approve = (code) => act(() => api(`/partner/products/${code}/demo-inspect`, { method: 'POST', body: { approve: true } }),
    `${code} 검수를 승인했습니다(연습용 운영자 처리). 판매 시작일시부터 고객에게 보입니다.`)
  const reject = (code) => act(async () => {
    await api(`/partner/products/${code}/demo-inspect`, { method: 'POST', body: { approve: false, reason } })
    setRejecting(null)
    setReason('')
  }, `${code} 검수를 반려했습니다(연습용 운영자 처리).`)

  return (
    <>
      <h1 className="pt">상품 관리</h1>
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
          <p className="p-count sub">{data.total}개 · 검수 승인 + 판매중 + 판매 시작일시가 지나야 고객에게 보입니다</p>
          <div className="tb-scroll">
            <table className="tb p-tb pp-tb">
              <thead><tr><th></th><th>상품 코드</th><th>상품</th><th>판매가</th><th>검수</th><th>판매 상태</th><th>재고</th><th>찜 · 리뷰</th><th></th></tr></thead>
              <tbody>
                {data.products.length === 0 && <tr><td colSpan="9" className="sub">상품이 없습니다.</td></tr>}
                {data.products.map((p) => (
                  <tr key={p.productCode}>
                    <td><div className="thumb sm"><div className="im" style={{ background: '#eee' }}><img src={p.imageUrl} alt={p.productName} loading="lazy" /></div></div></td>
                    <td>{p.productCode}<br /><small className={p.visible ? 'pp-on' : 'sub'}>{p.visible ? '노출 중' : '노출 전'}</small></td>
                    <td style={{ textAlign: 'left' }}>
                      <b>{p.brandNameEn}</b> {p.productName}<br /><small>{p.categoryName} · {p.gender}</small>
                      <details className="acc sm">
                        <summary>옵션 재고 · 검수 이력</summary>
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
                      </details>
                    </td>
                    <td>{won(p.salePrice)}{p.listPrice > p.salePrice && <><br /><s className="sub">{won(p.listPrice)}</s></>}</td>
                    <td>
                      <span className={'st st-' + p.inspectStatus}>{p.inspectText}</span>
                      {p.inspectApprovedAt && <><br /><small>{p.inspectApprovedAt.slice(0, 10)}</small></>}
                      {p.rejectedOnce && p.inspectStatus !== 'REJECTED' && <><br /><small className="sub">반려 이력 있음</small></>}
                      {demo && p.inspectStatus === 'PENDING' && (
                        <div className="pp-demo">
                          <small className="sub">연습용 운영자 검수</small>
                          {rejecting === p.productCode ? (
                            <div className="p-reject">
                              <textarea className="in" rows="2" maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="반려 사유 (브랜드 화면에 보임)" />
                              <div className="p-acts">
                                <button type="button" className="btn sm blk" onClick={() => reject(p.productCode)}>반려</button>
                                <button type="button" className="btn sm" onClick={() => setRejecting(null)}>닫기</button>
                              </div>
                            </div>
                          ) : (
                            <div className="p-acts">
                              <button type="button" className="btn sm blk" onClick={() => approve(p.productCode)}>승인</button>
                              <button type="button" className="btn sm" onClick={() => { setRejecting(p.productCode); setReason('') }}>반려</button>
                            </div>
                          )}
                        </div>
                      )}
                    </td>
                    <td>
                      <select className="p-brand" value={p.status} onChange={(e) => setStatus(p.productCode, e.target.value)} aria-label="판매 상태">
                        {STATUS.map(([v, label]) => <option key={v} value={v}>{label}</option>)}
                      </select>
                    </td>
                    <td>{p.totalStock}</td>
                    <td>♡ {p.likeCount} · 리뷰 {p.reviewCount}</td>
                    <td><Link className="btn sm" to={`/partner/products/${p.productCode}`}>수정</Link></td>
                  </tr>
                ))}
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
