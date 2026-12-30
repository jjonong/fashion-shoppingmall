import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { ShipmentBox } from './ClaimDesk.jsx'
import { dt, useBrandQuery, usePartner } from './PartnerApp.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

const CHIPS = [['', '전체'], ['NEW', '신규 주문'], ['READY', '출고 준비'], ['INVOICED', '송장 입력'], ['SHIPPING', '배송중'], ['DELIVERED', '배송 완료']]

/**
 * 주문·출고 (시안 partner-orders.html): 한 줄 = 주문 안의 브랜드 묶음.
 * 신규 주문 → [상품 준비중 처리](출고 준비 출고) → 송장 입력 → 연습용 [집하 처리]·[배송 완료](택배사 웹훅 대신)
 */
export default function PartnerOrders() {
  const q = useBrandQuery()
  const { demo } = usePartner()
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
      <h1 className="pt">주문 · 출고 <Info>출고 건별로 송장 1개를 등록합니다. 단일 주문은 분할 출고할 수 있으며 여러 주문의 합배송은 지원하지 않습니다.</Info></h1>
      <div className="flt">
        <div className="chips">
          {CHIPS.map(([v, label]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v, page: '' })}>{label}</button>)}
        </div>
        <form className="p-search" onSubmit={(e) => { e.preventDefault(); go({ q: search.replace(/[^0-9]/g, ''), page: '' }) }}>
          <input className="in sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="주문 번호" inputMode="numeric" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
      </div>
      {notice && <div className="msg">{notice}</div>}
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="sub p-count">{won(data.total)}건</p>
          <div className="tb-scroll">
            <table className="tb p-tb p-orders">
              <Cols w={[152, 0, 116, 320]} />
              <thead><tr><th>주문 번호</th><th>상품</th><th>받는 분</th><th>출고 · 송장</th></tr></thead>
              <tbody>
                {data.rows.length === 0 && <tr><td colSpan={4}>조건에 맞는 주문이 없습니다.</td></tr>}
                {data.rows.map((r) => <OrderRow key={r.orderNo + r.brandId} r={r} carriers={data.carriers} act={act} demo={demo} />)}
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

function OrderRow({ r, carriers, act, demo }) {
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
        {r.addressChangedAt && <><br /><small className="p-warn">배송지 변경 {dt(r.addressChangedAt)}</small></>}
        <br /><button type="button" className="lnk" onClick={openReceiver}>{receiver ? '닫기' : '연락처 · 주소 보기'}</button>
        {error && <small className="err-t">{error}</small>}
        {receiver && (
          <p className="p-recv">
            {receiver.recipientPhone || '연락처 없음(예시 데이터)'}<br />({receiver.zipcode}) {receiver.address1} {receiver.address2}
            {receiver.deliveryRequest && <><br /><small>{receiver.deliveryRequest}</small></>}
            <br /><small className="sub">주문자 {receiver.ordererName} · 열람 내역이 기록되었습니다</small>
          </p>
        )}
      </td>
      <td style={{ textAlign: 'left' }}>
        {r.canPrepare && (
          <div className="p-ship">
            <span className="st st-ORDERED">신규 주문</span>
            <button type="button" className="btn sm blk" onClick={() => act(() => api(`/partner/orders/${r.orderNo}/brands/${r.brandId}/prepare`, { method: 'POST' }), `${r.orderNo} 상품 준비 중으로 변경하고 출고 건을 생성했습니다.`)}>상품 준비중 처리</button>
          </div>
        )}
        {r.prepareBlock && <p className="p-warn">{r.prepareBlock} <Link className="lnk" to="/partner/cancels">취소 신청 보기</Link></p>}
        {r.shipments.map((s) => <ShipmentBox key={s.shipmentNo} orderNo={r.orderNo} s={s} carriers={carriers} act={act} demo={demo} base={`/partner/shipments/${r.orderNo}/${s.shipmentNo}`} />)}
        {!r.canPrepare && !r.prepareBlock && r.shipments.length === 0 && <small className="sub">출고 없음</small>}
      </td>
    </tr>
  )
}
