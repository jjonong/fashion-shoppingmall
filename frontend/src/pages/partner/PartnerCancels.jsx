import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'
import { dt, useBrandQuery } from './PartnerApp.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

/**
 * 취소 신청 (시안 partner-claims.html의 취소 부분): 상품 준비중에 들어온 고객 취소 신청을 승인(환불·재고 복원) 또는 거부(사유는 고객에게 보임).
 * 반품·교환은 PartnerClaims.
 */
export default function PartnerCancels() {
  const q = useBrandQuery()
  const [status, setStatus] = useState('REQUESTED')
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)

  const load = useCallback(() => api(q('/partner/cancels', { status })).then(setData).catch((e) => setError(e.message)), [q, status])
  useEffect(() => { load() }, [load])

  const act = async (fn, done) => {
    setNotice(null)
    setError(null)
    try {
      const r = await fn()
      setNotice(done(r))
    } catch (e) {
      setError(e.message)
    }
    await load()
  }

  return (
    <>
      <h1 className="pt">취소 · 반품 · 교환 <Info>상품 준비 중인 상품이 포함된 취소 신청만 표시됩니다. 주문 접수 상태의 상품만 신청한 경우 즉시 취소됩니다. 취소 승인은 송장 등록 전까지만 가능합니다.</Info></h1>
      <div className="flt">
        <div className="chips">
          <button type="button" className={'chip' + (status === 'REQUESTED' ? ' on' : '')} onClick={() => setStatus('REQUESTED')}>취소 승인 대기</button>
          <button type="button" className={'chip' + (status === 'ALL' ? ' on' : '')} onClick={() => setStatus('ALL')}>취소 신청 전체</button>
          <Link className="chip" to="/partner/claims">반품 · 교환</Link>
        </div>
      </div>
      {notice && <div className="msg">{notice}</div>}
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
        <p className="sub p-count">{data.requests.length}건</p>
        <div className="tb-scroll">
          <table className="tb p-tb">
            <Cols w={[162, 0, 200, 180, 200]} />
            <thead><tr><th>신청</th><th>상품</th><th>사유</th><th>상태</th><th>처리</th></tr></thead>
            <tbody>
              {data.requests.length === 0 && <tr><td colSpan={5}>{status === 'REQUESTED' ? '처리할 취소 신청이 없습니다.' : '취소 신청이 없습니다.'}</td></tr>}
              {data.requests.map((c) => <CancelRow key={c.orderNo + '-' + c.cancelRequestNo} c={c} act={act} />)}
            </tbody>
          </table>
        </div>
        </>
      )}
    </>
  )
}

function CancelRow({ c, act }) {
  const [rejecting, setRejecting] = useState(false)
  const [reason, setReason] = useState('')
  const base = `/partner/cancels/${c.orderNo}/${c.cancelRequestNo}`
  return (
    <tr>
      <td>{c.orderNo}-{c.cancelRequestNo}<br /><small>{dt(c.createdAt)} · {c.requesterName}</small></td>
      <td style={{ textAlign: 'left' }}>
        <b className="p-bn">{c.brandNameEn}</b>
        {c.items.map((i) => <div key={i.itemNo} className="p-item">{i.productName} ({i.option}) × {i.quantity} <small>· {i.itemStatusName}</small></div>)}
        <small className="sub">상품 금액 {won(c.amount)}원 (쿠폰·포인트·배송비는 승인할 때 계산)</small>
      </td>
      <td style={{ textAlign: 'left' }}>{c.reasonName}{c.reason && <><br /><small>{c.reason}</small></>}</td>
      <td>
        <span className={'st st-' + c.status}>{c.statusName}</span>
        {c.closedAt && <><br /><small>{dt(c.closedAt)}</small></>}
        {c.rejectReason && <><br /><small>{c.rejectReason}</small></>}
      </td>
      <td style={{ textAlign: 'left' }}>
        {c.status === 'REQUESTED' && !rejecting && (
          <div className="p-acts">
            <button type="button" className="btn sm blk" onClick={() => act(() => api(base + '/approve', { method: 'POST' }),
              (r) => `${c.orderNo} 취소를 승인했습니다. 환불 ${won(r.refundAmount)}원${r.pointRefund ? ` · 포인트 ${won(r.pointRefund)}P 환원` : ''}, 재고를 복원했습니다.`)}>승인 (환불)</button>
            <button type="button" className="btn sm" onClick={() => setRejecting(true)}>거부</button>
          </div>
        )}
        {rejecting && (
          <form className="p-reject" onSubmit={(e) => { e.preventDefault(); act(() => api(base + '/reject', { method: 'POST', body: { reason } }), () => `${c.orderNo} 취소 신청을 거부했습니다.`) }}>
            <textarea className="in" rows={2} maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="거부 사유 (고객에게 공개됩니다. 예: 이미 출고되었습니다. 상품 수령 후 반품을 신청해 주십시오.)" autoFocus />
            <button type="submit" className="btn sm blk" disabled={!reason.trim()}>거부하기</button>
            <button type="button" className="btn sm" onClick={() => setRejecting(false)}>닫기</button>
          </form>
        )}
      </td>
    </tr>
  )
}
