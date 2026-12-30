import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import AddressForm from '../components/AddressForm.jsx'
import GuestLayout from '../components/GuestLayout.jsx'
import MyLayout from '../components/MyLayout.jsx'
import MyOrderRow, { confirmPurchase } from '../components/MyOrderRow.jsx'
import { orderPaths } from '../orderPaths.js'

// 주문 상세: 브랜드별 상품 + 출고(배송 추적), 결제 내역(원장)·취소 상세, 금액, 배송지
const at = (s) => (s ? s.replace('T', ' ').slice(0, 16) : '')
const short = (s) => (s ? s.replace('T', ' ').slice(5, 16) : '')

/** @param guest 비회원 주문 조회 (이 브라우저에서 주문했거나 주문 번호 + 비밀번호로 연 주문) */
export default function MyOrder({ guest = false }) {
  const Wrap = guest ? GuestLayout : MyLayout
  const { orderNo } = useParams()
  const { member, setCredits } = useApp()
  const navigate = useNavigate()
  const [v, setV] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const [sel, setSel] = useState([]) // 취소할 상품으로 고른 주문 상세 번호
  const [editing, setEditing] = useState(false) // 배송지 변경 칸을 엶
  useTitle('주문 상세')

  const load = () => api((guest ? '/guest/orders/' : '/my/orders/') + orderNo).then((r) => { setV(r.data); setCredits(r.photoCredits) })
  useEffect(() => {
    if (guest) {
      load().catch((e) => (e.status === 403 ? navigate('/login?tab=guest', { replace: true }) : setError(e.message)))
      return
    }
    if (member === undefined) return
    if (member === null) {
      navigate('/login?redirect=' + encodeURIComponent('/mypage/orders/' + orderNo), { replace: true })
      return
    }
    load().catch((e) => setError(e.message))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member, orderNo])

  const confirm = async (no, i) => {
    if (busy) return
    setBusy(true)
    setMsg(null)
    try {
      const text = await confirmPurchase(api, no, i)
      if (text) { setMsg({ ok: true, text }); await load() }
    } catch (e) {
      setMsg({ ok: false, text: e.message })
    } finally {
      setBusy(false)
    }
  }

  const changeAddress = async (body) => {
    if (busy) return
    setBusy(true)
    setMsg(null)
    try {
      const r = await api(`/my/orders/${orderNo}/delivery`, { method: 'POST', body })
      setEditing(false)
      setMsg({ ok: true, text: r.message })
    } catch (e) {
      setMsg({ ok: false, text: e.message })
    }
    window.scrollTo(0, 0) // 문장은 맨 위에 보임
    try { await load() } catch (e) { setMsg({ ok: false, text: e.message }) }
    setBusy(false)
  }

  if (error) return <Wrap><div className="msg err" role="alert">{error}</div>{!guest && <p><Link className="lnk" to="/mypage/orders">주문 내역으로</Link></p>}</Wrap>
  if (!v) return <Wrap />
  const cancellable = v.groups.flatMap((g) => g.items).filter((i) => i.canCancel).map((i) => i.itemNo)

  return (
    <Wrap summary={v.summary}>
      <h1 className="pt">주문 상세 <small>{v.orderNo} · {at(v.orderedAt)}</small></h1>
      {v.statusText && (
        <div className="msg" role="status">
          {v.statusText === '주문 취소' ? (v.cancels.length > 0 ? '전체 취소된 주문입니다. 환불 내역은 아래 취소 상세에서 확인해 주세요.' : '결제 전에 취소된 주문입니다.') : <>{v.statusText} 중인 주문입니다. <Link className="lnk" to={'/order/complete/' + v.orderNo}>{v.vaccount ? '입금 안내 보기' : '결제하기'}</Link></>}
        </div>
      )}
      {msg && <div className={'msg' + (msg.ok ? '' : ' err')} role="status">{msg.text}</div>}

      {cancellable.length > 0 && (
        <div className="od-cancel">
          <label className="cl-ck"><input type="checkbox" checked={sel.length === cancellable.length}
            onChange={() => setSel(sel.length === cancellable.length ? [] : cancellable)} /> 취소할 수 있는 상품 전체 선택</label>
          <span className="sub">출고 전인 상품만 선택할 수 있습니다. (주문 접수·상품 준비 중)</span>
          <button type="button" className="btn sm" disabled={sel.length === 0}
            onClick={() => navigate(orderPaths(guest).cancelNew(v.orderNo, sel.join(',')))}>선택 상품 취소{sel.length > 0 && ` (${sel.length})`}</button>
        </div>
      )}
      {v.groups.map((g) => (
        <div className="bgrp" key={g.brandId}>
          <div className="bgrp-h"><b>{g.brandNameEn}</b>{g.brandNameKo && <span>{g.brandNameKo}</span>}</div>
          {g.items.map((i) => <MyOrderRow key={i.itemNo} orderNo={v.orderNo} i={i} onConfirm={confirm} busy={busy} guest={guest}
            pick={cancellable.length > 0 ? { checked: sel.includes(i.itemNo), onChange: () => setSel(sel.includes(i.itemNo) ? sel.filter((n) => n !== i.itemNo) : [...sel, i.itemNo]) } : undefined} />)}
          <div className="bgrp-f">
            <div>배송비 <b>{g.shippingFee > 0 ? won(g.shippingFee) + '원' : '무료'}</b></div>
            {g.shipments.map((s) => <Shipment key={s.shipmentNo} s={s} many={g.shipments.length > 1} items={g.items} />)}
          </div>
        </div>
      ))}

      <div className="two-col eq">
        <section className="box"><h3>결제 내역</h3>
          <table className="tb">
            <thead><tr><th>구분</th><th>일시</th><th className="r">금액</th></tr></thead>
            <tbody>
              {v.ledger.length === 0 && <tr><td colSpan="3">완료된 결제가 없습니다.</td></tr>}
              {v.ledger.map((l, k) => (
                <tr key={k}><td>{l.label}</td><td>{at(l.at)}</td><td className="r">{l.waiting ? '(입금 대기) ' : ''}{l.amount < 0 ? '−' + won(-l.amount) : won(l.amount)}원</td></tr>
              ))}
              <tr className="sum"><td colSpan="2">남은 결제 금액</td><td className="r">{won(v.remainAmount)}원</td></tr>
            </tbody>
          </table>
          <table className="tb kv my-amt">
            <tbody>
              <tr><th>상품 금액</th><td className="r">{won(v.productAmount)}원</td></tr>
              {v.discountAmount > 0 && <tr><th>쿠폰 할인</th><td className="r">−{won(v.discountAmount)}원</td></tr>}
              {v.pointAmount > 0 && <tr><th>포인트 사용</th><td className="r">−{won(v.pointAmount)}P</td></tr>}
              <tr><th>배송비</th><td className="r">{won(v.shippingFee)}원</td></tr>
              <tr className="sum"><th>결제 금액</th><td className="r">{won(v.payAmount)}원</td></tr>
              {v.earnPoint > 0 && <tr><th>적립 예정 포인트</th><td className="r">{won(v.earnPoint)}P <small>(구매 확정 때)</small></td></tr>}
            </tbody>
          </table>
        </section>
        <section className="box"><h3>취소 상세</h3>
          {v.cancels.length === 0 ? <p className="sub">취소한 상품이 없습니다.</p> : v.cancels.map((c, k) => (
            <table className="tb kv" key={k}>
              <tbody>
                {c.lines.map((l, n) => (
                  <tr key={n}><th>{l.productName} <small>{l.quantity}개</small></th>
                    <td>{won(l.cancelAmount)}원
                      {[l.pointRefund > 0 && `포인트 ${won(l.pointRefund)}P 환원`, l.shippingRefund > 0 && `배송비 ${won(l.shippingRefund)}원 환불`,
                        l.shippingDeduct > 0 && `배송비 ${won(l.shippingDeduct)}원 차감`, l.couponDeduct > 0 && `쿠폰 할인 ${won(l.couponDeduct)}원 차감`]
                        .filter(Boolean).map((t) => <small key={t} className="my-sub">{t}</small>)}
                    </td></tr>
                ))}
                <tr><th>환불</th><td><b>{won(c.amount)}원</b> · {c.refundText} · {at(c.at)}</td></tr>
                {c.reasonText && <tr><th>취소 사유</th><td>{c.reasonText}</td></tr>}
              </tbody>
            </table>
          ))}
        </section>
      </div>

      {v.vaccount && (
        <section className="box"><h3>입금 계좌</h3>
          <table className="tb kv"><tbody>
            <tr><th>은행 · 계좌</th><td>{v.vaccount.bankName} {v.vaccount.accountNo}</td></tr>
            <tr><th>입금 기한</th><td>{at(v.vaccount.depositDueAt)}</td></tr>
          </tbody></table>
        </section>
      )}
      {v.delivery && (
        <section className="box"><h3>배송지</h3>
          <table className="tb kv"><tbody>
            <tr><th>받는 분</th><td>{v.delivery.recipientName}{v.delivery.phone && ' · ' + v.delivery.phone}</td></tr>
            <tr><th>주소</th><td>({v.delivery.zipcode}) {v.delivery.address1} {v.delivery.address2}</td></tr>
            {v.delivery.deliveryRequest && <tr><th>배송 요청사항</th><td>{v.delivery.deliveryRequest}</td></tr>}
            {v.delivery.changedAt && <tr><th>마지막 변경</th><td>{at(v.delivery.changedAt)}</td></tr>}
          </tbody></table>
          {v.delivery.changeable && !editing && <p className="my-back"><button type="button" className="btn sm" onClick={() => setEditing(true)}>배송지 변경</button></p>}
          {v.delivery.changeable && editing && <AddressForm now={v.delivery} saved={!guest} busy={busy} onSubmit={changeAddress} onClose={() => setEditing(false)} />}
        </section>
      )}
      <p className="my-back">{guest ? <Link className="btn" to={orderPaths(true).claims(v.orderNo)}>취소 · 반품 · 교환 내역</Link> : <Link className="btn" to="/mypage/orders">주문 내역으로</Link>}</p>
    </Wrap>
  )
}

// 출고 한 건: 송장이 있으면 접어 둔 배송 추적, 없으면 출고 준비 안내
function Shipment({ s, many, items }) {
  const names = many ? items.filter((i) => s.itemNos.includes(i.itemNo)).map((i) => i.productName).join(', ') : null
  const head = (
    <span>
      {names && <span className="my-ship-items">{names} · </span>}
      {s.carrierName ? <>{s.carrierName} {s.invoiceNo} · </> : null}
      <b>{s.statusText}</b>{s.deliveredAt && ' ' + at(s.deliveredAt)}
      {!s.carrierName && s.plannedShipDate && ` · 발송 예정 ${s.plannedShipDate}`}
    </span>
  )
  if (s.tracking.length === 0) return <div className="my-ship">{head}</div>
  return (
    <details className="acc trk my-ship">
      <summary>{head} <span className="lnk">배송 조회</span></summary>
      <ol>{s.tracking.map((t, k) => <li key={k}><b>{t.eventText}</b> {short(t.eventAt)}{t.location && ' · ' + t.location}{t.message && ' · ' + t.message}</li>)}</ol>
    </details>
  )
}
