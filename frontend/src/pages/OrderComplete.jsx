import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import { orderPaths } from '../orderPaths.js'
import TossWidget from '../components/TossWidget.jsx'
import OrderSteps from '../components/OrderSteps.jsx'

// 주문 결과: 결제 완료면 주문 완료, 가상계좌면 입금 안내, 결제 대기(창을 닫음·실패)면 다시 결제 또는 주문 취소, 취소면 안내.
const dt = (s) => (s ? s.replace('T', ' ').slice(0, 16) : '')

export default function OrderComplete() {
  const { orderNo } = useParams()
  const location = useLocation()
  const navigate = useNavigate()
  const { member, setCredits } = useApp()
  const [o, setO] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(location.state?.message ?? null)
  const [busy, setBusy] = useState(false)
  const widget = useRef(null)

  const waiting = o?.status === 'PAYMENT_WAITING'
  const vaccount = waiting && o?.payment?.vaccount && o.payment.status === 'WAITING' ? o.payment.vaccount : null
  useTitle(o?.status === 'PAID' || vaccount ? '주문 완료' : waiting ? '결제하기' : '주문 결과')

  const load = () => api(`/orders/${orderNo}/result`).then((r) => { setO(r.data); setCredits(r.photoCredits) })

  useEffect(() => {
    if (member === undefined) return
    // 로그인하지 않았어도 이 브라우저에서 한(또는 조회한) 비회원 주문이면 열림
    load().catch((e) => (e.status === 401 ? navigate('/login?redirect=' + encodeURIComponent(location.pathname), { replace: true }) : setError(e.message)))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member, orderNo])

  if (error) return <div className="wrap narrow"><div className="done"><h1>주문 결과</h1></div><div className="msg err" role="alert">{error}</div></div>
  if (!o) return <div className="wrap" />

  const retry = async () => {
    if (busy) return
    setBusy(true)
    setMsg(null)
    try {
      const start = await api(`/orders/${orderNo}/payments`, { method: 'POST', body: { payMethod: await widget.current.pick() } })
      await widget.current.pay(start)
    } catch (e) {
      setMsg(e.message || '결제가 진행되지 않았습니다.')
      setBusy(false)
      load().catch(() => {})
    }
  }
  const cancel = async () => {
    if (busy || !window.confirm('주문을 취소할까요? ' + (o.guest ? '' : '주문에 사용한 쿠폰과 포인트는 복원되며, 확보한 재고는 해제됩니다.'))) return
    setBusy(true)
    try {
      setO(await api(`/orders/${orderNo}/cancel`, { method: 'POST', body: {} }))
      setMsg(null)
    } catch (e) {
      setMsg(e.message)
    } finally {
      setBusy(false)
    }
  }

  const paidView = o.status === 'PAID' || vaccount
  const head = o.status === 'PAID' ? '주문이 완료되었습니다'
    : vaccount ? '주문이 접수되었습니다'
      : waiting ? '결제를 마치지 않았습니다'
        : '주문이 취소되었습니다'

  return (
    <div className="wrap narrow order-done">
      <OrderSteps now={3} />
      <div className="done">
        <h1>{head}</h1>
        <p>주문 번호 <b>{o.orderNo}</b></p>
        {o.guest && <p className="sub">비회원 주문 조회 시 주문 번호와 주문 비밀번호가 필요합니다.<br />주문 번호를 따로 보관해 주세요.</p>}
        {vaccount && <p className="va">아래 계좌로 <b>{dt(vaccount.depositDueAt)}</b>까지 <b>{won(o.payAmount)}원</b>을 입금해 주세요.</p>}
        {waiting && !vaccount && <p className="sub">30분 안에 결제하지 않으면 주문이 자동으로 취소됩니다.</p>}
      </div>
      {msg && <div className="msg err" role="alert">{msg}</div>}
      <div className="done-items">
        {o.items.map((i) => (
          <Link key={i.productCode + i.option} to={'/products/' + i.productCode}>
            <div className="im"><img src={i.imageUrl} alt={i.productName} loading="lazy" /></div>
            <span>{i.productName}</span><small>{i.option} · {i.quantity}개</small>
          </Link>
        ))}
      </div>
      <table className="tb kv"><tbody>
        <tr><th>주문일시</th><td>{dt(o.orderedAt)}</td></tr>
        <tr><th>결제 금액</th><td><b>{won(o.payAmount)}원</b>
          {o.payment && (o.status === 'PAID' || vaccount) && <> · {o.payment.method}{o.payment.detail && ' · ' + o.payment.detail}</>}
        </td></tr>
        {vaccount && <tr><th>입금 계좌</th><td>{vaccount.bankName} {vaccount.accountNo}</td></tr>}
        <tr><th>금액 내역</th><td>상품 {won(o.productAmount)}원
          {o.discountAmount > 0 && <> · 쿠폰 −{won(o.discountAmount)}원</>}
          {o.pointAmount > 0 && <> · 포인트 −{won(o.pointAmount)}P</>}
          {' '}· 배송비 {o.shippingFee > 0 ? won(o.shippingFee) + '원' : '무료'}</td></tr>
        {o.delivery && <tr><th>배송지</th><td>{o.delivery.recipientName} · ({o.delivery.zipcode}) {o.delivery.address1} {o.delivery.address2}
          {o.delivery.deliveryRequest && <><br /><small className="sub">{o.delivery.deliveryRequest}</small></>}</td></tr>}
        {paidView && o.earnPoint > 0 && <tr><th>적립 예정</th><td>{won(o.earnPoint)}P (구매 확정 때)</td></tr>}
      </tbody></table>

      {waiting && !vaccount && o.toss && (
        <section className="box"><h3>다시 결제</h3>
          <TossWidget ref={widget} clientKey={o.toss.clientKey} customerKey={o.toss.customerKey} amount={o.payAmount} />
          <div className="btns">
            <button type="button" className="btn" onClick={cancel} disabled={busy}>주문 취소</button>
            <button type="button" className="btn blk" onClick={retry} disabled={busy}>{won(o.payAmount)}원 결제하기</button>
          </div>
        </section>
      )}
      {!(waiting && !vaccount) && (
        <div className="btns c">
          <Link className="btn" to="/">쇼핑 계속하기</Link>
          <Link className="btn blk" to={orderPaths(o.guest).order(orderNo)}>주문 상세 보기</Link>
        </div>
      )}
    </div>
  )
}
