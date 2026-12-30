import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import AddressForm from '../../components/AddressForm.jsx'
import { ClaimTable } from '../partner/ClaimDesk.jsx'
import { at, useAdmin } from './AdminApp.jsx'
import { CancelTable } from './AdminCancels.jsx'
import { ORDER_STATUS } from './AdminOrders.jsx'

const CHANNEL = { PC_WEB: 'PC 웹', MOBILE_WEB: '모바일 웹', APP_IOS: '아이폰 앱', APP_ANDROID: '안드로이드 앱' }
const ITEM = { ORDERED: '주문 접수', PREPARING: '상품 준비중', SHIPPING: '배송중', DELIVERED: '배송 완료', CONFIRMED: '구매 확정', CANCELLED: '취소 완료', RETURNED: '반품 완료' }
const ACTION = { REQUEST: '신청', COMPLETE: '취소 완료', REJECT: '거부', WITHDRAW: '철회', REFUND_COMPLETE: '환불 완료', REFUND_FAIL: '환불 실패', STOCK_RESTORE: '재고 되돌림' }

/** 주문 상세: 개인정보는 가려서 보이고, 취소·반품·교환을 여기서 처리. 여는 것과 처리한 것이 접속 기록에 남음 */
export default function AdminOrder() {
  const { orderNo } = useParams()
  const { user, info } = useAdmin()
  const [data, setData] = useState(null)
  const [plain, setPlain] = useState(null)
  const [msg, setMsg] = useState(null)
  const [open, setOpen] = useState(null) // unmask / unpaid / address / 취소할 브랜드 아이디
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const loaded = useRef(null)
  const path = '/admin/orders/' + encodeURIComponent(orderNo)

  const load = useCallback(() => api(path + '/view', { method: 'POST', body: {} }).then(setData).catch((e) => setMsg({ err: true, text: e.message })), [path])
  useEffect(() => {
    if (loaded.current === orderNo) return // 개발 모드가 두 번 불러 조회 기록이 두 번 남지 않게
    loaded.current = orderNo
    setData(null); setPlain(null); setOpen(null); setMsg(null)
    load()
  }, [orderNo, load])

  if (!data) return <><h1 className="pt">주문 상세</h1>{msg && <div className="msg err">{msg.text}</div>}<Link className="lnk" to="/admin/orders">주문 목록</Link></>

  const o = data.order
  const unmask = user.permissions.includes('PERSONAL_UNMASK')
  const start = (kind) => { setOpen(kind); setReason(''); setMsg(null) }
  const act = async (fn) => {
    setMsg(null)
    setBusy(true)
    try {
      setMsg({ text: (await fn()).message })
      setOpen(null)
    } catch (e) {
      setMsg({ err: true, text: e.message })
    }
    await load()
    setBusy(false)
  }
  const submit = async (e) => {
    e.preventDefault()
    if (open === 'unpaid') { act(() => api(path + '/cancel-unpaid', { method: 'POST', body: { reason } })); return }
    try {
      setPlain(await api(path + '/unmask', { method: 'POST', body: { reason } }))
      setOpen(null)
    } catch (x) {
      setMsg({ err: true, text: x.message })
    }
  }
  const d = plain ?? {}
  return (
    <>
      <h1 className="pt">주문 {o.orderNo}</h1>
      <p><Link className="lnk" to="/admin/orders">주문 목록</Link></p>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      <div className="p-acts ad-bar">
        {unmask && !plain && <button type="button" className="btn sm" onClick={() => start('unmask')}>마스킹 해제</button>}
        {plain && <button type="button" className="btn sm" onClick={() => setPlain(null)}>마스킹 적용</button>}
        {o.delivery?.changeable && <button type="button" className="btn sm" onClick={() => start('address')}>배송지 변경</button>}
        {o.status === 'PAYMENT_WAITING' && <button type="button" className="btn sm" onClick={() => start('unpaid')}>결제 전 주문 취소</button>}
      </div>
      {(open === 'unmask' || open === 'unpaid') && (
        <form className="box ad-new ad-form" onSubmit={submit}>
          <h3>{open === 'unmask' ? '마스킹 해제' : '결제 전 주문 취소'}</h3>
          <p className="sub">{open === 'unmask' ? '주문자와 수령인의 이름, 연락처 및 주소를 열람합니다. 열람 내역과 사유는 접속 기록에 저장됩니다.' : '재고, 쿠폰 및 포인트가 복원됩니다. 취소 후에는 주문을 복구할 수 없습니다.'}</p>
          <input className="in" value={reason} maxLength={150} onChange={(e) => setReason(e.target.value)} placeholder="사유 (필수)" aria-label="사유" />
          <div className="p-acts">
            <button type="submit" className="btn sm blk" disabled={busy || !reason.trim()}>{open === 'unmask' ? '마스킹 해제' : '주문 취소'}</button>
            <button type="button" className="btn sm" onClick={() => setOpen(null)}>닫기</button>
          </div>
        </form>
      )}
      {open === 'address' && (
        <section className="box">
          <h3>배송지 변경</h3>
          <AddressForm key={plain ? 'plain' : 'masked'} admin busy={busy} onClose={() => setOpen(null)}
            now={plain ? { recipientName: d.recipientName, phone: d.recipientPhone, zipcode: d.zipcode, address1: d.address1, address2: d.address2, deliveryRequest: d.deliveryRequest } : {}}
            onSubmit={(body) => act(async () => { const r = await api(path + '/address', { method: 'POST', body }); setPlain(null); return r })} />
        </section>
      )}
      <section className="box">
        <h3>주문 정보</h3>
        <table className="tb kv"><tbody>
          <tr><th>상태</th><td>{o.statusText || ORDER_STATUS[o.status]}</td></tr>
          <tr><th>주문일시</th><td>{at(o.orderedAt)} · {CHANNEL[data.channel]}</td></tr>
          <tr><th>주문자</th><td className="ad-key">{d.ordererName ?? data.ordererName} · {data.guest ? '비회원' : user.permissions.includes('MEMBER_VIEW') ? <Link className="lnk" to={'/admin/members/' + data.memberId}>{data.memberId}</Link> : data.memberId}<br />{(plain ? d.ordererPhone : data.ordererPhone) || '연락처 없음'} · {(plain ? d.ordererEmail : data.ordererEmail) || '이메일 없음'}</td></tr>
          {o.delivery && <tr><th>받는 분</th><td className="ad-key">{d.recipientName ?? o.delivery.recipientName} · {(plain ? d.recipientPhone : o.delivery.phone) || '연락처 없음'}<br />({o.delivery.zipcode}) {plain ? `${d.address1} ${d.address2 || ''}` : o.delivery.address1}{d.deliveryRequest && <><br /><small>{d.deliveryRequest}</small></>}{o.delivery.changedAt && <><br /><small>{at(o.delivery.changedAt)} 변경</small></>}</td></tr>}
          {d.previous?.map((p, i) => <tr key={i}><th>변경 전 배송지</th><td className="ad-key">{p.recipientName} · {p.phone || '연락처 없음'}<br />({p.zipcode}) {p.address1} {p.address2}{p.deliveryRequest && <><br /><small>{p.deliveryRequest}</small></>}<br /><small>{at(p.changedAt)}까지</small></td></tr>)}
          {o.vaccount && <tr><th>입금 계좌</th><td>{o.vaccount.bankName} {o.vaccount.accountNo} · {at(o.vaccount.depositDueAt)}까지</td></tr>}
        </tbody></table>
      </section>
      {o.groups.map((g) => {
        const can = data.cancellable.filter((c) => c.brandId === g.brandId)
        return (
          <section key={g.brandId} className="box">
            <h3>{g.brandNameEn} <small>배송비 {won(g.shippingFee)}원</small></h3>
            <div className="tb-scroll"><table className="tb">
              <thead><tr><th>번호</th><th>상품</th><th>수량</th><th>금액</th><th>상태</th></tr></thead>
              <tbody>{g.items.map((i) => (
                <tr key={i.itemNo}><td>{i.itemNo}</td><td className="ad-l">{i.productName}<br /><small>{i.option} · {i.productCode}</small></td><td>{i.quantity}</td><td>{won(i.amount)}원</td><td>{i.statusText}{i.note && <><br /><small>{i.note}</small></>}</td></tr>
              ))}</tbody>
            </table></div>
            {g.shipments.map((s) => <p key={s.shipmentNo} className="ad-ship">출고 {s.shipmentNo} · {s.statusText}{s.invoiceNo && ` · ${s.carrierName} ${s.invoiceNo}`}{s.deliveredAt ? ` · ${at(s.deliveredAt)} 배송 완료` : s.shippedAt ? ` · ${at(s.shippedAt)} 집하` : ''}</p>)}
            {can.length > 0 && open !== g.brandId && <div className="p-acts"><button type="button" className="btn sm" onClick={() => start(g.brandId)}>상품 취소</button></div>}
            {open === g.brandId && <CancelForm path={path} group={g} can={can} data={data} busy={busy} act={act} close={() => setOpen(null)} />}
          </section>
        )
      })}
      <section className="box">
        <h3>결제</h3>
        <table className="tb kv"><tbody>
          <tr><th>금액</th><td>상품 {won(o.productAmount)}원 − 쿠폰 {won(o.discountAmount)}원 − 포인트 {won(o.pointAmount)}원 + 배송비 {won(o.shippingFee)}원 = <b>{won(o.payAmount)}원</b></td></tr>
          {o.ledger.map((l, i) => <tr key={i}><th>{at(l.at)}</th><td>{l.label} <b>{won(l.amount)}원</b></td></tr>)}
          <tr><th>남은 결제 금액</th><td>{won(o.remainAmount)}원{data.accountReason && <><br /><small>{data.accountReason}</small></>}</td></tr>
        </tbody></table>
      </section>
      {data.cancels.length > 0 && <section className="box"><h3>취소 신청</h3><CancelTable requests={data.cancels} act={act} /></section>}
      {data.claims.claims.length > 0 && <section className="box"><h3>반품 · 교환</h3><ClaimTable claims={data.claims.claims} carriers={data.claims.carriers} act={act} demo={info.demo} base="/admin" admin={{ unmask }} /></section>}
      <section className="box">
        <h3>처리 이력</h3>
        <div className="tb-scroll"><table className="tb">
          <thead><tr><th>일시</th><th>대상</th><th>처리</th><th>사유</th><th>처리자</th></tr></thead>
          <tbody>
            {data.histories.length === 0 && <tr><td colSpan="5" className="sub">없습니다.</td></tr>}
            {data.histories.map((h, i) => <tr key={i}><td>{at(h.at)}</td><td className="ad-l">{h.target}</td><td>{h.kind === 'ITEM' ? (h.prevStatus ? ITEM[h.prevStatus] + ' → ' : '') + ITEM[h.status] : h.kind === 'ADDRESS' ? '배송지 변경' : ACTION[h.kind]}</td><td className="ad-l">{h.reason || '-'}</td><td>{h.createdBy}</td></tr>)}
          </tbody>
        </table></div>
      </section>
    </>
  )
}

