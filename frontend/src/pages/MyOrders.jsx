import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import MyLayout from '../components/MyLayout.jsx'
import MyOrderRow, { confirmPurchase } from '../components/MyOrderRow.jsx'

// 주문 내역: 기간·상태는 주소(?period=3&status=ALL&page=1)로, 서버가 거름
const PERIODS = [[1, '1개월'], [3, '3개월'], [6, '6개월'], [12, '1년']]
const GROUPS = [['ALL', '전체'], ['ACTIVE', '진행 중'], ['DELIVERED', '배송 완료'], ['CONFIRMED', '구매 확정'], ['CANCELLED', '취소 · 반품']]
const day = (s) => (s ? s.slice(0, 10) : '')

export default function MyOrders() {
  const { member, setCredits } = useApp()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  const [v, setV] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  useTitle('주문 내역')

  const load = () => api('/my/orders' + location.search).then((r) => { setV(r.data); setCredits(r.photoCredits) })
  useEffect(() => {
    if (member === undefined) return
    if (member === null) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search), { replace: true })
      return
    }
    load().catch((e) => setError(e.message))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member, location.search])

  const url = (change) => {
    const q = { period: v.period, status: v.status, page: 1, ...change }
    return `/mypage/orders?period=${q.period}&status=${q.status}&page=${q.page}`
  }
  const confirm = async (orderNo, i) => {
    if (busy) return
    setBusy(true)
    setMsg(null)
    try {
      const text = await confirmPurchase(api, orderNo, i)
      if (text) { setMsg({ ok: true, text }); await load() }
    } catch (e) {
      setMsg({ ok: false, text: e.message })
    } finally {
      setBusy(false)
    }
  }

  if (error) return <MyLayout><div className="msg err" role="alert">{error}</div></MyLayout>
  if (!v) return <MyLayout />

  return (
    <MyLayout summary={v.summary}>
      <h1 className="pt">주문 내역 <small>{v.total}건</small></h1>
      <div className="flt">
        <div className="chips">{PERIODS.map(([p, label]) => <Link key={p} to={url({ period: p })} className={'chip' + (v.period === p ? ' on' : '')}>{label}</Link>)}</div>
        <div className="chips">{GROUPS.map(([g, label]) => <Link key={g} to={url({ status: g })} className={'chip' + (v.status === g ? ' on' : '')}>{label}</Link>)}</div>
      </div>
      {msg && <div className={'msg' + (msg.ok ? '' : ' err')} role="status">{msg.text}</div>}
      {v.orders.length === 0 && <div className="my-empty">이 기간에 주문한 내역이 없습니다.</div>}
      {v.orders.map((o) => (
        <div className="orow" key={o.orderNo}>
          <div className="orow-h"><b>{day(o.orderedAt)}</b> <Link to={'/mypage/orders/' + o.orderNo}>{o.orderNo}</Link>
            <span className="r">
              {o.items.some((i) => i.canCancel) && <Link className="btn sm" to={'/mypage/cancels/new?order=' + o.orderNo}>주문 취소</Link>}
              {o.status === 'PAYMENT_WAITING' && <Link className="btn sm blk" to={'/order/complete/' + o.orderNo}>{o.statusText === '입금 대기' ? '입금 안내' : '결제하기'}</Link>}
              결제 {won(o.payAmount)}원 · <Link className="lnk" to={'/mypage/orders/' + o.orderNo}>주문 상세 ›</Link>
            </span>
          </div>
          {o.items.map((i) => <MyOrderRow key={i.itemNo} orderNo={o.orderNo} i={i} onConfirm={confirm} busy={busy} />)}
        </div>
      ))}
      {v.totalPages > 1 && (
        <nav className="pager">
          {Array.from({ length: v.totalPages }, (_, k) => k + 1).map((p) => <Link key={p} to={url({ page: p, period: v.period, status: v.status })} className={p === v.page ? 'on' : undefined}>{p}</Link>)}
        </nav>
      )}
      <p className="sub">배송 완료 7일 후 자동으로 구매가 확정되며, 포인트는 구매 확정 시 지급됩니다.<br />반품·교환이 진행 중인 상품은 자동 확정 대상에서 제외됩니다.<br />구매 확정 후에도 불량·파손·오배송은 배송 완료일로부터 90일 이내에 반품·교환을 신청할 수 있습니다.</p>
    </MyLayout>
  )
}
