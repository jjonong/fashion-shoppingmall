import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, useAdmin } from './AdminApp.jsx'
import { LOG_TYPE } from './AdminLogs.jsx'
import AdminStats from './AdminStats.jsx'

const TO = { INSPECT: '/admin/products', OLD_CANCEL: '/admin/cancels', CLOSED_CLAIM: '/admin/claims?closed=true', LOCKED: '/admin/accounts', SETTLE_CONFIRMED: '/admin/settlements?status=CONFIRMED', SETTLE_HELD: '/admin/settlements?status=HELD', MEMBERS: '/admin/members?status=ACTIVE', SUSPENDED: '/admin/members?status=SUSPENDED' }
const HOT = ['INSPECT', 'OLD_CANCEL', 'CLOSED_CLAIM', 'SETTLE_CONFIRMED', 'SETTLE_HELD', 'LOCKED']
const ACTION = { REQUEST: '검수 요청', APPROVE: '승인', REJECT: '반려' }

/** 대시보드: 내 권한으로 할 일 + 방문·가입·결제 그래프 */
export default function AdminDashboard() {
  const { user } = useAdmin()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  useEffect(() => { api('/admin/dashboard').then(setData).catch((e) => setError(e.message)) }, [])
  return (
    <>
      <h1 className="pt">대시보드</h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <div className="kpis">
            {data.todos.map((t) => {
              const cls = 'kpi' + (t.count > 0 && HOT.includes(t.code) ? ' hot' : '')
              const body = <><span>{t.label}</span><b>{won(t.count)}</b></>
              return TO[t.code] ? <Link key={t.code} className={cls} to={TO[t.code]}>{body}</Link> : <div key={t.code} className={cls}>{body}</div>
            })}
          </div>
          {data.todos.length === 0 && <p className="sub">{user.roleName} 역할로 처리할 일은 아직 이 페이지에 없습니다.</p>}
          <AdminStats stats={data.stats} />
          {user.permissions.includes('PRODUCT_INSPECT') && (
            <section className="box">
              <h3>최근 검수</h3>
              <div className="tb-scroll">
                <table className="tb">
                  <thead><tr><th>일시</th><th>상품</th><th>처리</th><th>처리한 사람</th><th>사유</th></tr></thead>
                  <tbody>
                    {data.inspects.map((h, i) => (
                      <tr key={i}><td>{at(h.at)}</td><td className="ad-l"><Link className="lnk" to={`/admin/products/${h.productCode}`}>{h.productCode}</Link> {h.brandNameEn} {h.productName}</td><td>{ACTION[h.actionType]}</td><td>{h.actor}</td><td className="ad-l">{h.reason || '-'}</td></tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          )}
          <section className="box">
            <h3>내 접속 기록</h3>
            <div className="tb-scroll">
              <table className="tb">
                <thead><tr><th>일시</th><th>업무</th><th>내용</th><th>접속 IP</th></tr></thead>
                <tbody>{data.myLogs.map((l) => <tr key={l.logNo}><td>{at(l.createdAt)}</td><td>{LOG_TYPE[l.accessType]}</td><td className="ad-l">{l.accessDetail || '-'}</td><td>{l.ipAddress}</td></tr>)}</tbody>
              </table>
            </div>
          </section>
        </>
      )}
    </>
  )
}
