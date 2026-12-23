import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import GuestLayout from '../components/GuestLayout.jsx'
import MyLayout from '../components/MyLayout.jsx'
import { orderPaths } from '../orderPaths.js'
import TossWidget from '../components/TossWidget.jsx'
import { findAddress } from '../postcode.js'

// 반품·교환 신청 (/mypage/claims/new?order=&item=): 화면 시안 claim.html 그대로.
// 고객 사유 교환이면 왕복 배송비를 결제위젯으로 결제(신청 → 결제창 → /claim/success). 판매자 사유는 배송비 없음.
const day = (s) => (s ? s.slice(0, 10) : '')

/** @param guest 비회원 주문 (/guest/claims/new) */
export default function ClaimNew({ guest = false }) {
  const Wrap = guest ? GuestLayout : MyLayout
  const paths = orderPaths(guest)
  const { member, setCredits } = useApp()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  const orderNo = params.get('order')
  const itemNo = params.get('item')
  const [v, setV] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const [type, setType] = useState('RETURN')
  const [qty, setQty] = useState(1)
  const [reasonType, setReasonType] = useState(null)
  const [reason, setReason] = useState('')
  const [option, setOption] = useState('')
  const [method, setMethod] = useState('PICKUP')
  const [editPickup, setEditPickup] = useState(false)
  const [pk, setPk] = useState({ name: '', phone: '', zipcode: '', address1: '', address2: '' })
  const [inv, setInv] = useState({ carrierCode: '', invoiceNo: '' })
  const [newAccount, setNewAccount] = useState(false)
  const [acc, setAcc] = useState({ bankCode: '', accountNo: '', holder: '' })
  const widget = useRef(null)
  useTitle('반품 · 교환 신청')

  useEffect(() => {
    if (member === undefined) return
    if (!guest && member === null) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search), { replace: true })
      return
    }
    api(`/my/claims/form?order=${encodeURIComponent(orderNo ?? '')}&item=${encodeURIComponent(itemNo ?? '')}`)
      .then((r) => {
        setV(r.data)
        setCredits(r.photoCredits)
        setReasonType(r.data.customerReasonOpen ? 'CHANGE_MIND' : 'DEFECT')
        setNewAccount(r.data.needsAccount && !r.data.refundAccount)
        const p = r.data.pickup
        if (p) setPk({ name: p.name ?? '', phone: '', zipcode: p.zipcode ?? '', address1: p.address1 ?? '', address2: p.address2 ?? '' })
        const first = r.data.exchangeOptions.find((o) => !o.soldOut)
        setOption(first ? String(first.optionNo) : '')
      })
      .catch((e) => (guest && e.status === 401 ? navigate('/login?tab=guest', { replace: true }) : setError(e.message)))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member, orderNo, itemNo])

  const seller = v ? v.sellerReasons.includes(reasonType) : false
  const fee = !v || seller ? 0 : type === 'RETURN' ? v.returnFee : v.exchangeFee
  const est = v?.estimates[qty - 1]
  const refund = useMemo(() => {
    if (!est) return null
    // 브랜드 검수 뒤 실제 환불과 같은 서버 계산
    return seller
      ? { deduct: 0, coupon: 0, shipping: est.shippingRefund, cash: est.sellerRefund }
      : { deduct: est.shippingDeduct, coupon: est.couponDeduct, shipping: 0, cash: est.customerRefund }
  }, [est, seller])
  const payFee = type === 'EXCHANGE' && fee > 0

  if (error) {
    return (
      <Wrap>
        <h1 className="pt">반품 · 교환 신청</h1>
        <div className="msg err" role="alert">{error}</div>
        <div className="btns"><Link className="btn" to={guest ? paths.order(orderNo) : '/mypage/orders'}>{guest ? '주문 상세로' : '주문 내역으로'}</Link></div>
      </Wrap>
    )
  }
  if (!v) return <Wrap />
  const i = v.item
  // 비회원 계좌는 검수가 끝날 때까지 보관할 곳이 없어 화면에서 받지 않음
  const noGuestReturn = guest && type === 'RETURN' && v.needsAccount

  const reasonDisabled = (code) => !v.customerReasonOpen && !v.sellerReasons.includes(code)
  const searchAddress = async () => {
    try {
      const r = await findAddress()
      if (r) setPk({ ...pk, ...r })
    } catch (e) {
      setMsg(e.message)
    }
  }

  const submit = async () => {
    if (busy) return
    setMsg(null)
    if (reasonType === 'ETC' && !reason.trim()) return setMsg('기타 사유를 적어 주세요.')
    if (type === 'EXCHANGE' && !option) return setMsg('교환으로 받을 옵션을 골라 주세요.')
    setBusy(true)
    try {
      const body = {
        orderNo: v.orderNo, itemNo: i.itemNo, claimType: type, quantity: qty, reasonType, reason: reason.trim() || null,
        exchangeOptionNo: type === 'EXCHANGE' ? Number(option) : null, pickupMethod: method,
        pickup: editPickup ? pk : null,
        carrierCode: method === 'SELF_SEND' && inv.invoiceNo ? inv.carrierCode : null,
        invoiceNo: method === 'SELF_SEND' && inv.invoiceNo ? inv.invoiceNo : null,
        refundAccount: type === 'RETURN' && v.needsAccount && newAccount ? acc : null,
        payMethod: payFee ? await widget.current.pick() : null,
      }
      const r = await api('/my/claims', { method: 'POST', body })
      if (r.payment) {
        await widget.current.pay(r.payment, { success: '/claim/success' + (guest ? '?guest=' + v.orderNo : ''), fail: '/claim/fail' + (guest ? '?guest=' + v.orderNo : '') })
        return // 결제창으로 이동
      }
      navigate(paths.claims(v.orderNo), { replace: true, state: { message: `${type === 'RETURN' ? '반품' : '교환'}을 신청했습니다. 브랜드가 확인한 뒤 회수를 시작합니다.` } })
    } catch (e) {
      setMsg(e.message)
      setBusy(false)
    }
  }

  return (
    <Wrap summary={v.summary}>
      <h1 className="pt">반품 · 교환 신청 <small>{v.orderNo} · {day(v.orderedAt)} 주문</small></h1>
      <div className="bgrp">
        <div className="bgrp-h"><b>{i.brandNameEn}</b></div>
        <div className="row">
          <Link to={'/products/' + i.productCode} className="thumb"><div className="im"><img src={i.imageUrl} alt={i.productName} loading="lazy" /></div></Link>
          <div className="row-tx"><div className="c-brand">{i.brandNameEn}</div><Link to={'/products/' + i.productCode}>{i.productName}</Link>
            <div className="opt-tx">{i.option} · {i.quantity}개</div>
          </div>
          <div className="row-st"><b>{i.statusText}</b><br /><small>{day(v.deliveredAt)} 배송 완료</small></div>
          <div className="row-pr">{i.listAmount > i.amount && <s>{won(i.listAmount)}</s>}<b>{won(i.amount)}원</b></div>
        </div>
        <div className="bgrp-f">
          {v.confirmed
            ? `구매 확정한 상품은 불량·파손·오배송·배송 지연만 신청할 수 있습니다(${v.sellerDeadline}까지)`
            : v.customerReasonOpen
            ? `단순 변심·사이즈·색상은 ${v.customerDeadline}까지, 상품 불량·파손·오배송은 ${v.sellerDeadline}까지 신청할 수 있습니다`
            : `단순 변심 신청 기한(${v.customerDeadline})이 지나 상품 불량·파손·오배송·배송 지연만 신청할 수 있습니다(${v.sellerDeadline}까지)`}
        </div>
      </div>

      <div className="two-col">
        <div>
          <section className="box"><h3>신청 유형</h3>
            <div className="chips">
              <button type="button" className={'chip' + (type === 'RETURN' ? ' on' : '')} onClick={() => setType('RETURN')}>반품</button>
              <button type="button" className={'chip' + (type === 'EXCHANGE' ? ' on' : '')} onClick={() => setType('EXCHANGE')}>교환</button>
            </div>
            {type === 'EXCHANGE' && (
              <div className="cl-ex">
                <p className="sub">교환은 같은 상품의 가격이 같은 다른 옵션만 가능합니다(다른 상품은 반품 후 다시 주문).</p>
                <select value={option} onChange={(e) => setOption(e.target.value)} disabled={v.exchangeOptions.length === 0}>
                  {v.exchangeOptions.length === 0 && <option value="">바꿀 수 있는 다른 옵션이 없습니다</option>}
                  {v.exchangeOptions.map((o) => <option key={o.optionNo} value={o.optionNo} disabled={o.soldOut}>{o.colorName} / {o.sizeLabel}{o.soldOut ? ' (품절)' : ''}</option>)}
                </select>
                <span className="sub">재고가 있는 옵션만 · 브랜드가 승인할 때 교환 옵션 재고를 확보합니다</span>
              </div>
            )}
            {i.claimable > 1 && (
              <div className="cl-qty">
                <span>신청 수량</span>
                <select value={qty} onChange={(e) => setQty(Number(e.target.value))}>
                  {Array.from({ length: i.claimable }, (_, k) => k + 1).map((n) => <option key={n} value={n}>{n}개</option>)}
                </select>
                <span className="sub">신청할 수 있는 수량 {i.claimable}개</span>
              </div>
            )}
          </section>

          <section className="box"><h3>신청 사유</h3>
            <div className="chips">
              {v.reasons.map((r) => (
                <button key={r.code} type="button" className={'chip' + (reasonType === r.code ? ' on' : '')} disabled={reasonDisabled(r.code)}
                  onClick={() => setReasonType(r.code)}>{r.name}</button>
              ))}
            </div>
            <textarea className="ta" rows="3" maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)}
              placeholder={reasonType === 'ETC' ? '사유를 적어 주세요 (필수)' : '자세한 사유 (선택, 500자까지)'} />
            {seller
              ? <p className="fee">판매자 사유: 반품·교환 배송비를 받지 않습니다({v.confirmed ? '검수에서 상품에 문제가 없으면 거부될 수 있음' : '브랜드가 검수 후 귀책을 바꿀 수 있음'}).</p>
              : <p className="fee">고객 사유: 반품 배송비 <b>{won(v.returnFee)}원</b>(편도)을 환불 금액에서 차감합니다. 교환이면 왕복 <b>{won(v.exchangeFee)}원</b>을 신청할 때 결제합니다.</p>}
          </section>

          <section className="box"><h3>회수 방법</h3>
            <div className="chips">
              <button type="button" className={'chip' + (method === 'PICKUP' ? ' on' : '')} onClick={() => setMethod('PICKUP')}>택배 회수 요청</button>
              <button type="button" className={'chip' + (method === 'SELF_SEND' ? ' on' : '')} onClick={() => setMethod('SELF_SEND')}>직접 보내기</button>
            </div>
            {method === 'PICKUP' ? (
              <table className="tb kv cl-pk"><tbody>
                <tr><th>회수지</th><td>
                  {!editPickup ? (
                    <>
                      {v.pickup.name}{v.pickup.phone && ` · ${v.pickup.phone}`}<br />({v.pickup.zipcode}) {v.pickup.address1} {v.pickup.address2}
                      <button type="button" className="btn sm cl-chg" onClick={() => setEditPickup(true)}>변경</button>
                    </>
                  ) : (
                    <div className="cl-adr">
                      <input className="in" value={pk.name} maxLength={50} onChange={(e) => setPk({ ...pk, name: e.target.value })} placeholder="보내는 분" />
                      <input className="in" value={pk.phone} inputMode="numeric" maxLength={13} onChange={(e) => setPk({ ...pk, phone: e.target.value.replace(/[^\d-]/g, '') })} placeholder="휴대폰 (비우면 주문 연락처)" />
                      <div className="adr-zip"><input className="in zip" value={pk.zipcode} readOnly placeholder="우편번호" onClick={searchAddress} /><button type="button" className="btn sm" onClick={searchAddress}>주소 찾기</button></div>
                      <input className="in full" value={pk.address1} readOnly onClick={searchAddress} />
                      <input className="in full" value={pk.address2} maxLength={200} onChange={(e) => setPk({ ...pk, address2: e.target.value })} placeholder="상세 주소" />
                      <button type="button" className="lnk" onClick={() => setEditPickup(false)}>주문 배송지로 되돌리기</button>
                    </div>
                  )}
                </td></tr>
                <tr><th>회수 택배</th><td>브랜드가 승인하면 지정 택배사 기사가 방문해 회수합니다</td></tr>
              </tbody></table>
            ) : (
              <table className="tb kv"><tbody>
                <tr><th>보낼 주소</th><td>({v.returnAddress.zipcode}) {v.returnAddress.address1} {v.returnAddress.address2}<br /><small className="sub">{v.returnAddress.name}</small></td></tr>
                <tr><th>회수 송장</th><td className="cl-inv">
                  <select value={inv.carrierCode} onChange={(e) => setInv({ ...inv, carrierCode: e.target.value })}>
                    <option value="">택배사</option>
                    {v.carriers.map((c) => <option key={c.code} value={c.code}>{c.name}</option>)}
                  </select>
                  <input className="in sm" value={inv.invoiceNo} inputMode="numeric" maxLength={30} onChange={(e) => setInv({ ...inv, invoiceNo: e.target.value.replace(/[^\d-]/g, '') })} placeholder="송장 번호" />
                  <small className="sub">보낸 뒤 취소·반품·교환 내역에서 넣어도 됩니다</small>
                </td></tr>
              </tbody></table>
            )}
          </section>

          {noGuestReturn && <div className="msg">{v.accountReason} 비회원 주문의 계좌 환불 반품은 고객센터로 문의해 주세요. 교환은 여기서 신청할 수 있습니다.</div>}
          {type === 'RETURN' && v.needsAccount && !guest && (
            <section className="box"><h3>환불 계좌 <small>{v.accountReason}</small></h3>
              {v.refundAccount && !newAccount ? (
                <table className="tb kv"><tbody><tr><th>환불 계좌</th><td>
                  {v.refundAccount.bankName} {v.refundAccount.accountNo} · {v.refundAccount.holder}
                  {v.refundAccount.verifiedOn && <small className="sub"> 예금주 확인 {v.refundAccount.verifiedOn}</small>}
                  <button type="button" className="btn sm cl-chg" onClick={() => setNewAccount(true)}>변경</button>
                </td></tr></tbody></table>
              ) : (
                <div className="cl-acc">
                  <select value={acc.bankCode} onChange={(e) => setAcc({ ...acc, bankCode: e.target.value })}>
                    <option value="">은행</option>
                    {v.banks.map((b) => <option key={b.code} value={b.code}>{b.name}</option>)}
                  </select>
                  <input className="in" value={acc.accountNo} inputMode="numeric" maxLength={20} onChange={(e) => setAcc({ ...acc, accountNo: e.target.value.replace(/[^\d-]/g, '') })} placeholder="계좌번호 (숫자만)" />
                  <input className="in" value={acc.holder} maxLength={50} onChange={(e) => setAcc({ ...acc, holder: e.target.value })} placeholder="예금주" />
                  <p className="sub">회원 환불 계좌로 저장합니다(계좌번호는 암호화). 연습용이라 예금주 확인은 바로 끝납니다.</p>
                  {v.refundAccount && <button type="button" className="lnk" onClick={() => setNewAccount(false)}>등록된 계좌 쓰기</button>}
                </div>
              )}
            </section>
          )}

          {payFee && (
            <section className="box"><h3>교환 배송비 결제 <small>왕복 {won(fee)}원</small></h3>
              <TossWidget ref={widget} clientKey={v.toss.clientKey} customerKey={v.toss.customerKey} amount={fee} />
              <p className="sub">가상계좌는 쓸 수 없습니다. 결제하지 않고 30분이 지나면 신청이 자동으로 철회됩니다.</p>
            </section>
          )}
        </div>

        <aside className="sum-box">
          {type === 'RETURN' ? (
            <>
              <h3>예상 환불 금액</h3>
              <dl>
                <dt>상품 금액</dt><dd>{won(est.productAmount)}원</dd>
                {est.discountAmount > 0 && <><dt>쿠폰 할인</dt><dd>−{won(est.discountAmount)}원</dd></>}
                {est.pointAmount > 0 && <><dt>포인트 사용분</dt><dd>−{won(est.pointAmount)}원</dd></>}
                {fee > 0 && <><dt>반품 배송비</dt><dd>−{won(fee)}원</dd></>}
                {refund.deduct > 0 && <><dt>처음 배송비 <small>무료 배송 기준 미달</small></dt><dd>−{won(refund.deduct)}원</dd></>}
                {refund.coupon > 0 && <><dt>쿠폰 할인 회수 <small>최소 주문 금액 미달, 쿠폰은 돌려드림</small></dt><dd>−{won(refund.coupon)}원</dd></>}
                {refund.shipping > 0 && <><dt>배송비 환불</dt><dd>+{won(refund.shipping)}원</dd></>}
              </dl>
              <div className="sum-tot"><span>환불 예정</span><b>{won(refund.cash)}원</b></div>
              {est.pointAmount > 0 && <p className="sub">사용한 포인트 {won(est.pointAmount)}P는 포인트로 돌려드립니다.</p>}
              {est.earnCancel > 0 && <p className="sub">구매 확정 때 적립한 포인트 {won(est.earnCancel)}P는 반품이 끝나면 회수합니다(이미 썼으면 남은 포인트까지만).</p>}
              <p className="sub">브랜드 검수 후 승인 수량만큼 환불합니다.{!v.confirmed && ' 귀책이 바뀌면 배송비가 달라질 수 있습니다.'}</p>
            </>
          ) : (
            <>
              <h3>교환</h3>
              <dl>
                <dt>보내는 옵션</dt><dd>{i.option} · {qty}개</dd>
                <dt>받을 옵션</dt><dd>{v.exchangeOptions.find((o) => String(o.optionNo) === option) ? `${v.exchangeOptions.find((o) => String(o.optionNo) === option).colorName} / ${v.exchangeOptions.find((o) => String(o.optionNo) === option).sizeLabel}` : '-'}</dd>
              </dl>
              <div className="sum-tot"><span>결제할 배송비</span><b>{won(fee)}원</b></div>
              <p className="sub">브랜드가 회수한 상품을 확인한 뒤 새 옵션을 보내 드립니다.</p>
            </>
          )}
          {msg && <div className="msg err" role="alert">{msg}</div>}
          <button type="button" className="btn blk full" disabled={busy || noGuestReturn || (type === 'EXCHANGE' && !option)} onClick={submit}>
            {busy ? '신청하는 중…' : payFee ? `${won(fee)}원 결제하고 신청하기` : '신청하기'}
          </button>
          <Link className="btn full cl-back" to={paths.order(v.orderNo)}>주문 상세로</Link>
        </aside>
      </div>
    </Wrap>
  )
}
