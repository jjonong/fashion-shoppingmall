import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, useAdmin } from './AdminApp.jsx'
import { SELLER_STATUS } from './AdminSellers.jsx'
import { MASTER } from './AdminSellerForm.jsx'
import { TempPassword } from './TempPassword.jsx'
import { month, SHEET_STATUS } from './AdminSettlements.jsx'

const TAX = { GENERAL: '일반 과세', SIMPLE: '간이 과세', EXEMPT: '면세' }
const BRAND_TYPE = { DESIGNER: '디자이너', OWN: '자체 브랜드', IMPORT: '수입' }
const BRAND_STATUS = { ACTIVE: '운영 중', PAUSED: '일시 중지', CLOSED: '퇴점' }
const USER_STATUS = { ACTIVE: '사용 중', SUSPENDED: '이용 정지', RETIRED: '퇴사' }
const EMPTY = { ...MASTER, reason: '', appliedFrom: '', commissionRate: '', bankCode: '', accountNo: '', holder: '' }
const biz = (n) => `${n.slice(0, 3)}-${n.slice(3, 5)}-${n.slice(5)}`

/** 입점사 상세: 거래 상태·브랜드 상태·수수료율·정산 계좌 */
export default function AdminSeller() {
  const { id } = useParams()
  const { user } = useAdmin()
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)
  const [open, setOpen] = useState(null) // { kind, status?, brand? }
  const [f, setF] = useState(EMPTY)
  const [busy, setBusy] = useState(false)
  const [issued, setIssued] = useState(null) // 임시 비밀번호는 이 화면에서 한 번만

  const load = useCallback(() => api('/admin/sellers/' + id).then(setData).catch((e) => setMsg({ err: true, text: e.message })), [id])
  useEffect(() => { setData(null); setOpen(null); setMsg(null); setIssued(null); load() }, [load])

  if (!data) return <><h1 className="pt">입점사</h1>{msg && <div className="msg err">{msg.text}</div>}<Link className="lnk" to="/admin/sellers">입점사 목록</Link></>

  const s = data.seller
  const ended = s.status === 'TERMINATED'
  const start = (o) => { setOpen(o); setMsg(null); setF({ ...EMPTY, bankCode: '' }); window.scrollTo(0, 0) }
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const send = async (path, body) => {
    setBusy(true)
    setMsg(null)
    try {
      const r = await api(`/admin/sellers/${id}${path}`, { method: 'POST', body })
      setOpen(null)
      setIssued(r.tempPassword ? r : null)
      setMsg(r.tempPassword ? null : { text: r.message })
      await load()
    } catch (e) {
      setMsg({ err: true, text: e.message })
    } finally {
      setBusy(false)
    }
  }
  const form = () => {
    const { kind, status, brand } = open
    if (kind === 'commission') {
      return ['수수료율 변경', '적용 시작일에 접수된 주문부터 새 수수료율이 적용됩니다.\n기존 주문에는 영향을 주지 않습니다.\n적용 전에는 같은 시작일로 다시 저장해 수정할 수 있습니다.', f.appliedFrom && f.commissionRate.trim() && f.reason.trim(),
        () => send('/commission', { appliedFrom: f.appliedFrom, commissionRate: f.commissionRate.trim(), reason: f.reason })]
    }
    if (kind === 'account') {
      return [data.account ? '정산 계좌 변경' : '정산 계좌 등록', '계좌 정보를 저장하면 예금주 확인이 완료될 때까지 지급이 보류됩니다.', f.bankCode && f.accountNo.trim() && f.holder.trim(),
        () => send('/account', { bankCode: f.bankCode, accountNo: f.accountNo, holder: f.holder })]
    }
    if (kind === 'master') {
      return ['대표 관리자 발급', '브랜드 관리자 센터 로그인에 사용할 계정입니다.\n담당자 변경 시 새 계정을 등록한 후 기존 계정을 퇴사 처리해 주세요.', f.brandUserId.trim() && f.name.trim() && f.email.trim() && f.phone.trim(),
        () => send('/users', { brandUserId: f.brandUserId, name: f.name, email: f.email, phone: f.phone })]
    }
    if (kind === 'reset') {
      return [`${open.user} 비밀번호 초기화`, '임시 비밀번호를 새로 발급하고 계정 잠금을 해제합니다.\n로그인 중인 계정은 즉시 로그아웃됩니다.', true, () => send(`/users/${open.user}/reset`, {})]
    }
    if (kind === 'retire') {
      return [`${open.user} 퇴사`, '퇴사 처리는 취소할 수 없으며 해당 아이디는 재사용할 수 없습니다.\n비밀번호와 휴대폰 번호는 즉시 삭제됩니다.', f.reason.trim(), () => send(`/users/${open.user}/retire`, { reason: f.reason })]
    }
    if (brand) {
      const label = { ACTIVE: '운영 재개', PAUSED: '일시 중지', CLOSED: '퇴점' }[status]
      return [`${brand.brandNameEn} ${label}`, { ACTIVE: '쇼핑몰에 다시 보입니다.', PAUSED: '브랜드와 상품이 비공개로 전환되어 신규 주문이 중단됩니다.\n기존 주문은 정상 처리됩니다.', CLOSED: '진행 중인 주문이 없어야 하며, 처리 후에는 취소할 수 없습니다.' }[status], f.reason.trim(),
        () => send(`/brands/${brand.brandId}/status`, { status, reason: f.reason })]
    }
    return [{ ACTIVE: '거래 재개', SUSPENDED: '거래 정지', TERMINATED: '계약 해지' }[status], { ACTIVE: '거래 정지로 운영이 중단된 브랜드만 운영을 재개합니다.\n개별적으로 중지한 브랜드는 제외됩니다.', SUSPENDED: '모든 브랜드가 비공개로 전환되고 신규 주문이 중단됩니다.\n기존 주문은 정상 처리되며 다음 정산부터 지급이 보류됩니다.\n이미 발행된 정산서는 정산 관리에서 별도로 보류해 주세요.', TERMINATED: '진행 중인 주문이 없어야 합니다.\n처리 시 모든 브랜드가 퇴점하고 브랜드 관리자 계정이 비활성화됩니다.\n이 작업은 취소할 수 없습니다.' }[status], f.reason.trim(),
      () => send('/status', { status, reason: f.reason })]
  }
  const [title, guide, ok, submit] = open ? form() : []

  return (
    <>
      <h1 className="pt">{s.sellerName} <small className="sub">{s.sellerId}</small></h1>
      <p><Link className="lnk" to="/admin/sellers">입점사 목록</Link></p>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')}>{msg.text}</div>}
      {issued && <TempPassword issued={issued} onClose={() => setIssued(null)} />}
      {!ended && (
        <div className="p-acts ad-bar">
          <Link className="btn sm" to={`/admin/sellers/${id}/edit`}>정보 수정</Link>
          <Link className="btn sm" to={`/admin/sellers/${id}/brands/new`}>브랜드 추가</Link>
          <button type="button" className="btn sm" onClick={() => start({ kind: 'master' })}>대표 관리자 발급</button>
          <button type="button" className="btn sm" onClick={() => start({ kind: 'commission' })}>수수료율 변경</button>
          <button type="button" className="btn sm" onClick={() => start({ kind: 'account' })}>{data.account ? '정산 계좌 변경' : '정산 계좌 등록'}</button>
          {s.status === 'ACTIVE' ? <button type="button" className="btn sm" onClick={() => start({ kind: 'status', status: 'SUSPENDED' })}>거래 정지</button>
            : <button type="button" className="btn sm" onClick={() => start({ kind: 'status', status: 'ACTIVE' })}>거래 재개</button>}
          <button type="button" className="btn sm" onClick={() => start({ kind: 'status', status: 'TERMINATED' })}>계약 해지</button>
        </div>
      )}
      {open && (
        <form className="box ad-new ad-form" onSubmit={(e) => { e.preventDefault(); submit() }}>
          <h3>{title}</h3>
          <p className="sub">{guide}</p>
          {open.kind === 'commission' && (
            <>
              <input className="in" type="date" value={f.appliedFrom} onChange={set('appliedFrom')} aria-label="적용 시작일" />
              <input className="in" inputMode="decimal" value={f.commissionRate} onChange={(e) => setF({ ...f, commissionRate: e.target.value.replace(/[^\d.]/g, '') })} placeholder="수수료율 (%)" aria-label="수수료율" />
            </>
          )}
          {open.kind === 'master' && [['brandUserId', '아이디', 20], ['name', '이름', 50], ['email', '이메일', 100], ['phone', '휴대폰 번호 (인증번호를 받을 번호)', 13]].map(([k, l, n]) => <input key={k} className="in" value={f[k]} maxLength={n} onChange={set(k)} placeholder={l} aria-label={l} />)}
          {open.kind === 'account' ? (
            <>
              <select className="p-brand" value={f.bankCode} onChange={set('bankCode')} aria-label="은행"><option value="">은행 선택</option>{Object.entries(data.banks).map(([c, n]) => <option key={c} value={c}>{n}</option>)}</select>
              <input className="in" inputMode="numeric" value={f.accountNo} maxLength={20} onChange={set('accountNo')} placeholder="계좌번호" aria-label="계좌번호" autoComplete="off" />
              <input className="in" value={f.holder} maxLength={50} onChange={set('holder')} placeholder="예금주" aria-label="예금주" />
            </>
          ) : open.kind !== 'master' && open.kind !== 'reset' && <input className="in" value={f.reason} maxLength={200} onChange={set('reason')} placeholder="사유 (필수)" aria-label="사유" />}
          <div className="p-acts">
            <button type="submit" className="btn sm blk" disabled={busy || !ok}>{open.kind === 'status' ? title : { master: '발급', reset: '초기화', retire: '퇴사 처리' }[open.kind] ?? '저장'}</button>
            <button type="button" className="btn sm" onClick={() => setOpen(null)}>닫기</button>
          </div>
        </form>
      )}
      <section className="box">
        <h3>입점사 정보</h3>
        <table className="tb kv"><tbody>
          <tr><th>상태</th><td>{SELLER_STATUS[s.status]}{s.terminatedAt && ` (${at(s.terminatedAt)})`} · 끝나지 않은 주문 상품·반품·교환 {won(data.unfinished)}건</td></tr>
          <tr><th>대표자</th><td>{s.ceoName}</td></tr>
          <tr><th>사업자등록번호</th><td>{biz(s.bizRegNo)} · {TAX[s.taxType]}</td></tr>
          <tr><th>통신판매업 신고</th><td>{s.mailOrderNo || '면제'}</td></tr>
          <tr><th>사업장 주소</th><td>({s.bizZipcode}) {s.bizAddress1} {s.bizAddress2}</td></tr>
          <tr><th>고객센터</th><td className="ad-key">{s.csPhone} · {s.csEmail}</td></tr>
          <tr><th>계약 시작일</th><td>{s.contractStartDate}</td></tr>
          <tr><th>정산 계좌</th><td>{!data.settled ? '자체 브랜드라 정산하지 않음' : data.account ? <>{data.account.bankName} {data.account.accountNo} · {data.account.holder} · {data.account.verifiedAt ? '예금주 확인' : <b className="pp-warn">예금주 확인 전 (정산 화면에서 확인)</b>}</> : '없음'}</td></tr>
        </tbody></table>
      </section>
      <Table title="브랜드" head={['브랜드', '유형', '상품', '끝나지 않은 주문', '상태', '처리']} rows={data.brands.map((b) => [
        <>{b.brandNameEn}<br /><small>{b.brandNameKo} · {b.brandId}</small></>, BRAND_TYPE[b.brandType], won(b.productCount), won(b.unfinished),
        b.status === 'ACTIVE' ? BRAND_STATUS.ACTIVE : <b className="pp-warn">{BRAND_STATUS[b.status]}</b>,
        b.status === 'CLOSED' ? '-' : (
          <div className="p-acts ad-mid">
            {!ended && <Link className="btn sm" to={`/admin/sellers/${id}/brands/${b.brandId}`}>정보 수정</Link>}
            {b.status === 'ACTIVE' ? <button type="button" className="btn sm" onClick={() => start({ kind: 'status', status: 'PAUSED', brand: b })}>일시 중지</button>
              : s.status === 'ACTIVE' && <button type="button" className="btn sm" onClick={() => start({ kind: 'status', status: 'ACTIVE', brand: b })}>운영 재개</button>}
            <button type="button" className="btn sm" onClick={() => start({ kind: 'status', status: 'CLOSED', brand: b })}>퇴점</button>
          </div>
        )])} />
      {data.settled && <Table title="정산" note="최근 12건" head={['정산 월', '정산 금액', '상태', '지급 예정일', '']} rows={data.sheets.map((x) => [month(x.settleYm), won(x.settleAmount), SHEET_STATUS[x.status], x.payDueDate,
        user.permissions.includes('SETTLEMENT_MANAGE') && <Link className="btn sm" to={`/admin/settlements/${id}/${x.settleYm}`}>보기</Link>])} />}
      <Table title="수수료율" head={['적용 시작일', '수수료율', '사유']} rows={data.commissions.map((c) => [c.appliedFrom, c.commissionRate.toFixed(2) + '%', c.reason])} left={2} />
      <Table title="브랜드 관리자" head={['아이디', '이름', '이메일', '권한', '상태', '마지막 로그인', '처리']} rows={data.users.map((u) => [u.brandUserId, u.brandUserName, u.email, u.roleType === 'MASTER' ? '대표 관리자' : '담당자', USER_STATUS[u.status], at(u.lastLoginAt),
        u.status === 'RETIRED' ? '-' : (
          <div className="p-acts ad-mid">
            <button type="button" className="btn sm" onClick={() => start({ kind: 'reset', user: u.brandUserId })}>초기화</button>
            <button type="button" className="btn sm" onClick={() => start({ kind: 'retire', user: u.brandUserId })}>퇴사</button>
          </div>
        )])} />
      <Table title="상태 이력" note="최근 50건" head={['일시', '대상', '상태', '사유', '처리한 사람']} rows={data.histories.map((h) => {
        const names = h.brandName ? BRAND_STATUS : SELLER_STATUS
        return [at(h.createdAt), h.brandName || '입점사', (h.prevStatus ? names[h.prevStatus] + ' → ' : '') + names[h.status], h.reason || '-', h.createdBy]
      })} left={3} />
    </>
  )
}

/** @param left 왼쪽 맞춤할 칸 번호 (긴 글) */
function Table({ title, note, head, rows, left }) {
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
