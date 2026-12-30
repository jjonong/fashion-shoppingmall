import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { Pager } from './AdminApp.jsx'
import { State } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

export const SHEET_STATUS = { CALCULATED: '브랜드 확인 대기', CONFIRMED: '지급 대기', PAID: '지급 완료', HELD: '보류' }
export const month = (ym) => `${ym.slice(0, 4)}년 ${Number(ym.slice(4))}월`

/** 정산 목록: 모든 입점사의 정산서 */
export default function AdminSettlements() {
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const ym = params.get('ym') || ''
  const page = params.get('page') || '1'
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let alive = true
    api('/admin/settlements?' + new URLSearchParams({ status, ym, page })).then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [status, ym, page])

  const go = (n) => setParams(Object.fromEntries(Object.entries({ status, ym, ...n }).filter(([, v]) => v)))
  return (
    <>
      <h1 className="pt">정산 <Info>매월 1일에 지난달 구매 확정분을 집계합니다.<br />브랜드 대표 관리자가 확정하면 지급할 수 있습니다.</Info></h1>
      <div className="flt">
        <div className="chips">{[['', '전체'], ...Object.entries(SHEET_STATUS)].map(([v, l]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v })}>{l}</button>)}</div>
        <select className="p-brand" value={ym} onChange={(e) => go({ ym: e.target.value })} aria-label="정산 월">
          <option value="">모든 달</option>
          {data?.months.map((m) => <option key={m} value={m}>{month(m)}</option>)}
        </select>
      </div>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="p-count sub">{won(data.count)}건 · 정산 금액 합계 {won(data.total)}원</p>
          <div className="tb-scroll">
            <table className="tb p-tb">
              <Cols w={[108, 0, 100, 92, 104, 190, 110, 92, 84]} />
              <thead><tr><th>정산 월</th><th>입점사</th><th className="r">상품 금액</th><th className="r">수수료</th><th className="r">정산 금액</th><th>상태</th><th>지급 예정일</th><th>세금계산서</th><th></th></tr></thead>
              <tbody>
                {data.rows.length === 0 && <tr><td colSpan="9" className="sub">정산서가 없습니다.</td></tr>}
                {data.rows.map((s) => (
                  <tr key={s.sellerId + s.settleYm}>
                    <td>{month(s.settleYm)}</td>
                    <td>{s.sellerName}<br /><small>{s.sellerId}</small></td>
                    <td className="r">{won(s.productAmount)}</td>
                    <td className="r">{won(s.commissionAmount)}</td>
                    <td className="r"><b>{won(s.settleAmount)}</b></td>
                    <td><State code={s.status}>{s.status === 'HELD' ? '보류' : SHEET_STATUS[s.status]}</State>{s.holdReason && <><br /><small>{s.holdReason}</small></>}</td>
                    <td>{s.payoutAt ? <>{s.payoutAt.slice(0, 10)}<br /><small>지급함</small></> : <>{s.payDueDate}{s.payDueDate < data.today && <><br /><b className="pp-warn">지남</b></>}</>}</td>
                    <td>{s.taxInvoiceNo ? '발행' : '-'}</td>
                    <td><Link className="btn sm" to={`/admin/settlements/${s.sellerId}/${s.settleYm}`}>보기</Link></td>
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
