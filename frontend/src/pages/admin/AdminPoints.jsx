import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { MEMBER_STATUS } from './AdminMembers.jsx'
import { at, Pager, useAdmin } from './AdminApp.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

const MAX = 100000
const digits = (s) => s.replace(/\D/g, '').slice(0, 9)
const sign = (n) => (n > 0 ? '+' : '−') + won(Math.abs(n)) + 'P'

/** 포인트 관리: 여러 회원에게 지급, 한 회원의 내역 보기와 회수. 사유는 고객의 포인트 내역에도 보임 */
export default function AdminPoints() {
  const [params, setParams] = useSearchParams()
  const member = params.get('member') || ''
  const [d, setD] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)

  const load = useCallback(async (page = 1) => {
    if (!member) { setD(null); return }
    try {
      setD(await api('/admin/points/view', { method: 'POST', body: { memberId: member, page } }))
    } catch (e) {
      setD(null)
      setMsg({ err: true, text: e.message })
    }
  }, [member])
  useEffect(() => { load() }, [load])

  /** 성공하면 응답, 실패하면 null */
  const send = async (path, body) => {
    setBusy(true)
    setMsg(null)
    try {
      const r = await api('/admin/points' + path, { method: 'POST', body })
      setMsg({ text: r.message })
      await load()
      return r
    } catch (e) {
      setMsg({ err: true, text: e.message })
      return null
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <h1 className="pt">포인트 지급 · 회수</h1>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      <Give key={member} member={member} send={send} busy={busy} />
      <section className="box">
        <h3>회원 포인트 내역 · 회수</h3>
        <Find key={member} member={member} go={(id) => { setMsg(null); if (id === member) load(); else setParams(id ? { member: id } : {}) }} />
        {d && <Held d={d} load={load} send={send} busy={busy} />}
      </section>
    </>
  )
}

function Give({ member, send, busy }) {
  const [ids, setIds] = useState(member)
  const [amount, setAmount] = useState('')
  const [reason, setReason] = useState('')
  const [failed, setFailed] = useState([])
  const list = [...new Set(ids.toLowerCase().split(/[\s,]+/).filter(Boolean))]
  const n = Number(amount)
  const submit = async (e) => {
    e.preventDefault()
    const r = await send('/give', { memberIds: list, amount: n, reason })
    if (!r) return
    setFailed(r.failed)
    setIds(r.failed.map((f) => f.memberId).join('\n'))
    if (r.failed.length === 0) { setAmount(''); setReason('') }
  }
  return (
    <section className="box ad-new">
      <h3>포인트 지급 <Info>한 번에 최대 100명, 1인당 {won(MAX)}P까지 지급할 수 있습니다. 지급일로부터 1년간 사용할 수 있으며 등급 점수에는 반영되지 않습니다.</Info></h3>
      <form onSubmit={submit}>
        <textarea className="ta" rows="3" value={ids} onChange={(e) => setIds(e.target.value)} placeholder="회원 아이디 (여러 명인 경우 줄바꿈 또는 쉼표로 구분)" aria-label="지급할 회원 아이디" />
        <input className="in" value={amount && won(n)} onChange={(e) => setAmount(digits(e.target.value))} placeholder="한 사람에게 줄 포인트" aria-label="지급할 포인트" inputMode="numeric" />
        <input className="in" value={reason} maxLength={150} onChange={(e) => setReason(e.target.value)} placeholder="지급 사유 (고객에게 공개)" aria-label="지급 사유" />
        {n > MAX && <p className="pp-warn">한 사람에 {won(MAX)}P까지 지급할 수 있습니다.</p>}
        <div className="p-acts"><button type="submit" className="btn sm blk" disabled={busy || !list.length || list.length > 100 || !n || n > MAX || !reason.trim()}>{list.length && n ? `${won(list.length)}명에게 ${won(n)}P씩 지급 (모두 ${won(list.length * n)}P)` : '지급'}</button></div>
      </form>
      {failed.length > 0 && <ul className="ad-fail">{failed.map((f) => <li key={f.memberId}><b>{f.memberId}</b> {f.reason}</li>)}</ul>}
    </section>
  )
}

function Find({ member, go }) {
  const [id, setId] = useState(member)
  return (
    <form className="p-search ad-find" onSubmit={(e) => { e.preventDefault(); go(id.trim().toLowerCase()) }}>
      <input className="in sm" value={id} maxLength={20} onChange={(e) => setId(e.target.value)} placeholder="회원 아이디 전체" aria-label="포인트를 볼 회원 아이디" />
      <button type="submit" className="btn sm" disabled={!id.trim()}>찾기</button>
    </form>
  )
}

function Held({ d, load, send, busy }) {
  const { user } = useAdmin()
  const [amount, setAmount] = useState('')
  const [reason, setReason] = useState('')
  const p = d.points
  const n = Number(amount)
  const take = async (e) => {
    e.preventDefault()
    if (await send('/take', { memberId: d.memberId, amount: n, reason })) { setAmount(''); setReason('') }
  }
  return (
    <>
      <p className="ad-pt"><b>{user.permissions.includes('MEMBER_VIEW') ? <Link to={'/admin/members/' + d.memberId}>{d.memberId}</Link> : d.memberId}</b> {MEMBER_STATUS[d.status]} · 보유 <b>{won(p.balance)}P</b>{p.expiringSoon > 0 && ` · ${p.expiringDays}일 안에 소멸 ${won(p.expiringSoon)}P`}</p>
      {p.balance > 0 && (
        <form className="ad-why" onSubmit={take}>
          <div className="ad-amt"><input className="in" value={amount && won(n)} onChange={(e) => setAmount(digits(e.target.value))} placeholder="회수할 포인트" aria-label="회수할 포인트" inputMode="numeric" />
            <button type="button" className="btn sm" onClick={() => setAmount(String(p.balance))}>전부</button></div>
          <input className="in" value={reason} maxLength={150} onChange={(e) => setReason(e.target.value)} placeholder="회수 사유 (고객에게 공개)" aria-label="회수 사유" />
          {n > p.balance && <p className="pp-warn">보유 포인트보다 많습니다.</p>}
          <div className="p-acts"><button type="submit" className="btn sm" disabled={busy || !n || n > p.balance || !reason.trim()}>{n ? won(n) + 'P 회수' : '회수'}</button></div>
        </form>
      )}
      <div className="tb-scroll ad-held">
        <table className="tb p-tb">
          <Cols w={[150, 0, 110, 110, 220]} />
          <thead><tr><th>일시</th><th>내용</th><th>포인트</th><th>잔액</th><th>남은 포인트 · 만료</th></tr></thead>
          <tbody>
            {p.rows.length === 0 && <tr><td colSpan="5" className="sub">내역이 없습니다.</td></tr>}
            {p.rows.map((r) => (
              <tr key={r.historyNo}>
                <td>{at(r.createdAt)}</td>
                <td className="ad-l">{r.changeName}{r.reason && <><br /><small>{r.reason}</small></>}{r.orderNo && <><br /><small>{user.permissions.includes('ORDER_MANAGE') ? <Link to={'/admin/orders/' + r.orderNo}>{r.orderNo}</Link> : r.orderNo}</small></>}</td>
                <td>{sign(r.changePoint)}</td>
                <td>{won(r.afterBalance)}P</td>
                <td>{r.remainingPoint == null ? '-' : <>{won(r.remainingPoint)}P<br /><small>{r.expiresAt.slice(0, 10)}까지</small></>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pager page={p.page} pages={p.totalPages} go={load} />
    </>
  )
}
