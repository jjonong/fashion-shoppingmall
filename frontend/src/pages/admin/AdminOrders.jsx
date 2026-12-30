import { useEffect, useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'
import { State, Tabs } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

export const ORDER_STATUS = { PAYMENT_WAITING: '결제 대기', PAID: '결제 완료', CANCELLED: '취소' }

/** 주문 찾기: 검색어는 휴대폰 번호일 수 있어 주소에 쓰지 않고 방문 기록 상태로만 */
export default function AdminOrders() {
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const page = Number(params.get('page')) || 1
  const q = useLocation().state?.q || ''
  const navigate = useNavigate()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [search, setSearch] = useState(q)

  useEffect(() => {
    let alive = true
    api('/admin/orders/search', { method: 'POST', body: { q, status, page } })
      .then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [q, status, page])

  const go = (n, nextQ = q) => setParams(Object.fromEntries(Object.entries({ status, ...n }).filter(([, v]) => v)), { state: { q: nextQ } })
  return (
    <>
      <h1 className="pt">{status === 'PAYMENT_WAITING' ? '결제 대기' : '전체 주문'} <Info>주문 번호는 앞자리만 입력해도 검색할 수 있습니다. 회원 아이디, 주문자 휴대폰 번호, 카드 승인번호, 송장 번호는 전체를 정확히 입력해 주십시오.</Info></h1>
      <Tabs label="주문 상태" value={status} onChange={(v) => go({ status: v })} items={[['', '전체', data?.counts.ALL], ...Object.entries(ORDER_STATUS).map(([v, l]) => [v, l, data?.counts[v]])]} />
      <div className="flt">
        <form className="p-search ad-find" onSubmit={(e) => { e.preventDefault(); go({}, search.trim()) }}>
          <input className="in sm" value={search} maxLength={40} onChange={(e) => setSearch(e.target.value)} placeholder="주문 번호·회원 아이디·휴대폰·승인번호·송장" aria-label="주문 찾기" autoComplete="off" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
      </div>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="p-count sub">{won(data.total)}건</p>
          <div className="tb-scroll">
            <table className="tb p-tb">
              <Cols w={[160, 110, 0, 130, 140, 90]} />
              <thead><tr><th>주문 번호</th><th>주문자</th><th>상품</th><th>결제 금액</th><th>상태</th><th></th></tr></thead>
              <tbody>
                {data.rows.length === 0 && <tr><td colSpan="6" className="sub">주문이 없습니다.</td></tr>}
                {data.rows.map((o) => (
                  <tr key={o.orderNo}>
                    <td>{o.orderNo}<br /><small>{at(o.orderedAt)}</small></td>
                    <td>{o.ordererName}<br /><small>{o.memberId || '비회원'}</small></td>
                    <td className="ad-l">{o.productName}{o.itemCount > 1 && ` 외 ${o.itemCount - 1}개`}</td>
                    <td>{won(o.payAmount)}원</td>
                    <td><State code={o.status}>{ORDER_STATUS[o.status]}</State>{o.openWork > 0 && <><br /><b className="pp-warn">처리 중인 신청 {o.openWork}</b></>}</td>
                    <td><button type="button" className="btn sm" onClick={() => navigate('/admin/orders/' + o.orderNo)}>보기</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
