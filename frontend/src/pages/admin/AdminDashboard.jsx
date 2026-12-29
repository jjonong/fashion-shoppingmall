import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, useAdmin } from './AdminApp.jsx'
import { LOG_TYPE } from './AdminLogs.jsx'
import AdminStats from './AdminStats.jsx'

const TO = { INSPECT: '/admin/products', OLD_CANCEL: '/admin/cancels', CLOSED_CLAIM: '/admin/claims?closed=true', LOCKED: '/admin/accounts', SETTLE_CONFIRMED: '/admin/settlements?status=CONFIRMED', SETTLE_HELD: '/admin/settlements?status=HELD', MEMBERS: '/admin/members?status=ACTIVE', SUSPENDED: '/admin/members?status=SUSPENDED' }
const HOT = ['INSPECT', 'OLD_CANCEL', 'CLOSED_CLAIM', 'SETTLE_CONFIRMED', 'SETTLE_HELD', 'LOCKED']
const ACTION = { REQUEST: '검수 요청', APPROVE: '승인', REJECT: '반려' }

const CARD = { ORDER: '주문', CLAIM: '취소 · 반품 · 교환', PRODUCT: '상품' }
const OPEN = {
  PAYMENT_WAITING: '/admin/orders?status=PAYMENT_WAITING', ORDERED: '/admin/shippings?status=ORDERED', PREPARING: '/admin/shippings?status=PREPARING', SHIPPING: '/admin/shippings?status=SHIPPING',
  CANCEL: '/admin/cancels', RETURN: '/admin/claims?type=RETURN&status=REQUESTED', EXCHANGE: '/admin/claims?type=EXCHANGE&status=REQUESTED',
  ON_SALE: '/admin/goods?state=ON_SALE', SOLD_OUT: '/admin/goods?state=SOLD_OUT', RESTOCK: '/admin/restocks?state=WAITING',
  UNANSWERED: '/admin/questions?status=WAITING', TODAY_REVIEW: '/admin/reviews',
}

/** 오늘의 현황: 주문 / 취소·반품·교환 / 상품 상자와 문의·후기 줄. 숫자를 누르면 그 목록 */
function Desk({ cards }) {
  const feedback = cards.find((c) => c.code === 'FEEDBACK')
  return (
    <>
      <div className="ad-desk">
        {cards.filter((c) => CARD[c.code]).map((c) => (
          <section key={c.code} className="box" style={{ '--n': c.items.length }}>
            <h3>{CARD[c.code]}</h3>
            <div>{c.items.map((i) => <Link key={i.code} to={OPEN[i.code]} className={i.count ? undefined : 'zero'}><b>{won(i.count)}</b><span>{i.label}</span></Link>)}</div>
          </section>
        ))}
      </div>
      {feedback && <section className="box ad-fb" aria-label="문의와 후기">{feedback.items.map((i) => <Link key={i.code} to={OPEN[i.code]}><span>{i.label}</span><b>{won(i.count)}<small>건</small></b></Link>)}</section>}
    </>
  )
}

const LATEST = [['orders', '최근 주문', '/admin/orders', (r) => '/admin/orders/' + r.id], ['questions', '최근 상품 문의', '/admin/questions', (r) => '/admin/questions?q=' + r.id], ['reviews', '최근 상품 후기', '/admin/reviews', (r) => '/admin/reviews?q=' + r.id]]

function Recents({ recents }) {
  const shown = LATEST.filter(([k]) => recents[k])
  if (!shown.length) return null
  return (
    <div className="ad-late">
      {shown.map(([k, title, more, to]) => (
        <section key={k} className="box">
          <h3>{title}<Link className="lnk" to={more}>더보기</Link></h3>
          <ul>{recents[k].length === 0 && <li className="sub">아직 없습니다.</li>}{recents[k].map((r, i) => <li key={i}><Link to={to(r)}>{r.title}</Link><span>{r.note}</span><time>{at(r.at).slice(5)}</time></li>)}</ul>
        </section>
      ))}
    </div>
  )
}

/** 대시보드: 오늘의 현황 → 방문·가입·결제 그래프 → 최근 목록 → 내 권한으로 할 일 */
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
          {data.cards.length > 0 && <Desk cards={data.cards} />}
          <AdminStats stats={data.stats} />
          <Recents recents={data.recents} />
          {data.todos.length > 0 && <h2 className="ad-h2">처리할 일</h2>}
          <div className="kpis">
            {data.todos.map((t) => {
              const cls = 'kpi' + (t.count > 0 && HOT.includes(t.code) ? ' hot' : '')
              const body = <><span>{t.label}</span><b>{won(t.count)}</b></>
              return TO[t.code] ? <Link key={t.code} className={cls} to={TO[t.code]}>{body}</Link> : <div key={t.code} className={cls}>{body}</div>
            })}
          </div>
          {data.todos.length === 0 && <p className="sub">{user.roleName} 역할로 처리할 일은 아직 이 페이지에 없습니다.</p>}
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
