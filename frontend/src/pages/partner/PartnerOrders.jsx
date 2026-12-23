import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { dt, useBrandQuery, usePartner } from './PartnerApp.jsx'

const CHIPS = [['', '전체'], ['NEW', '신규 주문'], ['READY', '출고 준비'], ['INVOICED', '송장 입력'], ['SHIPPING', '배송중'], ['DELIVERED', '배송 완료']]

/**
 * 주문·출고 (시안 partner-orders.html): 한 줄 = 주문 안의 브랜드 묶음.
 * 신규 주문 → [상품 준비중 처리](출고 준비 출고) → 송장 입력 → 연습용 [집하 처리]·[배송 완료](택배사 웹훅 대신)
 */
export default function PartnerOrders() {
  const q = useBrandQuery()
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const page = Number(params.get('page')) || 1
  const query = params.get('q') || ''
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [search, setSearch] = useState(query)

  const load = useCallback(() => api(q('/partner/orders', { status, page, q: query })).then((d) => { setData(d); setError(null) })
    .catch((e) => setError(e.message)), [q, status, page, query])
  useEffect(() => { load() }, [load])

  const go = (next) => {
    const p = new URLSearchParams()
    const v = { status, q: query, ...next }
    Object.entries(v).forEach(([k, val]) => { if (val) p.set(k, val) })
    setParams(p)
  }

  /** 처리 요청 → 문장 → 목록 다시 */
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

  return (
    <>
      <h1 className="pt">주문 · 출고</h1>
      <div className="flt">
        <div className="chips">
          {CHIPS.map(([v, label]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v, page: '' })}>{label}</button>)}
        </div>
        <form className="p-search" onSubmit={(e) => { e.preventDefault(); go({ q: search.replace(/[^0-9]/g, ''), page: '' }) }}>
          <input className="in sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="주문 번호" inputMode="numeric" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
        <span className="sub">출고 1건 = 송장 1개 · 한 주문을 나눠 출고할 수 있음(합포장 없음)</span>
      </div>
      {notice && <div className="msg">{notice}</div>}
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="sub p-count">{won(data.total)}건</p>
          <div className="tb-scroll">
            <table className="tb p-tb p-orders">
              <thead><tr><th>주문 번호</th><th>상품</th><th>받는 분</th><th>출고 · 송장</th></tr></thead>
              <tbody>
                {data.rows.length === 0 && <tr><td colSpan={4}>조건에 맞는 주문이 없습니다.</td></tr>}
                {data.rows.map((r) => <OrderRow key={r.orderNo + r.brandId} r={r} carriers={data.carriers} act={act} />)}
              </tbody>
            </table>
          </div>
          {data.totalPages > 1 && (
            <div className="pager">
              {Array.from({ length: data.totalPages }, (_, i) => i + 1).map((n) => (
                <button key={n} type="button" className={n === data.page ? 'on' : ''} onClick={() => go({ page: n > 1 ? String(n) : '' })}>{n}</button>
              ))}
            </div>
          )}
        </>
      )}
    </>
  )
}

