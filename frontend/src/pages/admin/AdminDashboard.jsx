import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api.js'
import { at, useAdmin } from './AdminApp.jsx'
import { LOG_TYPE } from './AdminLogs.jsx'
import Board from '../../components/Board.jsx'
import { chartBoxes } from '../../components/DeskCharts.jsx'
import { goalBox } from '../../components/SalesGoal.jsx'
import { Count } from '../../components/Motion.jsx'
import Hello, { trendOf } from '../../components/Hello.jsx'
import { useLive } from '../../components/useLive.jsx'
import { DESK_ICON } from './adminMenu.jsx'
import { statBoxes } from './AdminStats.jsx'

const TO = { INSPECT: '/admin/products', OLD_CANCEL: '/admin/cancels', CLOSED_CLAIM: '/admin/claims?closed=true', LOCKED: '/admin/accounts', SETTLE_CONFIRMED: '/admin/settlements?status=CONFIRMED', SETTLE_HELD: '/admin/settlements?status=HELD', MEMBERS: '/admin/members?status=ACTIVE', SUSPENDED: '/admin/members?status=SUSPENDED' }
const HOT = ['INSPECT', 'OLD_CANCEL', 'CLOSED_CLAIM', 'SETTLE_CONFIRMED', 'SETTLE_HELD', 'LOCKED']
const ACTION = { REQUEST: '검수 요청', APPROVE: '승인', REJECT: '반려' }

const CARD = { ORDER: '주문', CLAIM: '취소 · 반품 · 교환', PRODUCT: '상품', FEEDBACK: '문의 · 후기' }
const OPEN = {
  PAYMENT_WAITING: '/admin/orders?status=PAYMENT_WAITING', ORDERED: '/admin/shippings?status=ORDERED', PREPARING: '/admin/shippings?status=PREPARING', SHIPPING: '/admin/shippings?status=SHIPPING',
  CANCEL: '/admin/cancels', RETURN: '/admin/claims?type=RETURN&status=REQUESTED', EXCHANGE: '/admin/claims?type=EXCHANGE&status=REQUESTED',
  ON_SALE: '/admin/goods?state=ON_SALE', SOLD_OUT: '/admin/goods?state=SOLD_OUT', RESTOCK: '/admin/restocks?state=WAITING',
  UNANSWERED: '/admin/questions?status=WAITING', TODAY_REVIEW: '/admin/reviews',
}

/** 숫자가 어떻게 나뉘는지 보여 주는 막대. 재입고 신청은 상품 수가 아니라 신청 수라 뺌 */
function Share({ items }) {
  const parts = items.filter((i) => i.code !== 'RESTOCK')
  return <p className="ds-bar" aria-hidden="true">{parts.map((i, k) => i.count > 0 && <i key={i.code} data-t={k} style={{ flexGrow: i.count }} title={`${i.label} ${i.count}`} />)}</p>
}

/** 오늘의 현황 상자: 주문 / 취소·반품·교환 / 상품, 문의·후기를 한 줄에. 숫자를 누르면 그 목록 */
function deskBoxes(cards) {
  return cards.map((c) => ({
    id: c.code === 'FEEDBACK' ? 'feedback' : 'desk-' + c.code, title: CARD[c.code], w: 12 / cards.length, min: 3,
    el: (
      <div className="ad-desk">
        <section className="box" style={{ '--n': c.items.length }}>
          <h3><i className="gl-ic" aria-hidden="true">{DESK_ICON[c.code]}</i>{CARD[c.code]}</h3>
          <div>{c.items.map((i, k) => <Link key={i.code} to={OPEN[i.code]} className={i.count ? undefined : 'zero'}><b><Count n={i.count} /></b><span>{i.code !== 'RESTOCK' && c.code !== 'FEEDBACK' && <i className="ds-dot" data-t={k} />}{i.label}</span></Link>)}</div>
          {c.code !== 'FEEDBACK' && <Share items={c.items} /> /* 문의와 후기는 더해서 나눌 수 있는 수가 아님 */}
        </section>
      </div>
    ),
  }))
}

const LATEST = [['orders', '최근 주문', '/admin/orders', (r) => '/admin/orders/' + r.id], ['questions', '최근 상품 문의', '/admin/questions', (r) => '/admin/questions?q=' + r.id], ['reviews', '최근 상품 후기', '/admin/reviews', (r) => '/admin/reviews?q=' + r.id]]