/** 브랜드 하나의 상품 취소: 수량이나 사유를 바꿀 때마다 환불 금액을 다시 계산 */
function CancelForm({ path, group, can, data, busy, act, close }) {
  const [qty, setQty] = useState(() => Object.fromEntries(can.map((c) => [c.itemNo, c.quantity])))
  const [type, setType] = useState(data.cancelReasons[0].code)
  const [reason, setReason] = useState('')
  const [account, setAccount] = useState({ bankCode: '', accountNo: '', holder: '' })
  const [est, setEst] = useState(null)
  const [error, setError] = useState(null)
  const lines = JSON.stringify(Object.entries(qty).filter(([, n]) => n > 0).map(([itemNo, quantity]) => ({ itemNo: Number(itemNo), quantity })))
  const needAccount = data.accountReason && !data.refundAccount

  useEffect(() => {
    let alive = true
    setEst(null)
    if (lines === '[]') { setError('취소할 수량을 선택해 주십시오.'); return undefined }
    api(path + '/cancel/estimate', { method: 'POST', body: { brandId: group.brandId, lines: JSON.parse(lines), reasonType: type } })
      .then((r) => { if (alive) { setEst(r); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [path, group.brandId, lines, type])

  const submit = (e) => {
    e.preventDefault()
    act(() => api(path + '/cancel', { method: 'POST', body: { brandId: group.brandId, lines: JSON.parse(lines), reasonType: type, reason, account: needAccount ? account : null } }))
  }
  const set = (k) => (e) => setAccount({ ...account, [k]: e.target.value })
  const ready = est && reason.trim() && (!needAccount || (account.bankCode && account.accountNo && account.holder))
  return (
    <form className="ad-cancel" onSubmit={submit}>
      <h4>상품 취소</h4>
      <p className="sub">브랜드 승인 없이 즉시 주문을 취소하고 환불합니다. 취소 후에는 주문을 복구할 수 없습니다. 처리 전에 브랜드에 포장 여부를 확인해 주십시오.</p>
      {can.map((c) => {
        const i = group.items.find((x) => x.itemNo === c.itemNo)
        return (
          <label key={c.itemNo} className="ad-line"><span>{i.productName} <small>{i.option}</small></span>
            <select className="p-brand" value={qty[c.itemNo]} onChange={(e) => setQty({ ...qty, [c.itemNo]: Number(e.target.value) })} aria-label={i.productName + ' 취소 수량'}>
              {Array.from({ length: c.quantity + 1 }, (_, n) => <option key={n} value={n}>{n}개</option>)}
            </select>
          </label>
        )
      })}
      <div className="chips ad-days">{data.cancelReasons.map((r) => <button key={r.code} type="button" className={'chip' + (type === r.code ? ' on' : '')} aria-pressed={type === r.code} onClick={() => setType(r.code)}>{r.name}</button>)}</div>
      <input className="in" value={reason} maxLength={150} onChange={(e) => setReason(e.target.value)} placeholder="사유 (필수, 고객 주문 상세 화면에 공개)" aria-label="취소 사유" />
      {data.accountReason && data.refundAccount && <p className="sub">환불 계좌: {data.refundAccount.bankName} {data.refundAccount.accountNo} · {data.refundAccount.holder}</p>}
      {needAccount && (
        <div className="ad-tg">
          <select className="p-brand" value={account.bankCode} onChange={set('bankCode')} aria-label="환불 은행"><option value="">은행</option>{data.banks.map((b) => <option key={b.code} value={b.code}>{b.name}</option>)}</select>
          <input className="in" value={account.accountNo} maxLength={24} onChange={set('accountNo')} placeholder="계좌번호" aria-label="환불 계좌번호" inputMode="numeric" autoComplete="off" />
          <input className="in" value={account.holder} maxLength={50} onChange={set('holder')} placeholder="예금주" aria-label="예금주" autoComplete="off" />
        </div>
      )}
      {error && <p className="p-warn">{error}</p>}
      {est && (
        <dl className="pc-sum">
          <dt>상품 금액</dt><dd>{won(est.productAmount)}원</dd>
          {est.discountAmount > 0 && <><dt>쿠폰 할인</dt><dd>−{won(est.discountAmount)}원</dd></>}
          {est.pointRefund > 0 && <><dt>포인트 사용분 (포인트로 환원)</dt><dd>−{won(est.pointRefund)}원</dd></>}
          {est.shippingRefund > 0 && <><dt>배송비 환불</dt><dd>+{won(est.shippingRefund)}원</dd></>}
          {est.shippingDeduct > 0 && <><dt>처음 배송비 (무료 배송 기준 미달)</dt><dd>−{won(est.shippingDeduct)}원</dd></>}
          {est.couponDeduct > 0 && <><dt>쿠폰 할인 회수 (최소 주문 금액 미달)</dt><dd>−{won(est.couponDeduct)}원</dd></>}
          <dt className="t">환불 금액</dt><dd className="t">{won(est.refundAmount)}원</dd>
        </dl>
      )}
      <div className="p-acts">
        <button type="submit" className="btn sm blk" disabled={busy || !ready}>취소하고 환불</button>
        <button type="button" className="btn sm" onClick={close}>닫기</button>
      </div>
    </form>
  )
}