function OrderRow({ r, carriers, act }) {
  const [receiver, setReceiver] = useState(null)
  const [error, setError] = useState(null)
  const openReceiver = async () => {
    if (receiver) { setReceiver(null); return }
    try {
      setReceiver(await api(`/partner/orders/${r.orderNo}/receiver`, { method: 'POST' }))
      setError(null)
    } catch (e) {
      setError(e.message)
    }
  }
  return (
    <tr>
      <td>
        {r.orderNo}<br /><small>{dt(r.orderedAt)} · {r.member ? '회원' : '비회원'}</small>
        {r.orderStatus === 'CANCELLED' && <><br /><span className="st">주문 취소</span></>}
      </td>
      <td style={{ textAlign: 'left' }}>
        <b className="p-bn">{r.brandNameEn}</b>
        {r.items.map((i) => (
          <div key={i.itemNo} className="p-item">
            {i.productName} ({i.option}) × {i.quantity}
            {i.cancelledQty > 0 && <small> · 취소 {i.cancelledQty}</small>}
            {i.requestedQty > 0 && <small className="p-warn"> · 취소 신청 {i.requestedQty}</small>}
            <span className={'st st-' + i.status}>{i.statusName}</span>
          </div>
        ))}
        <small className="sub">상품 {won(r.productAmount)}원 · 배송비 {won(r.shippingFee)}원</small>
      </td>
      <td style={{ textAlign: 'left' }}>
        {r.recipientName}{r.recipientPhone && ` · ${r.recipientPhone}`}
        <br /><button type="button" className="lnk" onClick={openReceiver}>{receiver ? '닫기' : '연락처 · 주소 보기'}</button>
        {error && <small className="err-t">{error}</small>}
        {receiver && (
          <p className="p-recv">
            {receiver.recipientPhone || '연락처 없음(예시 데이터)'}<br />({receiver.zipcode}) {receiver.address1} {receiver.address2}
            {receiver.deliveryRequest && <><br /><small>{receiver.deliveryRequest}</small></>}
            <br /><small className="sub">주문자 {receiver.ordererName} · 열람 기록이 남았습니다</small>
          </p>
        )}
      </td>
      <td style={{ textAlign: 'left' }}>
        {r.canPrepare && (
          <div className="p-ship">
            <span className="st st-ORDERED">신규 주문</span>
            <button type="button" className="btn sm blk" onClick={() => act(() => api(`/partner/orders/${r.orderNo}/brands/${r.brandId}/prepare`, { method: 'POST' }), `${r.orderNo} 상품 준비중으로 바꾸고 출고 준비를 만들었습니다.`)}>상품 준비중 처리</button>
          </div>
        )}
        {r.prepareBlock && <p className="p-warn">{r.prepareBlock} <Link className="lnk" to="/partner/cancels">취소 신청 보기</Link></p>}
        {r.shipments.map((s) => <ShipmentBox key={s.shipmentNo} orderNo={r.orderNo} s={s} carriers={carriers} act={act} />)}
        {!r.canPrepare && !r.prepareBlock && r.shipments.length === 0 && <small className="sub">출고 없음</small>}
      </td>
    </tr>
  )
}

export function ShipmentBox({ orderNo, s, carriers, act }) {
  const [carrier, setCarrier] = useState(s.carrierCode || carriers[0]?.code || '')
  const [invoice, setInvoice] = useState(s.invoiceNo || '')
  const [editing, setEditing] = useState(false)
  const { demo } = usePartner()
  const base = `/partner/shipments/${orderNo}/${s.shipmentNo}`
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
        <form className="p-inv" onSubmit={(e) => { e.preventDefault(); act(() => api(base + '/invoice', { method: 'POST', body: { carrierCode: carrier, invoiceNo: invoice } }), `${orderNo} 출고 ${s.shipmentNo} 송장을 입력했습니다.`).then(() => setEditing(false)) }}>
          <select value={carrier} onChange={(e) => setCarrier(e.target.value)} aria-label="택배사">{carriers.map((c) => <option key={c.code} value={c.code}>{c.name}</option>)}</select>
          <input className="in sm" value={invoice} onChange={(e) => setInvoice(e.target.value.replace(/[^0-9-]/g, '').slice(0, 24))} placeholder="송장 번호" inputMode="numeric" />
          <button type="submit" className="btn sm blk" disabled={!invoice}>입력</button>
          {editing && <button type="button" className="btn sm" onClick={() => setEditing(false)}>취소</button>}
        </form>
      )}
      {s.status === 'INVOICED' && !editing && (
        <div className="p-acts">
          <button type="button" className="btn sm" onClick={() => setEditing(true)}>송장 고치기</button>
          {demo && <><button type="button" className="btn sm blk" onClick={() => act(() => api(base + '/demo-pickup', { method: 'POST' }), `${orderNo} 출고 ${s.shipmentNo}: 집하 처리했습니다(연습용).`)}>집하 처리</button>
          <small className="sub">연습용: 택배사 집하 웹훅 대신</small></>}
        </div>
      )}
      {s.status === 'SHIPPING' && demo && (
        <div className="p-acts">
          <button type="button" className="btn sm blk" onClick={() => act(() => api(base + '/demo-deliver', { method: 'POST' }), `${orderNo} 출고 ${s.shipmentNo}: 배송 완료 처리했습니다(연습용).`)}>배송 완료</button>
          <small className="sub">연습용: 택배사 배송 완료 웹훅 대신{s.shippedAt && ` · ${dt(s.shippedAt)} 집하`}</small>
        </div>
      )}
      {s.status === 'DELIVERED' && <small className="sub">{s.deliveredAt && dt(s.deliveredAt) + ' '}배송 완료 · 7일 뒤 자동 구매 확정</small>}
    </div>
  )
}
