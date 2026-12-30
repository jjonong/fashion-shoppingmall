import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at } from './AdminApp.jsx'
import { AUTO_TYPE, COUPON_STATE, COUPON_TYPE, discount, ISSUE_TYPE } from './AdminCoupons.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

const HELD = { ACTIVE: '사용 가능', USED: '사용', EXPIRED: '만료', REVOKED: '회수' }
const ACTION = {
  PAUSE: ['발급 중지', '발급을 일시 중지합니다. 이후 발급을 재개할 수 있습니다.'],
  RESUME: ['발급 재개', '발급 기간 내에는 즉시 발급이 재개됩니다.'],
  END: ['발급 종료', '현재 시각으로 발급을 종료합니다. 종료 후에는 발급을 재개할 수 없습니다.'],
}

/** 쿠폰 상세: 조건·발급 현황, 발급 중지·종료, 회원에게 지급·회수 */
export default function AdminCoupon() {
  const { code } = useParams()
  const [d, setD] = useState(null)
  const [msg, setMsg] = useState(null)
  const [open, setOpen] = useState(null)
  const [busy, setBusy] = useState(false)
  const base = `/admin/coupons/${code}`
  const load = useCallback(() => api(`/admin/coupons/${code}`).then(setD).catch((e) => setMsg({ err: true, text: e.message })), [code])
  useEffect(() => { load() }, [load])

  /** 성공하면 응답, 실패하면 null */
  const send = async (path, body) => {
    setBusy(true)
    setMsg(null)
    try {
      const r = await api(base + path, { method: 'POST', body })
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

  if (!d) return <><h1 className="pt">쿠폰</h1>{msg && <div className="msg err">{msg.text}</div>}</>
  const c = d.coupon
  const ended = d.state === 'ENDED'
  const actions = ended ? [] : [c.status === 'PAUSED' ? 'RESUME' : 'PAUSE', ...(d.state === 'SCHEDULED' ? [] : ['END'])]
  const s = d.stats
  return (
    <>
      <h1 className="pt">{c.couponName} <small>{c.couponCode}</small></h1>
      <p><Link className="lnk" to="/admin/coupons">쿠폰 목록</Link></p>
      <div className="p-acts ad-bar">
        <Link className="btn sm" to={`${base}/edit`}>수정</Link>
        {actions.map((a) => <button key={a} type="button" className="btn sm" onClick={() => setOpen(a)}>{ACTION[a][0]}</button>)}
      </div>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {open && (
        <section className="box ad-new ad-form">
          <h3>{ACTION[open][0]}</h3>
          <p className="sub">{ACTION[open][1]} 이미 발급된 쿠폰은 유효기간까지 사용할 수 있습니다.</p>
          <div className="p-acts">
            <button type="button" className="btn sm blk" disabled={busy} onClick={async () => { await send('/state', { action: open }); setOpen(null) }}>{ACTION[open][0]}</button>
            <button type="button" className="btn sm" onClick={() => setOpen(null)}>닫기</button>
          </div>
        </section>
      )}
      <section className="box">
        <h3>발급 현황</h3>
        <table className="tb kv"><tbody>
          <Row l="상태">{COUPON_STATE[d.state]}</Row>
          <Row l="발급">{won(c.issuedCount)}장{c.issueLimitCount ? ` / ${won(c.issueLimitCount)}장` : ' (수량 제한 없음)'}</Row>
          <Row l="받은 쿠폰">사용 가능 {won(s.activeCount)} · 사용 {won(s.usedCount)} · 만료 {won(s.expiredCount)} · 회수 {won(s.revokedCount)}</Row>
          <Row l="할인한 금액">{won(s.discountAmount)}원{s.brandBurdenAmount > 0 && ` (브랜드 부담 ${won(s.brandBurdenAmount)}원)`}</Row>
        </tbody></table>
      </section>
      <section className="box">
        <h3>쿠폰 조건</h3>
        <table className="tb kv"><tbody>
          <Row l="할인">{COUPON_TYPE[c.couponType]} 쿠폰 · {discount(c)}</Row>
          <Row l="최소 주문 금액">{c.minOrderAmount ? won(c.minOrderAmount) + '원' : '없음'}</Row>
          <Row l="브랜드">{d.brandNameEn ?? '전체'}</Row>
          <Row l="적용 대상">{d.targets.length === 0 ? '전체 상품' : d.targets.map((t, i) => <div key={i}>{t.excluded && <b className="pp-warn">제외 </b>}{t.name} <small className="sub">{t.productCode ?? '카테고리'}</small></div>)}</Row>
          <Row l="비용 부담">{c.burdenType === 'PLATFORM' ? '플랫폼' : c.burdenType === 'BRAND' ? '브랜드' : `공동 부담 (브랜드 ${c.brandBurdenRate}%)`}</Row>
          <Row l="발급 방식">{ISSUE_TYPE[c.issueType]}{c.autoIssueType && ` · ${AUTO_TYPE[c.autoIssueType]}`}{c.promoCode && ` · ${c.promoCode}`}{c.gradeCode && ` · ${c.gradeCode} 등급만`}</Row>
          <Row l="회원당 발급">{c.perMemberLimit}장</Row>
          <Row l="발급 기간">{at(c.issueStartAt)} ~ {c.issueEndAt ? at(c.issueEndAt) : '계속'}</Row>
          <Row l="사용 기한">{c.validDays ? `받은 날부터 ${c.validDays}일` : at(c.validEndAt) + '까지'}</Row>
          <Row l="마지막 수정">{at(c.updatedAt)} · {c.updatedBy}</Row>
        </tbody></table>
      </section>
      {c.issueType === 'ADMIN' && !ended && <Give send={send} busy={busy} />}
      <Take base={base} send={send} busy={busy} />
    </>
  )
}

function Row({ l, children }) {
  return <tr><th>{l}</th><td>{children}</td></tr>
}

function Give({ send, busy }) {
  const [ids, setIds] = useState('')
  const [reason, setReason] = useState('')
  const [failed, setFailed] = useState([])
  const list = ids.split(/[\s,]+/).filter(Boolean)
  const submit = async (e) => {
    e.preventDefault()
    const r = await send('/give', { memberIds: list, reason })
    if (r) { setFailed(r.failed); setIds(r.failed.map((f) => f.memberId).join('\n')); if (r.failed.length === 0) setReason('') }
  }
  return (
    <section className="box ad-new">
      <h3>회원에게 지급 <Info>1인당 1매씩, 한 번에 최대 100명에게 지급할 수 있습니다.</Info></h3>
      <form onSubmit={submit}>
        <textarea className="ta" rows="4" value={ids} onChange={(e) => setIds(e.target.value)} placeholder="회원 아이디 (여러 명인 경우 줄바꿈 또는 쉼표로 구분)" aria-label="회원 아이디" />
        <input className="in" value={reason} maxLength={200} onChange={(e) => setReason(e.target.value)} placeholder="지급 사유" aria-label="지급 사유" />
        <div className="p-acts"><button type="submit" className="btn sm blk" disabled={busy || !list.length || list.length > 100 || !reason.trim()}>{list.length > 0 ? `${won(list.length)}명에게 지급` : '지급'}</button></div>
      </form>
      {failed.length > 0 && <ul className="ad-fail">{failed.map((f) => <li key={f.memberId}><b>{f.memberId}</b> {f.reason}</li>)}</ul>}
    </section>
  )
}

function Take({ base, send, busy }) {
  const [id, setId] = useState('')
  const [held, setHeld] = useState(null)
  const [no, setNo] = useState(null)
  const [reason, setReason] = useState('')
  const [error, setError] = useState(null)
  const find = async (memberId) => {
    setNo(null)
    setError(null)
    try {
      setHeld(await api(base + '/held', { method: 'POST', body: { memberId } }))
    } catch (e) {
      setHeld(null)
      setError(e.message)
    }
  }
  const revoke = async (e) => {
    e.preventDefault()
    if (await send('/revoke', { memberId: held.memberId, memberCouponNo: no, reason })) { setReason(''); await find(held.memberId) }
  }
  return (
    <section className="box">
      <h3>회원이 받은 쿠폰 · 회수</h3>
      <form className="p-search ad-find" onSubmit={(e) => { e.preventDefault(); find(id.trim()) }}>
        <input className="in sm" value={id} maxLength={20} onChange={(e) => setId(e.target.value)} placeholder="회원 아이디" aria-label="회수할 회원 아이디" />
        <button type="submit" className="btn sm" disabled={!id.trim()}>찾기</button>
      </form>
      {error && <p className="pp-warn">{error}</p>}
      {held && held.coupons.length === 0 && <p className="sub">{held.memberId} 회원은 이 쿠폰을 받지 않았습니다.</p>}
      {held && held.coupons.length > 0 && (
        <div className="tb-scroll ad-held">
          <table className="tb p-tb">
            <Cols w={[0, 160, 160, 120, 270]} />
            <thead><tr><th>회원</th><th>받은 일시</th><th>사용 기한</th><th>상태</th><th>처리</th></tr></thead>
            <tbody>{held.coupons.map((h) => (
              <tr key={h.memberCouponNo}><td>{held.memberId}</td><td>{at(h.createdAt)}</td><td>{at(h.expiresAt)}</td><td>{HELD[h.status]}{(h.usedAt || h.revokedAt) && <><br /><small>{at(h.usedAt ?? h.revokedAt)}</small></>}</td>
                <td>{h.status === 'ACTIVE' ? <button type="button" className="btn sm" onClick={() => setNo(h.memberCouponNo)}>회수</button> : '-'}</td></tr>
            ))}</tbody>
          </table>
        </div>
      )}
      {no != null && (
        <form className="ad-why" onSubmit={revoke}>
          <input className="in" value={reason} maxLength={200} onChange={(e) => setReason(e.target.value)} placeholder="회수 사유" aria-label="회수 사유" autoFocus />
          <div className="p-acts"><button type="submit" className="btn sm blk" disabled={busy || !reason.trim()}>회수</button><button type="button" className="btn sm" onClick={() => setNo(null)}>닫기</button></div>
        </form>
      )}
    </section>
  )
}