const recentBoxes = (recents) => LATEST.filter(([k]) => recents[k]).map(([k, title, more, to]) => ({
  id: 'recent-' + k, title, w: 4, min: 3,
  el: (
    <div className="ad-late">
      <section className="box">
        <h3>{title}<Link className="lnk" to={more}>더보기</Link></h3>
        <ul>{recents[k].length === 0 && <li className="sub">아직 없습니다.</li>}{recents[k].map((r, i) => <li key={i}><Link to={to(r)}>{r.title}</Link><span>{r.note}</span><time>{at(r.at).slice(5)}</time></li>)}</ul>
      </section>
    </div>
  ),
}))

const todoBox = (todos) => ({
  id: 'todos', title: '처리할 일', w: 12, min: 3,
  el: (
    <section className="box">
      <h3>처리할 일</h3>
      <div className="kpis" style={{ '--n': Math.ceil(todos.length / 2) }}>
        {todos.map((t) => {
          const cls = 'kpi' + (t.count > 0 && HOT.includes(t.code) ? ' hot' : '')
          const body = <><span>{t.label}</span><b><Count n={t.count} /></b></>
          return TO[t.code] ? <Link key={t.code} className={cls} to={TO[t.code]}>{body}</Link> : <div key={t.code} className={cls}>{body}</div>
        })}
      </div>
    </section>
  ),
})

/** 대시보드: 오늘의 현황 → 방문·가입·결제 그래프 → 최근 목록 → 내 권한으로 할 일 (기본 배치, 옮기고 크기를 바꿀 수 있음) */
export default function AdminDashboard() {
  const { user } = useAdmin()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  useEffect(() => { api('/admin/dashboard').then(setData).catch((e) => setError(e.message)) }, [])
  const live = useLive('/admin/dashboard', setData)
  if (!data) return <><h1 className="pt">대시보드</h1>{error && <div className="msg err">{error}</div>}</>
  const inspect = user.permissions.includes('PRODUCT_INSPECT')
  const waiting = [...data.todos.filter((t) => HOT.includes(t.code) && !['OLD_CANCEL', 'CLOSED_CLAIM'].includes(t.code)) /* 이 둘은 아래 취소·반품 요청에 이미 들어 있음 */, ...(data.cards.find((c) => c.code === 'FEEDBACK')?.items.filter((i) => i.code === 'UNANSWERED') || []), ...(data.cards.find((c) => c.code === 'CLAIM')?.items || [])]
  const stats = statBoxes(data.stats)
  const items = [
    { id: 'hello', title: '인사', w: 12, min: 12, el: <Hello name={user.name} jobs={waiting.map((t) => ({ label: t.label, count: t.count, to: TO[t.code] || OPEN[t.code] }))} trend={trendOf(data.stats.days, 'paidOrders', '결제 완료', '건')} cards={stats.cards} /> },
    ...(data.goal ? [goalBox({ goal: data.goal, path: '/admin/sales-goals', base: '매출은 결제 금액에서 환불 금액을 뺀 값입니다.' })] : []),
    data.goal ? stats.main : { ...stats.main, w: 6 },
    ...(data.goal ? [] : [stats.paid]),
    ...deskBoxes(data.cards),
    ...(data.goal ? [stats.paid] : []),
    ...chartBoxes({
      charts: data.charts, rankTo: '/admin/stats/ranking', stockTo: '/admin/stocks?state=LOW', link: (code) => (inspect ? '/admin/products/' + code : null),
      flow: data.cards.find((c) => c.code === 'ORDER')?.items.map((i) => ({ label: i.label, count: i.count, to: OPEN[i.code] })),
    }),
    ...recentBoxes(data.recents),
    ...(data.todos.length ? [todoBox(data.todos)] : []),
    ...(inspect ? [{ id: 'inspects', title: '최근 검수', w: 12, min: 4, el: (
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
    ) }] : []),
    { id: 'logs', title: '내 접속 기록', w: 12, min: 4, el: (
      <section className="box">
        <h3>내 접속 기록</h3>
        <div className="tb-scroll">
          <table className="tb">
            <thead><tr><th>일시</th><th>업무</th><th>내용</th><th>접속 IP</th></tr></thead>
            <tbody>{data.myLogs.map((l) => <tr key={l.logNo}><td>{at(l.createdAt)}</td><td>{LOG_TYPE[l.accessType]}</td><td className="ad-l">{l.accessDetail || '-'}</td><td>{l.ipAddress}</td></tr>)}</tbody>
          </table>
        </div>
      </section>
    ) },
  ]
  return (
    <>
      <Board title="대시보드" name={'admin-' + user.adminId} items={items} live={live} />
      {data.todos.length === 0 && <p className="sub">{user.roleName} 역할로 처리할 일은 아직 이 페이지에 없습니다.</p>}
    </>
  )
}
