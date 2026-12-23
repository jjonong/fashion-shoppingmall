import { Fragment, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'

const OPEN_LABEL = { REQUESTED: '승인 · 거부', COLLECTING: '회수 처리', COLLECTED: '검수하기', RESHIPPING: '재배송' }
const dt = (s) => (s ? s.slice(5, 16).replace('T', ' ') : '')

/**
 * 반품·교환 신청 표와 단계별 처리 칸. 브랜드 관리자 센터와 운영자 페이지가 같이 씀.
 * @param base '/partner' 또는 '/admin' (API 주소 앞부분)
 * @param admin 운영자면 { unmask: 개인정보 가림 해제 권한 }: 처리마다 사유가 필요하고 회수지는 사유를 적어야 보임
 */
export function ClaimTable({ claims, carriers, act, demo, base, empty, admin }) {
  const [open, setOpen] = useState(null)
  return (
    <div className="tb-scroll">
      <table className="tb p-tb pc-tb">
        <thead><tr><th>신청</th><th>상품</th><th>유형 · 사유</th><th>귀책 · 배송비</th><th>상태</th></tr></thead>
        <tbody>
          {claims.length === 0 && <tr><td colSpan={5}>{empty}</td></tr>}
          {claims.map((c) => {
            const key = c.orderNo + '-' + c.claimNo
            return (
              <Fragment key={key}>
                <ClaimRow c={c} admin={admin} open={open === key} toggle={() => setOpen(open === key ? null : key)} />
                {open === key && (
                  <tr className="pc-open"><td colSpan={5}><ClaimPanel key={key + c.status + c.claimType} c={c} carriers={carriers} act={act} demo={demo} base={base} admin={admin} /></td></tr>
                )}
              </Fragment>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

function ClaimRow({ c, admin, open, toggle }) {
  return (
    <tr>
      <td>{admin ? <Link className="lnk" to={'/admin/orders/' + c.orderNo}>{c.orderNo}-{c.claimNo}</Link> : `${c.orderNo}-${c.claimNo}`}<br /><small>{dt(c.createdAt)} · {c.member ? '회원' : '비회원'}</small></td>
      <td className="l">
        <b className="p-bn">{c.brandNameEn}</b>
        {c.lines.map((l) => (
          <div key={l.itemNo} className="p-item">
            {l.productName} ({l.option}) × {l.quantity}
            {l.exchangeOption && <small>→ 교환 옵션 {l.exchangeOption}</small>}
          </div>
        ))}
      </td>
      <td className="l">{c.typeName} · {c.reasonName}{c.reason && <><br /><small>{c.reason}</small></>}</td>
      <td className="l">{c.faultType === 'SELLER' ? '판매자' : '고객'} · {c.feeText}</td>
      <td>
        <span className={'st st-' + c.status}>{c.statusName}</span>
        {c.refundAmount > 0 && <><br /><small>{won(c.refundAmount)}원 환불</small></>}
        <br /><button type="button" className="lnk" aria-expanded={open} onClick={toggle}>{open ? '닫기' : (!c.feeWaiting && OPEN_LABEL[c.status]) || '자세히'}</button>
      </td>
    </tr>
  )
}

function ClaimPanel({ c, carriers, act, demo, base: root, admin }) {
  const base = `${root}/claims/${c.orderNo}/${c.claimNo}`
  const [text, setText] = useState('')
  const why = admin ? text.trim() : undefined // 운영자는 거부 말고 모든 처리에 사유가 필요
  const post = (path, body) => act(() => api(base + path, { method: 'POST', body: { ...body, why } }))
  const working = c.status === 'REQUESTED' || c.status === 'COLLECTING' || c.status === 'COLLECTED' || (c.reship && c.reship.status !== 'DELIVERED')
  return (
    <div className="two-col eq pc-panel">
      <section className="box">
        <h3>회수 · 검수</h3>
        <table className="tb kv">
          <tbody>
            <tr><th>회수</th><td><Pickup c={c} base={base} admin={admin} /></td></tr>
            {c.lines.some((l) => l.acceptedQuantity != null) && (
              <tr><th>검수 결과</th><td>{c.lines.map((l) => <div key={l.itemNo}>승인 {l.acceptedQuantity} / 신청 {l.quantity} · 재입고 {l.restockQty}</div>)}</td></tr>
            )}
            {c.rejectReason && <tr><th>거부 사유</th><td>{c.rejectReason}</td></tr>}
          </tbody>
        </table>
        {admin && working && <input className="in ad-pw" value={text} maxLength={150} onChange={(e) => setText(e.target.value)} placeholder="처리 사유 (필수, 고객 화면의 처리 기록에도 보입니다)" aria-label="처리 사유" />}
        {c.status === 'REQUESTED' && <Requested c={c} post={post} why={why} />}
        {c.status === 'COLLECTING' && <Collecting c={c} carriers={carriers} post={post} why={why} />}
        {c.status === 'COLLECTED' && <Inspect c={c} base={base} post={post} why={why} />}
        {c.reship && (
          <ShipmentBox key={c.reship.status} orderNo={c.orderNo} s={{ ...c.reship, claimNo: c.claimNo }} carriers={carriers} act={act} demo={demo} why={why}
            base={admin ? base : `/partner/shipments/${c.orderNo}/${c.reship.shipmentNo}`} />
        )}
      </section>
      <section className="box">
        <h3>처리 이력</h3>
        <div className="tl">{c.steps.map((s, i) => <div key={i}><span>{dt(s.at)}</span><b>{s.statusName}</b><small>{s.actorName}{s.reason && ' · ' + s.reason}</small></div>)}</div>
      </section>
    </div>
  )
}

/** 회수 방법·송장·회수지 (연락처·주소는 눌러야 보이고 접속 기록이 남음) */
function Pickup({ c, base, admin }) {
  const [asking, setAsking] = useState(null) // 운영자: 가림 해제 사유
  const [contact, setContact] = useState(null)
  const [error, setError] = useState(null)
  const view = async (reason) => {
    if (contact) { setContact(null); return }
    try {
      setContact(await api(base + '/pickup', { method: 'POST', body: { reason } }))
      setAsking(null)
      setError(null)
    } catch (e) {
      setError(e.message)
    }
  }
  return (
    <>
      {c.pickupMethodName}{c.pickupInvoiceNo ? ` · ${c.pickupCarrierName} ${c.pickupInvoiceNo}` : ' · 송장 없음'}
      {c.pickupName && <><br />{c.pickupName}{c.pickupPhone && ` · ${c.pickupPhone}`} {(!admin || admin.unmask) && <button type="button" className="lnk" onClick={() => (admin && !contact ? setAsking(asking == null ? '' : null) : view())}>{contact ? '닫기' : '연락처 · 주소 보기'}</button>}</>}
      {asking != null && (
        <form className="p-search ad-ask" onSubmit={(e) => { e.preventDefault(); view(asking) }}>
          <input className="in sm" value={asking} maxLength={150} onChange={(e) => setAsking(e.target.value)} placeholder="가림 해제 사유 (필수)" aria-label="가림 해제 사유" />
          <button type="submit" className="btn sm" disabled={!asking.trim()}>보기</button>
        </form>
      )}
      {error && <small className="err-t">{error}</small>}
      {contact && (
        <p className="p-recv">
          {admin && contact.name}{admin && ' '}{contact.phone || '연락처 없음(예시 데이터)'}<br />({contact.zipcode}) {contact.address1} {contact.address2}
          <br /><small className="sub">열람 기록이 남았습니다</small>
        </p>
      )}
    </>
  )
}

function Requested({ c, post, why }) {
  const [rejecting, setRejecting] = useState(false)
  return (
    <>
      {c.feeWaiting && <p className="p-warn">고객이 교환 배송비를 결제하기 전입니다. 결제하면 승인할 수 있습니다(30분 안에 결제하지 않으면 자동 철회).</p>}
      {c.outOfStock && <p className="p-warn">교환 옵션 재고가 부족합니다(남은 재고 {c.lines.map((l) => l.exchangeStock ?? 0).join(', ')}개). 반품으로 바꾸거나 거부해 주세요.</p>}
      {!rejecting && (
        <div className="p-acts">
          <button type="button" className="btn sm blk" disabled={c.feeWaiting || c.outOfStock || why === ''} onClick={() => post('/approve')}>{c.typeName} 승인</button>
          {c.outOfStock && <button type="button" className="btn sm" disabled={why === ''} onClick={() => post('/convert')}>반품으로 바꾸기</button>}
          <button type="button" className="btn sm" onClick={() => setRejecting(true)}>거부</button>
        </div>
      )}
      {c.claimType === 'EXCHANGE' && !rejecting && <p className="sub">승인하면 교환 옵션 재고를 바로 빼서 재배송할 상품을 확보합니다.</p>}
      {rejecting && <Reject post={post} close={() => setRejecting(false)} hint={c.feeText.includes('결제 완료') ? '고객이 결제한 교환 배송비는 환불합니다.' : null} />}
    </>
  )
}

function Collecting({ c, carriers, post, why }) {
  const [carrier, setCarrier] = useState(c.pickupCarrierCode || carriers[0]?.code || '')
  const [invoice, setInvoice] = useState(c.pickupInvoiceNo || '')
  return (
    <>
      <form className="p-inv" onSubmit={(e) => { e.preventDefault(); post('/pickup-invoice', { carrierCode: carrier, invoiceNo: invoice }) }}>
        <select value={carrier} onChange={(e) => setCarrier(e.target.value)} aria-label="회수 택배사">{carriers.map((x) => <option key={x.code} value={x.code}>{x.name}</option>)}</select>
        <input className="in sm" value={invoice} onChange={(e) => setInvoice(e.target.value.replace(/[^0-9-]/g, '').slice(0, 24))} placeholder="회수 송장 번호" aria-label="회수 송장 번호" inputMode="numeric" />
        <button type="submit" className="btn sm" disabled={!invoice || why === ''}>송장 저장</button>
      </form>
      <div className="p-acts">
        <button type="button" className="btn sm blk" disabled={why === ''} onClick={() => post('/collected')}>입고 확인</button>
        <small className="sub">상품이 물류센터에 도착하면 눌러 주세요. 다음은 검수입니다.</small>
      </div>
    </>
  )
}

/** 검수: 승인·재입고 수량, 귀책 → 반품은 환불 금액을 미리 계산해 보여 줌 */
function Inspect({ c, base, post, why }) {
  const isReturn = c.claimType === 'RETURN'
  const [qty, setQty] = useState(() => c.lines.map((l) => ({ itemNo: l.itemNo, acceptedQuantity: l.quantity, restockQty: l.quantity })))
  const [fault, setFault] = useState(c.faultType)
  const [reason, setReason] = useState('')
  const [refund, setRefund] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [rejecting, setRejecting] = useState(false)

  useEffect(() => {
    if (!isReturn) return undefined
    let alive = true
    api(base + '/estimate', { method: 'POST', body: { lines: qty, faultType: fault } })
      .then((r) => { if (alive) { setRefund(r); setError(null) } })
      .catch((e) => { if (alive) { setRefund(null); setError(e.message) } })
    return () => { alive = false }
  }, [base, isReturn, qty, fault])

  const change = (i, field, value) => setQty((rows) => rows.map((r, k) => {
    if (k !== i) return r
    const max = field === 'acceptedQuantity' ? c.lines[i].quantity : r.acceptedQuantity
    const n = Math.min(Number(value.replace(/[^0-9]/g, '')) || 0, max)
    const next = { ...r, [field]: n }
    return { ...next, restockQty: Math.min(next.restockQty, next.acceptedQuantity) }
  }))

  const partial = qty.some((r, i) => r.acceptedQuantity < c.lines[i].quantity)
  const none = qty.every((r) => r.acceptedQuantity === 0)
  const needReason = why === undefined && (partial || fault !== c.faultType)
  const submit = async () => {
    setBusy(true)
    await post('/inspect', { lines: qty, faultType: fault, reason })
    setBusy(false)
  }

  if (rejecting) {
    return <Reject post={post} close={() => setRejecting(false)}
      hint={isReturn ? '환불하지 않고 상품을 고객에게 돌려보냅니다.' : '확보한 교환 옵션 재고를 되돌립니다. 결제한 교환 배송비는 왕복 배송에 써서 환불하지 않습니다.'} />
  }
  return (
    <>
      {c.lines.map((l, i) => (
        <div key={l.itemNo} className="pc-q">
          <label>승인 수량 <input className="in xs" value={qty[i].acceptedQuantity} onChange={(e) => change(i, 'acceptedQuantity', e.target.value)} inputMode="numeric" /> / 신청 {l.quantity}</label>
          <label>재입고 수량 <input className="in xs" value={qty[i].restockQty} onChange={(e) => change(i, 'restockQty', e.target.value)} inputMode="numeric" /></label>
          <small className="sub">재입고 = 검수 후 다시 팔 수 있는 수량, 옵션 재고로 되돌림</small>
        </div>
      ))}
      <div className="pc-q">
        귀책
        <div className="chips">
          <button type="button" className={'chip' + (fault === 'CUSTOMER' ? ' on' : '')} aria-pressed={fault === 'CUSTOMER'} disabled={c.faultType === 'SELLER' && (!isReturn || c.lines.some((l) => l.confirmed))} onClick={() => setFault('CUSTOMER')}>고객</button>
          <button type="button" className={'chip' + (fault === 'SELLER' ? ' on' : '')} aria-pressed={fault === 'SELLER'} onClick={() => setFault('SELLER')}>판매자 (배송비 받지 않음)</button>
        </div>
        {c.lines.some((l) => l.confirmed) && <small className="sub">구매 확정한 상품이라 판매자 사유만 받습니다. 상품에 문제가 없으면 거부해 주세요.</small>}
      </div>
      {needReason && (
        <textarea className="in" rows={2} maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} aria-label="검수 사유"
          placeholder={(partial ? '일부만 승인하는' : '귀책을 바꾸는') + ' 사유 (고객에게 그대로 보입니다)'} />
      )}
      {error && <p className="p-warn">{error}</p>}
      {refund && (
        <dl className="pc-sum">
          <dt>상품 금액</dt><dd>{won(refund.productAmount)}원</dd>
          {refund.discountAmount > 0 && <><dt>쿠폰 할인</dt><dd>−{won(refund.discountAmount)}원</dd></>}
          {refund.pointRefund > 0 && <><dt>포인트 사용분 (포인트로 환원)</dt><dd>−{won(refund.pointRefund)}원</dd></>}
          {refund.returnFee > 0 && <><dt>반품 배송비</dt><dd>−{won(refund.returnFee)}원</dd></>}
          {refund.shippingDeduct > 0 && <><dt>처음 배송비 (무료 배송 기준 미달)</dt><dd>−{won(refund.shippingDeduct)}원</dd></>}
          {refund.couponDeduct > 0 && <><dt>쿠폰 할인 회수 (최소 주문 금액 미달)</dt><dd>−{won(refund.couponDeduct)}원</dd></>}
          {refund.shippingRefund > 0 && <><dt>배송비 환불</dt><dd>+{won(refund.shippingRefund)}원</dd></>}
          <dt className="t">환불 금액</dt><dd className="t">{won(refund.refundAmount)}원</dd>
        </dl>
      )}
      {refund?.accountProblem && <p className="p-warn">{refund.accountProblem}</p>}
      <div className="p-acts">
        <button type="button" className="btn sm blk" disabled={busy || none || why === '' || (needReason && !reason.trim()) || (isReturn && (!refund || !!refund.accountProblem))} onClick={submit}>
          {isReturn ? '검수 완료 · 환불' : '검수 완료 · 재배송 준비'}
        </button>
        <button type="button" className="btn sm" onClick={() => setRejecting(true)}>거부</button>
      </div>
    </>
  )
}

function Reject({ post, close, hint }) {
  const [reason, setReason] = useState('')
  return (
    <form className="p-reject" onSubmit={(e) => { e.preventDefault(); post('/reject', { reason }) }}>
      <textarea className="in" rows={2} maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} aria-label="거부 사유" placeholder="거부 사유 (고객에게 그대로 보입니다)" autoFocus />
      {hint && <small className="sub">{hint}</small>}
      <div className="p-acts">
        <button type="submit" className="btn sm blk" disabled={!reason.trim()}>거부하기</button>
        <button type="button" className="btn sm" onClick={close}>닫기</button>
      </div>
    </form>
  )
}

/** 출고 한 건: 송장 입력과 연습용 배송 진행. why는 운영자의 처리 사유 (브랜드 관리자는 undefined) */
export function ShipmentBox({ orderNo, s, carriers, act, demo, base, why }) {
  const [carrier, setCarrier] = useState(s.carrierCode || carriers[0]?.code || '')
  const [invoice, setInvoice] = useState(s.invoiceNo || '')
  const [editing, setEditing] = useState(false)
  const canInvoice = s.status === 'READY' || (s.status === 'INVOICED' && editing)
  return (
    <div className="p-ship">
      <div>
        출고 {s.shipmentNo}{s.claimNo != null && ' · 교환 재배송'} <span className={'st st-' + s.status}>{s.statusName}</span>
        {s.invoiceNo && <small> {s.carrierName} {s.invoiceNo}</small>}
        {s.items && <small className="sub"> · {s.items.map((i) => `${i.productName}(${i.option}) ${i.quantity}`).join(', ')}</small>}
      </div>
      {s.cancelPending && <p className="p-warn">처리 전 취소 신청이 있어 송장을 넣을 수 없습니다. <Link className="lnk" to="/partner/cancels">취소 신청 보기</Link></p>}
      {canInvoice && !s.cancelPending && (
        <form className="p-inv" onSubmit={(e) => { e.preventDefault(); act(() => api(base + '/invoice', { method: 'POST', body: { carrierCode: carrier, invoiceNo: invoice, why } }), `${orderNo} 출고 ${s.shipmentNo} 송장을 입력했습니다.`).then(() => setEditing(false)) }}>
          <select value={carrier} onChange={(e) => setCarrier(e.target.value)} aria-label="택배사">{carriers.map((c) => <option key={c.code} value={c.code}>{c.name}</option>)}</select>
          <input className="in sm" value={invoice} onChange={(e) => setInvoice(e.target.value.replace(/[^0-9-]/g, '').slice(0, 24))} placeholder="송장 번호" inputMode="numeric" />
          <button type="submit" className="btn sm blk" disabled={!invoice || why === ''}>입력</button>
          {editing && <button type="button" className="btn sm" onClick={() => setEditing(false)}>취소</button>}
        </form>
      )}
      {s.status === 'INVOICED' && !editing && (
        <div className="p-acts">
          <button type="button" className="btn sm" onClick={() => setEditing(true)}>송장 고치기</button>
          {demo && <><button type="button" className="btn sm blk" onClick={() => act(() => api(base + '/demo-pickup', { method: 'POST', body: {} }), `${orderNo} 출고 ${s.shipmentNo}: 집하 처리했습니다(연습용).`)}>집하 처리</button>
          <small className="sub">연습용: 택배사 집하 웹훅 대신</small></>}
        </div>
      )}
      {s.status === 'SHIPPING' && demo && (
        <div className="p-acts">
          <button type="button" className="btn sm blk" onClick={() => act(() => api(base + '/demo-deliver', { method: 'POST', body: {} }), `${orderNo} 출고 ${s.shipmentNo}: 배송 완료 처리했습니다(연습용).`)}>배송 완료</button>
          <small className="sub">연습용: 택배사 배송 완료 웹훅 대신{s.shippedAt && ` · ${dt(s.shippedAt)} 집하`}</small>
        </div>
      )}
      {s.status === 'DELIVERED' && <small className="sub">{s.deliveredAt && dt(s.deliveredAt) + ' '}배송 완료 · 7일 뒤 자동 구매 확정</small>}
    </div>
  )
}
