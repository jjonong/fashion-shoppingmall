import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, useAdmin } from './AdminApp.jsx'
import { MEMBER_STATUS } from './AdminMembers.jsx'

const CHANNEL = { PC_WEB: 'PC 웹', MOBILE_WEB: '모바일 웹', APP_IOS: '아이폰 앱', APP_ANDROID: '안드로이드 앱' }
const METHOD = { PASSWORD: '비밀번호', AUTO_LOGIN: '자동 로그인', KAKAO: '카카오', NAVER: '네이버', FACEBOOK: '페이스북', INSTAGRAM: '인스타그램', GOOGLE: '구글', APPLE: '애플' }
const RESULT = { SUCCESS: '성공', WRONG_PASSWORD: '비밀번호 틀림', LOCKED: '잠김', DORMANT: '휴면', SUSPENDED: '이용 정지' }
const GRADE_TYPE = { JOIN: '가입', MONTHLY: '월 산정', PROMOTION: '예외 승급', ADMIN: '운영자 조정' }
const ORDER_STATUS = { PAYMENT_WAITING: '결제 대기', PAID: '결제 완료', CANCELLED: '취소' }
const DAYS = [['7', '7일'], ['30', '30일'], ['90', '90일'], ['', '기한 없음']]

/** 회원 상세: 개인정보는 가려서 보이고, 원래 값은 권한과 사유가 있어야. 여는 것과 처리한 것이 접속 기록에 남음 */
export default function AdminMember() {
  const { id } = useParams()
  const { user } = useAdmin()
  const [data, setData] = useState(null)
  const [plain, setPlain] = useState(null) // 가림 해제한 값: 이 화면을 떠나면 사라짐
  const [msg, setMsg] = useState(null)
  const [open, setOpen] = useState(null)
  const [f, setF] = useState({ reason: '', days: '7', gradeCode: '' })
  const [busy, setBusy] = useState(false)
  const loaded = useRef(null)

  const load = useCallback(() => api(`/admin/members/${encodeURIComponent(id)}/view`, { method: 'POST', body: {} }).then(setData).catch((e) => setMsg({ err: true, text: e.message })), [id])
  useEffect(() => {
    if (loaded.current === id) return // 개발 모드가 두 번 불러 조회 기록이 두 번 남지 않게
    loaded.current = id
    setData(null); setPlain(null); setOpen(null); setMsg(null)
    load()
  }, [id, load])

  if (!data) return <><h1 className="pt">회원 상세</h1>{msg && <div className="msg err">{msg.text}</div>}<Link className="lnk" to="/admin/members">회원 목록</Link></>

  const { member: m, summary: s, score } = data
  const gone = m.status === 'WITHDRAWN'
  const manage = user.permissions.includes('MEMBER_MANAGE') && !gone
  const start = (kind) => { setOpen(kind); setMsg(null); setF({ reason: '', days: '7', gradeCode: data.gradeCode }) }
  const send = async (action, body, done) => {
    setBusy(true)
    setMsg(null)
    try {
      const r = await api(`/admin/members/${encodeURIComponent(id)}/${action}`, { method: 'POST', body: { ...body, reason: f.reason } })
      setOpen(null)
      if (action === 'unmask') setPlain(r)
      else { setMsg({ text: done }); await load() }
    } catch (e) {
      setMsg({ err: true, text: e.message })
    } finally {
      setBusy(false)
    }
  }
  const FORMS = {
    unmask: ['가림 해제', '회원의 이름, 이메일, 휴대폰 번호, 생년월일, 배송지를 조회합니다.\n조회 사유와 내역은 접속 기록에 남습니다.', () => send('unmask', {})],
    suspend: [m.status === 'SUSPENDED' ? '정지 기간 변경' : '이용 정지', '회원은 즉시 로그아웃되며 정지 기간에는 로그인할 수 없습니다.\n정지 기간은 처리 시점부터 시작되며 기존 주문은 정상 처리됩니다.', () => send('suspend', { days: f.days ? Number(f.days) : null }, '이용을 정지했습니다.')],
    lift: ['정지 해제', '바로 다시 로그인할 수 있습니다.', () => send('lift', {}, '정지를 풀었습니다.')],
    grade: ['등급 조정', '변경한 등급은 다음 달 1일 등급 산정 전까지 유지됩니다.\n등급 상향 시 해당 등급의 이번 달 쿠폰도 지급됩니다.', () => send('grade', { gradeCode: f.gradeCode }, '등급을 바꿨습니다.')],
  }

  return (
    <>
      <h1 className="pt">{m.memberId} <small className="sub">{m.nickname}</small></h1>
      <p><Link className="lnk" to="/admin/members">회원 목록</Link></p>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')}>{msg.text}</div>}
      <div className="p-acts ad-bar">
        {!gone && !plain && user.permissions.includes('PERSONAL_UNMASK') && <button type="button" className="btn sm" onClick={() => start('unmask')}>가림 해제</button>}
        {plain && <button type="button" className="btn sm" onClick={() => setPlain(null)}>다시 가리기</button>}
        {manage && <button type="button" className="btn sm" onClick={() => start('grade')}>등급 조정</button>}
        {!gone && user.permissions.includes('BENEFIT_MANAGE') && <Link className="btn sm" to={'/admin/points?member=' + m.memberId}>포인트 내역 · 조정</Link>}
        {manage && m.status === 'SUSPENDED' && <button type="button" className="btn sm" onClick={() => start('lift')}>정지 해제</button>}
        {manage && (m.status === 'ACTIVE' || m.status === 'SUSPENDED') && <button type="button" className="btn sm" onClick={() => start('suspend')}>{m.status === 'SUSPENDED' ? '정지 기간 변경' : '이용 정지'}</button>}
      </div>
      {open && (
        <form className="box ad-new ad-form" onSubmit={(e) => { e.preventDefault(); FORMS[open][2]() }}>
          <h3>{FORMS[open][0]}</h3>
          <p className="sub">{FORMS[open][1]}</p>
          {open === 'suspend' && <div className="chips ad-days">{DAYS.map(([v, l]) => <button key={l} type="button" className={'chip' + (f.days === v ? ' on' : '')} onClick={() => setF({ ...f, days: v })}>{l}</button>)}</div>}
          {open === 'grade' && <select className="p-brand" value={f.gradeCode} onChange={(e) => setF({ ...f, gradeCode: e.target.value })} aria-label="등급">{data.grades.map((g) => <option key={g.gradeCode} value={g.gradeCode}>{g.gradeName}</option>)}</select>}
          <input className="in" value={f.reason} maxLength={200} onChange={(e) => setF({ ...f, reason: e.target.value })} placeholder="사유 (필수)" aria-label="사유" />
          <div className="p-acts">
            <button type="submit" className="btn sm blk" disabled={busy || !f.reason.trim() || (open === 'grade' && f.gradeCode === data.gradeCode)}>{FORMS[open][0]}</button>
            <button type="button" className="btn sm" onClick={() => setOpen(null)}>닫기</button>
          </div>
        </form>
      )}
      <div className="kpis ad-sum">
        {[['결제한 주문', s.orderCount], ['결제 금액 (환불 뺌)', s.paidAmount], ['포인트', s.point], ['사용 가능한 쿠폰', s.coupons], ['리뷰', s.reviews], ['자동 로그인 기기', s.sessions]].map(([l, v]) => <div key={l} className="kpi"><span>{l}</span><b>{won(v)}</b></div>)}
      </div>
      <section className="box">
        <h3>회원 정보</h3>
        <table className="tb kv"><tbody>
          <tr><th>상태</th><td>{MEMBER_STATUS[m.status]}{m.status === 'SUSPENDED' && ` (${m.suspendedUntil ? at(m.suspendedUntil) + '까지' : '기한 없음'})`}{gone && ` (${at(data.withdrawnAt)})`}{data.lockedUntil && ` · 비밀번호를 5번 틀려 ${at(data.lockedUntil)}까지 잠김`}</td></tr>
          <tr><th>이름</th><td>{plain?.name ?? m.memberName}</td></tr>
          {!gone && <>
            <tr><th>이메일</th><td className="ad-key">{plain?.email ?? m.email}</td></tr>
            <tr><th>휴대폰 번호</th><td>{plain ? plain.phone || '확인할 수 없음' : data.phone || '-'}</td></tr>
            <tr><th>생년월일 · 성별</th><td>{plain?.birthDate ?? data.birthYear + '년생'} · {data.gender === 'F' ? '여성' : '남성'}</td></tr>
            {plain && <tr><th>배송지</th><td>{plain.addresses.length === 0 ? '없음' : plain.addresses.map((a, i) => <p key={i}>{a.main && '[기본] '}{a.recipientName} {a.phone} ({a.zipcode}) {a.address1} {a.address2}</p>)}</td></tr>}
            <tr><th>등급</th><td>{m.gradeName}{score && <><br /><small>지금까지의 점수 {won(score.nextScore)}점 · 다음 달 예상 {score.nextGradeName}</small></>}</td></tr>
          </>}
          <tr><th>가입</th><td>{at(m.joinedAt)} · {CHANNEL[data.joinChannel]}</td></tr>
          <tr><th>마지막 로그인</th><td>{at(m.lastLoginAt)}</td></tr>
        </tbody></table>
      </section>
      <List title="최근 주문" note="10건" head={['주문일시', '주문 번호', '상품', '결제 금액', '상태']} rows={data.orders.map((o) => [at(o.orderedAt), user.permissions.includes('ORDER_MANAGE') ? <Link className="lnk" to={'/admin/orders/' + o.orderNo}>{o.orderNo}</Link> : o.orderNo, o.productName + (o.itemCount > 1 ? ` 외 ${o.itemCount - 1}개` : ''), won(o.payAmount), ORDER_STATUS[o.status]])} left={2} />
      <List title="상태 이력" head={['일시', '상태', '정지 종료', '사유', '처리한 사람']} rows={data.statuses.map((h) => [at(h.createdAt), (h.prevStatus && h.prevStatus !== h.status ? MEMBER_STATUS[h.prevStatus] + ' → ' : '') + MEMBER_STATUS[h.status], h.status === 'SUSPENDED' ? (h.suspendedUntil ? at(h.suspendedUntil) : '기한 없음') : '-', h.reason || '-', h.createdBy])} left={3} />
      <List title="등급 이력" note="최근 12건" head={['적용일시', '등급', '구분', '점수', '사유', '처리한 사람']} rows={data.gradeHistories.map((h) => [at(h.appliedAt), (h.prevGradeName && h.prevGradeName !== h.gradeName ? h.prevGradeName + ' → ' : '') + h.gradeName, GRADE_TYPE[h.changeType], h.changeType === 'MONTHLY' ? won(h.totalScore) : '-', h.reason || '-', h.createdBy])} left={4} />
      <List title="로그인 기록" note="최근 10건 · 3개월 보관" head={['일시', '수단', '결과', '경로', '접속 IP']} rows={data.logins.map((l) => [at(l.createdAt), METHOD[l.loginMethod], RESULT[l.result], CHANNEL[l.channel], l.ipAddress])} />
    </>
  )
}

/** @param left 왼쪽 맞춤할 칸 번호 (긴 글) */
function List({ title, note, head, rows, left }) {
  return (
    <section className="box">
      <h3>{title} {note && <small>{note}</small>}</h3>
      <div className="tb-scroll"><table className="tb">
        <thead><tr>{head.map((h) => <th key={h}>{h}</th>)}</tr></thead>
        <tbody>
          {rows.length === 0 && <tr><td colSpan={head.length} className="sub">없습니다.</td></tr>}
          {rows.map((r, i) => <tr key={i}>{r.map((c, j) => <td key={j} className={j === left ? 'ad-l' : ''}>{c}</td>)}</tr>)}
        </tbody>
      </table></div>
    </section>
  )
}
