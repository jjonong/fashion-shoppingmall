import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import GuestAccount from '../components/GuestAccount.jsx'
import GuestLayout from '../components/GuestLayout.jsx'
import MyLayout from '../components/MyLayout.jsx'
import { orderPaths } from '../orderPaths.js'
import TossWidget from '../components/TossWidget.jsx'

// 취소·반품·교환 내역: 반품·교환 신청(진행 단계·처리 기록, 철회·배송비 결제·회수 송장) + 주문 취소 신청
const day = (s) => (s ? s.slice(0, 10) : '')
const time = (s) => (s ? s.slice(5, 16).replace('T', ' ') : '')
const FLOW = { RETURN: ['REQUESTED', 'COLLECTING', 'COLLECTED', 'COMPLETED'], EXCHANGE: ['REQUESTED', 'COLLECTING', 'COLLECTED', 'RESHIPPING', 'COMPLETED'] }
const STEP = { REQUESTED: '신청', COLLECTING: '회수 중', COLLECTED: '검수', RESHIPPING: '재배송', COMPLETED: '완료' }

/** @param guest 비회원 주문 한 건의 내역 (/guest/claims?order=) */
export default function MyClaims({ guest = false }) {
  const Wrap = guest ? GuestLayout : MyLayout
  const paths = orderPaths(guest)
  const [params] = useSearchParams()
  const orderNo = params.get('order')
  const { member, setCredits } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [v, setV] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(location.state?.message ? { ok: !location.state.error, text: location.state.message } : null)
  const [busy, setBusy] = useState(false)
  const [paying, setPaying] = useState(null) // 배송비를 결제할 신청 키
  const [invoiceFor, setInvoiceFor] = useState(null)
  const [inv, setInv] = useState({ carrierCode: '', invoiceNo: '' })
  const widget = useRef(null)
  useTitle('취소 · 반품 · 교환')

  const load = () => api('/my/claims' + (guest ? '?order=' + encodeURIComponent(orderNo ?? '') : '')).then((r) => { setV(r.data); setCredits(r.photoCredits) })
  useEffect(() => {
    if (member === undefined) return
    if (!guest && member === null) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname), { replace: true })
      return
    }
    load().catch((e) => (guest && e.status === 401 ? navigate('/login?tab=guest', { replace: true }) : setError(e.message)))
    // 돌아온 문장은 한 번만 (새로 고침하면 사라짐)
    if (location.state?.message) navigate(location.pathname + location.search, { replace: true, state: null })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member])

  const act = async (fn) => {
    if (busy) return
    setBusy(true)
    setMsg(null)
    try {
      const text = await fn()
      if (text) setMsg({ ok: true, text })
      await load()
      return true
    } catch (e) {
      setMsg({ ok: false, text: e.message })
      return false
    } finally {
      setBusy(false)
    }
  }
  const withdraw = (c) => act(async () => {
    if (!window.confirm(`${c.typeText} 신청을 철회할까요?`)) return null
    const r = await api(`/my/claims/${c.orderNo}/${c.claimNo}/withdraw`, { method: 'POST', body: {} })
    setPaying(null)
    return `${c.typeText} 신청을 철회했습니다.` + (r.refunded > 0 ? ` 결제한 배송비 ${won(r.refunded)}원을 결제 취소했습니다.` : '')
  })
  const pay = (c) => act(async () => {
    const start = await api(`/my/claims/${c.orderNo}/${c.claimNo}/payment`, { method: 'POST', body: { payMethod: await widget.current.pick() } })
    await widget.current.pay(start, { success: '/claim/success' + (guest ? '?guest=' + c.orderNo : ''), fail: '/claim/fail' + (guest ? '?guest=' + c.orderNo : '') })
    return null
  })
  const withdrawCancel = (r) => act(async () => {
    if (!window.confirm('취소 신청을 철회할까요? 상품은 그대로 배송됩니다.')) return null
    await api(`/my/cancels/${r.orderNo}/${r.cancelRequestNo}/withdraw`, { method: 'POST', body: {} })
    return '취소 신청을 철회했습니다.'
  })
  const saveAccount = (path) => (refundAccount) => act(async () => {
    await api(path + '/refund-account', { method: 'POST', body: { refundAccount } })
    return '환불 계좌를 저장했습니다.'
  })
  const saveInvoice = (c) => act(async () => {
    await api(`/my/claims/${c.orderNo}/${c.claimNo}/invoice`, { method: 'POST', body: inv })
    setInvoiceFor(null)
    return '회수 송장을 저장했습니다.'
  })

  if (error) return <Wrap><div className="msg err" role="alert">{error}</div></Wrap>
  if (!v) return <Wrap />

  return (
    <Wrap summary={v.summary}>
      <h1 className="pt">취소 · 반품 · 교환 <small>{v.claims.length + v.cancels.length}건</small></h1>
      {msg && <div className={'msg' + (msg.ok ? '' : ' err')} role="status">{msg.text}</div>}
      <p className="sub cl-guide">주문 취소는 출고 전 상품, 반품·교환은 배송 완료 상품에서 주문 상세의 버튼으로 신청합니다. 브랜드가 승인하기 전까지 철회할 수 있습니다.</p>
      {v.claims.length + v.cancels.length === 0 && <div className="my-empty">취소·반품·교환 내역이 없습니다.</div>}

      {v.claims.map((c) => {
        const key = c.orderNo + '-' + c.claimNo
        const flow = FLOW[c.claimType]
        const at = flow.indexOf(c.status)
        return (
          <div className="orow cl" key={key}>
            <div className="orow-h"><b>{day(c.createdAt)}</b> <span className={'cl-type ' + c.claimType}>{c.typeText}</span> <Link to={paths.order(c.orderNo)}>{c.orderNo}</Link>
              <span className="r"><b className={c.feeWaiting || c.status === 'REJECTED' ? 'cl-warn' : undefined}>{c.statusText}</b></span>
            </div>
            {at >= 0 && (
              <ol className="cl-flow">{flow.map((s, k) => <li key={s} className={k < at || c.status === 'COMPLETED' ? 'done' : k === at ? 'on' : undefined}>{STEP[s]}</li>)}</ol>
            )}
            {c.lines.map((l) => (
              <div className="row" key={l.itemNo}>
                <Link to={'/products/' + l.productCode} className="thumb"><div className="im"><img src={l.imageUrl} alt={l.productName} loading="lazy" /></div></Link>
                <div className="row-tx"><div className="c-brand">{c.brandNameEn}</div><Link to={'/products/' + l.productCode}>{l.productName}</Link>
                  <div className="opt-tx">{l.option} · {l.quantity}개{l.exchangeOption && <> → <b>{l.exchangeOption}</b></>}</div>
                </div>
                <div className="row-st">{l.acceptedQuantity != null && <small>승인 {l.acceptedQuantity}개</small>}</div>
                <div className="row-pr">{c.refundAmount > 0 && <b>{won(c.refundAmount)}원 환불</b>}</div>
              </div>
            ))}
            <table className="tb kv cl-kv"><tbody>
              <tr><th>사유</th><td>{c.reasonText} <small className="sub">({c.faultText})</small></td></tr>
              {c.feeText && <tr><th>배송비</th><td>{c.feeText}</td></tr>}
              <tr><th>회수</th><td>{c.pickupText}{c.invoiceNo && <> · {c.carrierName} {c.invoiceNo}</>}</td></tr>
              {c.accountReason && <GuestAccount row={c} banks={v.banks} busy={busy} onSave={saveAccount(`/my/claims/${c.orderNo}/${c.claimNo}`)} />}
              {c.rejectReason && <tr><th>거부 사유</th><td className="cl-warn">{c.rejectReason}</td></tr>}
            </tbody></table>
            {invoiceFor === key && (
              <div className="cl-inv">
                <select value={inv.carrierCode} onChange={(e) => setInv({ ...inv, carrierCode: e.target.value })}>
                  <option value="">택배사</option>
                  {v.carriers.map((x) => <option key={x.code} value={x.code}>{x.name}</option>)}
                </select>
                <input className="in sm" value={inv.invoiceNo} inputMode="numeric" maxLength={30} onChange={(e) => setInv({ ...inv, invoiceNo: e.target.value.replace(/[^\d-]/g, '') })} placeholder="송장 번호" />
                <button type="button" className="btn sm blk" disabled={busy} onClick={() => saveInvoice(c)}>저장</button>
                <button type="button" className="btn sm" onClick={() => setInvoiceFor(null)}>닫기</button>
              </div>
            )}
            {paying === key && (
              <div className="cl-pay">
                <TossWidget ref={widget} clientKey={v.toss.clientKey} customerKey={v.toss.customerKey} amount={c.fee} />
                <button type="button" className="btn blk" disabled={busy} onClick={() => pay(c)}>{won(c.fee)}원 결제하기</button>
              </div>
            )}
            {(c.canWithdraw || c.canPay || c.canInvoice) && (
              <div className="acts cl-acts">
                {c.canPay && paying !== key && <button type="button" className="btn sm blk" onClick={() => setPaying(key)}>배송비 결제</button>}
                {c.canInvoice && invoiceFor !== key && (
                  <button type="button" className="btn sm" onClick={() => { setInvoiceFor(key); setInv({ carrierCode: '', invoiceNo: '' }) }}>{c.invoiceNo ? '송장 고치기' : '회수 송장 입력'}</button>
                )}
                {c.canWithdraw && <button type="button" className="btn sm" disabled={busy} onClick={() => withdraw(c)}>신청 철회</button>}
              </div>
            )}
            {c.steps.length > 0 && (
              <details className="acc cl-steps"><summary>처리 기록 {c.steps.length}건</summary>
                <div className="tl">{c.steps.map((s, k) => <div key={k}><span>{time(s.at)}</span><b>{s.statusText}</b><small>{s.actorText}{s.reason && ' · ' + s.reason}</small></div>)}</div>
              </details>
            )}
          </div>
        )
      })}

      {v.cancels.map((r) => (
        <div className="orow cl" key={'c' + r.orderNo + '-' + r.cancelRequestNo}>
          <div className="orow-h"><b>{day(r.createdAt)}</b> <span className="cl-type CANCEL">취소</span> <Link to={paths.order(r.orderNo)}>{r.orderNo}</Link>
            <span className="r"><b className={r.status === 'REJECTED' ? 'cl-warn' : undefined}>{r.statusText}</b></span>
          </div>
          {r.lines.map((l) => (
            <div className="row" key={l.itemNo}>
              <Link to={'/products/' + l.productCode} className="thumb"><div className="im"><img src={l.imageUrl} alt={l.productName} loading="lazy" /></div></Link>
              <div className="row-tx"><div className="c-brand">{r.brandNameEn}</div><Link to={'/products/' + l.productCode}>{l.productName}</Link>
                <div className="opt-tx">{l.option} · {l.quantity}개</div>
              </div>
              <div className="row-st" /><div className="row-pr" />
            </div>
          ))}
          <table className="tb kv cl-kv"><tbody>
            <tr><th>사유</th><td>{r.reasonText}</td></tr>
            {(r.refundAmount > 0 || r.pointRefund > 0) && (
              <tr><th>환불</th><td><b>{won(r.refundAmount)}원</b>{r.pointRefund > 0 && <> · 포인트 {won(r.pointRefund)}P 환원</>}</td></tr>
            )}
            {r.accountReason && <GuestAccount row={r} banks={v.banks} busy={busy} onSave={saveAccount(`/my/cancels/${r.orderNo}/${r.cancelRequestNo}`)} />}
            {r.rejectReason && <tr><th>거부 사유</th><td className="cl-warn">{r.rejectReason}</td></tr>}
          </tbody></table>
          {r.canWithdraw && (
            <div className="acts cl-acts"><button type="button" className="btn sm" disabled={busy} onClick={() => withdrawCancel(r)}>취소 신청 철회</button></div>
          )}
        </div>
      ))}
    </Wrap>
  )
}
