import { useEffect, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager, useAdmin } from './AdminApp.jsx'
import { ListBar, Pick, Table } from './AdminUi.jsx'

const DAYS = [['7', '7일'], ['30', '30일'], ['90', '90일'], ['365', '1년']].map(([code, name]) => ({ code, name: '최근 ' + name }))

/** 모든 회원의 포인트 지급·사용 내역. 회원 아이디는 주소에 쓰지 않고 방문 기록 상태로만 */
export default function AdminPointHistory() {
  const { user } = useAdmin()
  const can = (p) => user.permissions.includes(p)
  const [params, setParams] = useSearchParams()
  const type = params.get('type') || ''
  const days = params.get('days') || '30'
  const page = Number(params.get('page')) || 1
  const memberId = useLocation().state?.q || ''
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  useEffect(() => {
    let alive = true
    api('/admin/points/search', { method: 'POST', body: { type, days: Number(days), memberId, page } })
      .then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [type, days, memberId, page])
  const go = (n, q = memberId) => setParams(Object.fromEntries(Object.entries({ type, days, ...n }).filter(([, v]) => v)), { state: { q } })
  return (
    <>
      <h1 className="pt">포인트 내역</h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <section className="box st-now-box ad-now" aria-label="합계">
            <div><span>적립·환원</span><b>+{won(data.plus)}<small>P</small></b></div>
            <div><span>사용·소멸·회수</span><b>−{won(data.minus)}<small>P</small></b></div>
          </section>
          <ListBar total={data.total} q={memberId} onSearch={(q) => go({}, q)} placeholder="회원 아이디 전체" maxLength={20}>
            <Pick label="기간" value={days} onChange={(d) => go({ days: d })} items={DAYS} />
            <Pick label="처리 구분" all="모든 구분" value={type} onChange={(t) => go({ type: t })} items={data.types} />
          </ListBar>
          <Table cols={[150, 110, 110, 0, 100, 100, 120]} head={['일시', '회원', '처리 구분', '사유', '포인트', '잔액', '처리자']} rows={data.rows} empty="조건에 맞는 내역이 없습니다.">
            {data.rows.map((r, i) => (
              <tr key={i}>
                <td>{at(r.at)}</td>
                <td>{can('MEMBER_VIEW') ? <Link className="lnk" to={'/admin/members/' + r.memberId}>{r.memberId}</Link> : r.memberId}</td>
                <td>{r.changeName}</td>
                <td className="ad-l">{r.reason || '-'}{r.orderNo && <><br /><small><Link to={'/admin/orders/' + r.orderNo}>{r.orderNo}</Link></small></>}</td>
                <td>{r.changePoint > 0 ? '+' : '−'}{won(Math.abs(r.changePoint))}P</td>
                <td>{won(r.afterBalance)}P</td>
                <td>{r.actor}</td>
              </tr>
            ))}
          </Table>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
