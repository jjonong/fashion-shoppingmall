import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import MyLayout from '../components/MyLayout.jsx'
import { findAddress } from '../postcode.js'
import { passwordProblem } from '../rules.js'

// 회원 정보 (/mypage/info?tab=me|address|refund|body|notice|social|grade): 화면 시안 mypage-info.html 그대로.
// 고치는 요청은 서버가 고친 뒤의 회원 정보를 돌려줘서 그대로 다시 그림.
const TABS = [['me', '회원 정보'], ['address', '배송지'], ['refund', '환불 계좌'], ['body', '체형'], ['notice', '알림 설정'], ['social', '소셜 연동'], ['grade', '등급']]
const day = (s) => (s ? s.slice(0, 10) : '')
const time = (s) => (s ? s.slice(0, 16).replace('T', ' ') : '')
const left = (sec) => `${Math.floor(sec / 60)}:${String(sec % 60).padStart(2, '0')}`

/** 남은 초를 1초마다 줄임 */
function useCountdown(seconds) {
  const [n, setN] = useState(seconds ?? 0)
  useEffect(() => setN(seconds ?? 0), [seconds])
  useEffect(() => {
    if (n <= 0) return
    const t = setTimeout(() => setN(n - 1), 1000)
    return () => clearTimeout(t)
  }, [n])
  return n
}

function Switch({ id, checked, onChange, disabled, children }) {
  return (
    <div className="swr">
      <input type="checkbox" className="tg" id={id} checked={checked} disabled={disabled} onChange={(e) => onChange(e.target.checked)} />
      <label htmlFor={id} className="sw-t"></label><label htmlFor={id}>{children}</label>
    </div>
  )
}

export default function MyInfo() {
  const { member, setMember, setCredits } = useApp()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  const [page, setPage] = useState(null) // { data, emailCode, sms }
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(null) // { ok, text }
  const [busy, setBusy] = useState(false)
  const tab = TABS.some(([k]) => k === params.get('tab')) ? params.get('tab') : 'me'
  useTitle('회원 정보')

  useEffect(() => {
    if (member === undefined) return
    if (member === null) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search), { replace: true })
      return
    }
    if (page) return
    api('/my/info').then((r) => { setPage(r); setCredits(r.photoCredits) }).catch((e) => setError(e.message))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member])

  /** 고치는 요청: 성공하면 받은 회원 정보로 다시 그리고 문장, 실패하면 서버 문장 */
  const act = async (path, body, okText, pick = (r) => r) => {
    if (busy) return false
    setBusy(true)
    setMsg(null)
    try {
      const r = await api(path, { method: 'POST', body: body ?? {} })
      setPage(pick(r))
      if (okText) setMsg({ ok: true, text: typeof okText === 'function' ? okText(r) : okText })
      return r
    } catch (e) {
      setMsg({ ok: false, text: e.message })
      return false
    } finally {
      setBusy(false)
    }
  }

  if (error) return <MyLayout><div className="msg err" role="alert">{error}</div></MyLayout>
  if (!page) return <MyLayout />
  const d = page.data
  const go = (k) => { setMsg(null); setParams(k === 'me' ? {} : { tab: k }, { replace: true }) }
  const props = { d, page, act, busy, setMsg }

  return (
    <MyLayout summary={d.summary}>
      <h1 className="pt">회원 정보</h1>
      <div className="auth-tabs l my-tabs" role="tablist">
        {TABS.map(([k, label]) => (
          <button key={k} type="button" role="tab" aria-selected={tab === k} className={'at' + (tab === k ? ' on' : '')} onClick={() => go(k)}>{label}</button>
        ))}
      </div>
      {msg && <div className={'msg' + (msg.ok ? '' : ' err')} role={msg.ok ? 'status' : 'alert'}>{msg.text}</div>}
      {tab === 'me' && <MeTab {...props} onNickname={(nickname) => setMember({ ...member, nickname })} onWithdrawn={() => { setMember(null); navigate('/', { replace: true, state: { withdrawn: true } }) }} />}
      {tab === 'address' && <AddressTab {...props} />}
      {tab === 'refund' && <RefundTab {...props} />}
      {tab === 'body' && <BodyTab {...props} />}
      {tab === 'notice' && <NoticeTab {...props} />}
      {tab === 'social' && <SocialTab {...props} />}
      {tab === 'grade' && <GradeTab d={d} />}
    </MyLayout>
  )
}

// ================================================================ 회원 정보

function MeTab({ d, page, act, busy, onNickname, onWithdrawn }) {
  const a = d.account
  const [open, setOpen] = useState(null) // 'phone' | 'email' | 'password'
  const [nickname, setNickname] = useState(a.nickname)
  const [dup, setDup] = useState(null)
  const toggle = (k) => setOpen(open === k ? null : k)

  const checkNickname = async () => {
    try { setDup(await api('/my/info/nickname/check?value=' + encodeURIComponent(nickname))) } catch (e) { setDup({ available: false, message: e.message }) }
  }
  const saveNickname = async () => {
    const r = await act('/my/info/nickname', { nickname }, '닉네임을 바꿨습니다.')
    if (r) { onNickname(r.data.account.nickname); setDup(null) }
  }

  return (
    <div className="t-pane on">
      <table className="tb kv my-kv"><tbody>
        <tr><th>아이디</th><td>{a.memberId} <small>변경 불가</small></td></tr>
        <tr><th>이름</th><td>{a.memberName} <small>본인인증 결과 · {a.birthDate} · {a.gender}</small></td></tr>
        <tr><th>휴대폰</th><td>{a.phone} <small>본인인증 {a.verifiedAt}</small> <button type="button" className="btn sm" onClick={() => toggle('phone')}>재인증</button>
          {open === 'phone' && <PhoneForm page={page} act={act} done={() => setOpen(null)} />}</td></tr>
        <tr><th>이메일</th><td>{a.email} {a.emailVerifiedAt && <small>인증 완료 {a.emailVerifiedAt}</small>} <button type="button" className="btn sm" onClick={() => toggle('email')}>변경</button>
          {open === 'email' && <EmailForm page={page} act={act} done={() => setOpen(null)} />}</td></tr>
        <tr><th>닉네임</th><td><div className="fl">
          <div className="dup">
            <input className="in" value={nickname} maxLength={12} onChange={(e) => { setNickname(e.target.value); setDup(null) }} disabled={!!a.nicknameChangeableOn} aria-label="닉네임" />
            <button type="button" className="btn sm" onClick={checkNickname} disabled={!!a.nicknameChangeableOn || !nickname.trim()}>중복 확인</button>
            <button type="button" className="btn sm blk" onClick={saveNickname} disabled={busy || !!a.nicknameChangeableOn || !dup?.available}>변경</button>
            {dup && <small className={'dupmsg on' + (dup.available ? '' : ' cl-warn')}>{dup.message}</small>}
          </div>
          <small>{a.nicknameChangeableOn ? `${a.nicknameChangeableOn}부터 다시 바꿀 수 있습니다 (바꾼 뒤 30일)` : '바꾼 뒤 30일 동안 다시 바꿀 수 없습니다'}</small>
        </div></td></tr>
        <tr><th>비밀번호</th><td><button type="button" className="btn sm" onClick={() => toggle('password')}>비밀번호 변경</button> <small>지금 비밀번호와 직전 3개는 다시 쓸 수 없음 · 바꾸면 다른 기기 자동 로그인 해제</small>
          {open === 'password' && <PasswordForm memberId={a.memberId} act={act} done={() => setOpen(null)} />}</td></tr>
        <tr><th>가입일</th><td>{a.joinedAt}</td></tr>
      </tbody></table>

      <Devices d={d} act={act} busy={busy} />
      <Withdraw d={d} busy={busy} act={act} onWithdrawn={onWithdrawn} />
    </div>
  )
}

function PasswordForm({ memberId, act, done }) {
  const [f, setF] = useState({ current: '', password: '', passwordConfirm: '' })
  const rule = f.password ? passwordProblem(f.password, memberId) : null
  const same = f.passwordConfirm ? f.password === f.passwordConfirm : null
  const submit = async (e) => {
    e.preventDefault()
    const r = await act('/my/info/password', f, (x) => '비밀번호를 바꿨습니다.' + (x.revokedDevices > 0 ? ` 다른 기기 자동 로그인 ${x.revokedDevices}개를 끊었습니다.` : ''), (x) => x.info)
    if (r) done()
  }
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  return (
    <form className="my-sub" onSubmit={submit}>
      <input className="in" type="password" placeholder="지금 비밀번호" value={f.current} onChange={set('current')} autoComplete="current-password" />
      <input className="in" type="password" placeholder="새 비밀번호 (8~20자, 영문·숫자·특수문자 2종 이상)" value={f.password} onChange={set('password')} autoComplete="new-password" />
      {rule && <small className="cl-warn">{rule}</small>}
      <input className="in" type="password" placeholder="새 비밀번호 확인" value={f.passwordConfirm} onChange={set('passwordConfirm')} autoComplete="new-password" />
      {same === false && <small className="cl-warn">비밀번호가 서로 다릅니다.</small>}
      <div className="my-sub-b"><button type="button" className="btn sm" onClick={done}>취소</button>
        <button type="submit" className="btn sm blk" disabled={!f.current || !f.password || !!rule || !same}>비밀번호 변경</button></div>
    </form>
  )
}

function EmailForm({ page, act, done }) {
  const [email, setEmail] = useState(page.emailCode?.email ?? '')
  const [code, setCode] = useState('')
  const [sent, setSent] = useState(page.emailCode)
  const n = useCountdown(sent?.leftSeconds)
  const send = async () => {
    try {
      const r = await api('/my/info/email/send', { method: 'POST', body: { email } })
      setSent(r)
      setCode('')
    } catch (e) {
      await act('/my/info/email/send', { email }) // 서버 문장을 위쪽 안내로
    }
  }
  const submit = async (e) => {
    e.preventDefault()
    const r = await act('/my/info/email', { email, code }, '이메일을 바꿨습니다.')
    if (r) done()
  }
  const sameAddress = sent && sent.email.toLowerCase() === email.trim().toLowerCase()
  return (
    <form className="my-sub" onSubmit={submit}>
      <div className="my-row"><input className="in" type="email" placeholder="새 이메일" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" />
        <button type="button" className="btn sm" onClick={send} disabled={!email.trim()}>{sameAddress ? '다시 받기' : '인증번호 받기'}</button></div>
      {sameAddress && (
        <>
          <div className="my-row em-code"><input className="in num" inputMode="numeric" placeholder="인증번호 6자리" value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))} />
            <span className="timer">{n > 0 ? left(n) : '시간 초과'}</span></div>
          <small className="demo-code">연습용 인증번호 <b>{sent.demoCode}</b> (메일 서버가 없어 화면에 보여 줍니다)</small>
        </>
      )}
      <div className="my-sub-b"><button type="button" className="btn sm" onClick={done}>취소</button>
        <button type="submit" className="btn sm blk" disabled={!sameAddress || code.length !== 6}>이메일 변경</button></div>
    </form>
  )
}

function PhoneForm({ page, act, done }) {
  const [info, setInfo] = useState(null)
  const [f, setF] = useState({ name: '', birthDate: '', gender: '', carrier: '', phone1: '010', phone2: '', phone3: '', smsCode: '' })
  const [sms, setSms] = useState(page.sms)
  const n = useCountdown(sms?.leftSeconds)
  const refs = [useRef(null), useRef(null), useRef(null)]
  useEffect(() => { api('/my/info/phone').then((r) => { setInfo(r); if (r.sms) setSms(r.sms) }) }, [])
  if (!info) return null
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const digits = (k, max, next) => (e) => {
    const v = e.target.value.replace(/\D/g, '').slice(0, max)
    setF({ ...f, [k]: v })
    if (v.length >= max && next) next.current?.focus()
  }
  const send = async () => {
    try {
      setSms(await api('/my/info/phone/send', { method: 'POST', body: f }))
      setF({ ...f, smsCode: '' })
    } catch {
      await act('/my/info/phone/send', f)
    }
  }
  const submit = async (e) => {
    e.preventDefault()
    const r = await act('/my/info/phone', f, '휴대폰 번호를 바꿨습니다.')
    if (r) done()
  }
  return (
    <form className="my-sub idt-in" onSubmit={submit}>
      <p className="demo-note"><b>연습용 본인인증</b> · 가입한 본인(이름·생년월일·성별)의 새 휴대폰으로 인증해 주세요. 인증번호는 문자 대신 화면에 보여 줍니다.</p>
      <label className="fl">이름<input className="in" value={f.name} onChange={set('name')} maxLength={20} autoComplete="name" /></label>
      <label className="fl">생년월일<input className="in" type="date" value={f.birthDate} onChange={set('birthDate')} min={info.birthMin} max={info.today} /></label>
      <div className="fl">성별<div className="gender">
        <label><input type="radio" name="my-gender" value="F" checked={f.gender === 'F'} onChange={set('gender')} /> 여</label>
        <label><input type="radio" name="my-gender" value="M" checked={f.gender === 'M'} onChange={set('gender')} /> 남</label>
      </div></div>
      <div className="fl">휴대폰 번호<div className="ph">
        <select className="in carrier" value={f.carrier} onChange={set('carrier')} aria-label="통신사"><option value="">통신사</option>
          {info.carriers.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}</select>
        <input ref={refs[0]} className="in num" value={f.phone1} onChange={digits('phone1', 3, refs[1])} inputMode="numeric" aria-label="휴대폰 번호 앞 3자리" /><span>-</span>
        <input ref={refs[1]} className="in num" value={f.phone2} onChange={digits('phone2', 4, refs[2])} inputMode="numeric" aria-label="휴대폰 번호 가운데 4자리" /><span>-</span>
        <input ref={refs[2]} className="in num" value={f.phone3} onChange={digits('phone3', 4)} inputMode="numeric" aria-label="휴대폰 번호 끝 4자리" />
        <button type="button" className="btn sm" onClick={send}>{sms ? '다시 받기' : '인증번호 받기'}</button>
      </div></div>
      {sms && (
        <div className="fl">인증번호<div className="ph">
          <input className="in num code" value={f.smsCode} onChange={digits('smsCode', 6)} inputMode="numeric" placeholder="6자리" autoComplete="one-time-code" />
          <span className="timer">{n > 0 ? left(n) : '시간 초과'}</span></div>
          <small className="demo-code">연습용 인증번호 <b>{sms.demoCode}</b></small></div>
      )}
      <div className="my-sub-b"><button type="button" className="btn sm" onClick={done}>취소</button>
        <button type="submit" className="btn sm blk" disabled={!sms || f.smsCode.length !== 6}>휴대폰 번호 변경</button></div>
    </form>
  )
}

function Devices({ d, act, busy }) {
  const others = d.devices.filter((x) => !x.current).length
  return (
    <section className="my-sec">
      <h3>자동 로그인 기기 <small>로그인할 때 자동 로그인을 고른 기기 · 30일 동안 쓰지 않으면 끝남</small></h3>
      {d.devices.length === 0 ? <p className="sub">자동 로그인 중인 기기가 없습니다.</p> : (
        <table className="tb my-dev"><thead><tr><th>기기</th><th>접속 IP</th><th>마지막 사용</th><th>시작</th><th></th></tr></thead><tbody>
          {d.devices.map((x) => (
            <tr key={x.sessionNo}><td>{x.deviceName} <small>{x.channel}</small>{x.current && <b className="tag">이 기기</b>}</td><td>{x.ipAddress}</td>
              <td>{time(x.lastUsedAt)}</td><td>{day(x.createdAt)}</td>
              <td>{!x.current && <button type="button" className="btn sm" disabled={busy} onClick={() => act(`/my/info/devices/${x.sessionNo}/revoke`, {}, '그 기기의 자동 로그인을 끊었습니다.')}>로그아웃</button>}</td></tr>
          ))}
        </tbody></table>
      )}
      {others > 0 && <button type="button" className="btn sm" disabled={busy} onClick={() => act('/my/info/devices/revoke-others', {}, '다른 기기의 자동 로그인을 모두 끊었습니다.')}>다른 기기 모두 로그아웃</button>}
    </section>
  )
}

function Withdraw({ d, busy, act, onWithdrawn }) {
  const [f, setF] = useState({ reasonType: '', freeText: '', password: '' })
  const [agree, setAgree] = useState(false)
  const blocked = d.openOrders > 0
  const submit = async (e) => {
    e.preventDefault()
    if (!window.confirm('정말 탈퇴할까요?\n개인정보는 바로 파기되고 되돌릴 수 없습니다.')) return
    const r = await act('/my/info/withdraw', f, null, (x) => null)
    if (r) onWithdrawn()
  }
  return (
    <details className="acc my-wd"><summary>회원 탈퇴</summary>
      <p>탈퇴하면 개인정보는 바로 파기되고 주문·결제 기록만 법정 기간(5년) 보관됩니다. 남은 포인트 <b>{won(d.pointBalance)}P</b>와 쿠폰은 사라지고, 쓴 리뷰는 "탈퇴회원"으로 남습니다. 같은 본인인증으로는 30일 동안 다시 가입할 수 없습니다.</p>
      {blocked ? <p className="cl-warn">진행 중인 주문·취소·반품이 {d.openOrders}건 있어 지금은 탈퇴할 수 없습니다. 구매 확정하거나 처리가 끝난 뒤 탈퇴해 주세요.</p> : (
        <form className="my-sub" onSubmit={submit}>
          <select className="in" value={f.reasonType} onChange={(e) => setF({ ...f, reasonType: e.target.value })} aria-label="탈퇴 사유">
            <option value="">탈퇴 사유를 골라 주세요</option>
            {d.withdrawReasons.map((r) => <option key={r.code} value={r.code}>{r.name}</option>)}
          </select>
          <textarea className="ta" rows="3" maxLength={500} placeholder="불편했던 점을 알려 주세요 (선택)" value={f.freeText} onChange={(e) => setF({ ...f, freeText: e.target.value })} />
          <input className="in" type="password" placeholder="비밀번호 확인" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} autoComplete="current-password" />
          <label className="agree"><input type="checkbox" checked={agree} onChange={(e) => setAgree(e.target.checked)} /> 위 내용을 확인했고 탈퇴에 동의합니다</label>
          <div className="my-sub-b"><button type="submit" className="btn sm blk" disabled={busy || !f.reasonType || !f.password || !agree}>탈퇴하기</button></div>
        </form>
      )}
    </details>
  )
}

// ================================================================ 배송지

const EMPTY_ADDRESS = { addressName: '', recipientName: '', phone: '', zipcode: '', address1: '', address2: '', deliveryRequest: '', makeDefault: false }

function AddressTab({ d, act, busy }) {
  const [edit, setEdit] = useState(null) // null | 'new' | 배송지 번호
  const [f, setF] = useState(EMPTY_ADDRESS)
  const open = (a) => {
    setEdit(a ? a.addressNo : 'new')
    setF(a ? { addressName: a.addressName ?? '', recipientName: a.recipientName, phone: a.phone ?? '', zipcode: a.zipcode, address1: a.address1,
      address2: a.address2 ?? '', deliveryRequest: a.deliveryRequest ?? '', makeDefault: a.isDefault } : EMPTY_ADDRESS)
  }
  const save = async (e) => {
    e.preventDefault()
    const r = await act(edit === 'new' ? '/my/info/addresses' : `/my/info/addresses/${edit}`, f, edit === 'new' ? '배송지를 추가했습니다.' : '배송지를 고쳤습니다.')
    if (r) setEdit(null)
  }
  const remove = (a) => {
    if (window.confirm(`${a.addressName || a.recipientName} 배송지를 지울까요?`)) act(`/my/info/addresses/${a.addressNo}/delete`, {}, '배송지를 지웠습니다.')
  }
  const find = async () => {
    const r = await findAddress().catch(() => null)
    if (r) setF({ ...f, ...r })
  }
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })

  const form = (
    <form className="adr-card my-adr-f" onSubmit={save}>
      <div className="my-row"><input className="in" placeholder="배송지 이름 (예: 집)" maxLength={20} value={f.addressName} onChange={set('addressName')} />
        <input className="in" placeholder="받는 분" maxLength={50} value={f.recipientName} onChange={set('recipientName')} />
        <input className="in" placeholder="휴대폰 (숫자만)" inputMode="numeric" value={f.phone} onChange={(e) => setF({ ...f, phone: e.target.value.replace(/\D/g, '').slice(0, 11) })} /></div>
      <div className="my-row"><input className="in zip" placeholder="우편번호" value={f.zipcode} readOnly onClick={find} /><button type="button" className="btn sm" onClick={find}>주소 찾기</button></div>
      <input className="in" placeholder="주소" value={f.address1} readOnly onClick={find} />
      <input className="in" placeholder="상세 주소" maxLength={200} value={f.address2} onChange={set('address2')} />
      <input className="in" placeholder="배송 요청사항 (선택, 주문서에 기본으로)" maxLength={100} value={f.deliveryRequest} onChange={set('deliveryRequest')} />
      <label className="agree"><input type="checkbox" checked={f.makeDefault} onChange={(e) => setF({ ...f, makeDefault: e.target.checked })} /> 기본 배송지로</label>
      <div className="my-sub-b"><button type="button" className="btn sm" onClick={() => setEdit(null)}>취소</button><button type="submit" className="btn sm blk" disabled={busy}>저장</button></div>
    </form>
  )

  return (
    <div className="t-pane on">
      {d.addresses.length === 0 && edit !== 'new' && <p className="sub">저장한 배송지가 없습니다.</p>}
      {d.addresses.map((a) => (edit === a.addressNo ? <div key={a.addressNo}>{form}</div> : (
        <div className="adr-card" key={a.addressNo}><b>{a.addressName || a.recipientName}</b> {a.isDefault && <span className="tag">기본</span>}
          <p>{a.recipientName} · {a.phoneMasked}<br />({a.zipcode}) {a.address1} {a.address2}{a.deliveryRequest && <><br /><small>{a.deliveryRequest}</small></>}</p>
          <button type="button" className="lnk" onClick={() => open(a)}>수정</button> <button type="button" className="lnk" onClick={() => remove(a)}>삭제</button>
        </div>
      )))}
      {edit === 'new' ? form : d.addresses.length < d.maxAddresses && <button type="button" className="btn" onClick={() => open(null)}>+ 배송지 추가 <small>(최대 {d.maxAddresses}개)</small></button>}
    </div>
  )
}

// ================================================================ 환불 계좌 · 체형 · 알림 · 소셜 · 등급

function RefundTab({ d, act, busy }) {
  const ra = d.refundAccount
  const [f, setF] = useState({ bankCode: '', accountNo: '', holder: d.account.memberName })
  const [edit, setEdit] = useState(!ra)
  useEffect(() => setEdit(!ra), [ra])
  const save = async (e) => {
    e.preventDefault()
    if (await act('/my/info/refund-account', f, '환불 계좌를 저장했습니다.')) setF({ ...f, accountNo: '' })
  }
  return (
    <div className="t-pane on">
      {ra ? (
        <table className="tb kv"><tbody><tr><th>환불 계좌</th><td>{ra.bankName} {ra.accountNo} · {ra.holder} <small>예금주 확인 {ra.verifiedOn}</small>
          {' '}<button type="button" className="btn sm" onClick={() => setEdit(!edit)}>변경</button>{' '}
          <button type="button" className="btn sm" disabled={busy} onClick={() => window.confirm('환불 계좌를 지울까요?') && act('/my/info/refund-account/delete', {}, '환불 계좌를 지웠습니다.')}>삭제</button></td></tr></tbody></table>
      ) : <p className="sub">등록된 환불 계좌가 없습니다. 가상계좌 결제 취소·반품 환불 때 씁니다(계좌번호는 암호화해 저장).</p>}
      {edit && (
        <form className="cp-in my-acc" onSubmit={save}>
          <select className="in" value={f.bankCode} onChange={(e) => setF({ ...f, bankCode: e.target.value })} aria-label="은행"><option value="">은행 선택</option>
            {d.banks.map((b) => <option key={b.code} value={b.code}>{b.name}</option>)}</select>
          <input className="in" placeholder="계좌번호 (숫자만)" inputMode="numeric" value={f.accountNo} onChange={(e) => setF({ ...f, accountNo: e.target.value.replace(/[^\d-]/g, '') })} />
          <input className="in" placeholder="예금주" value={f.holder} onChange={(e) => setF({ ...f, holder: e.target.value })} />
          <button type="submit" className="btn" disabled={busy || !f.bankCode || !f.accountNo || !f.holder}>예금주 확인 후 저장</button>
        </form>
      )}
      {edit && <p className="sub">예금주 확인은 연습용으로 입력하는 순간 확인된 것으로 처리합니다.</p>}
    </div>
  )
}

function BodyTab({ d, act, busy }) {
  const b = d.body
  const init = () => ({ heightCm: b?.heightCm ?? '', weightKg: b?.weightKg ?? '', topSize: b?.topSize ?? '', bottomSize: b?.bottomSize ?? '', shoeSizeMm: b?.shoeSizeMm ?? '', reviewPublic: b ? b.reviewPublic : true })
  const [f, setF] = useState(init)
  const num = (k) => (e) => setF({ ...f, [k]: e.target.value.replace(/\D/g, '').slice(0, 3) })
  const toNum = (v) => (v === '' ? null : Number(v))
  const save = (e) => {
    e.preventDefault()
    act('/my/info/body', { ...f, heightCm: toNum(f.heightCm), weightKg: toNum(f.weightKg), shoeSizeMm: toNum(f.shoeSizeMm) }, '체형 정보를 저장했습니다.')
  }
  return (
    <form className="t-pane on" onSubmit={save}>
      <div className="body-in">
        <label className="fl">키<input className="in" inputMode="numeric" value={f.heightCm} onChange={num('heightCm')} /> cm</label>
        <label className="fl">몸무게<input className="in" inputMode="numeric" value={f.weightKg} onChange={num('weightKg')} /> kg</label>
        <label className="fl">상의<input className="in" list="top-sizes" maxLength={10} value={f.topSize} onChange={(e) => setF({ ...f, topSize: e.target.value })} /></label>
        <label className="fl">하의<input className="in" list="bottom-sizes" maxLength={10} value={f.bottomSize} onChange={(e) => setF({ ...f, bottomSize: e.target.value })} /></label>
        <label className="fl">신발<input className="in" inputMode="numeric" value={f.shoeSizeMm} onChange={num('shoeSizeMm')} /> mm</label>
      </div>
      <datalist id="top-sizes">{['XS', 'S', 'M', 'L', 'XL', 'XXL'].map((s) => <option key={s} value={s} />)}</datalist>
      <datalist id="bottom-sizes">{['24', '25', '26', '27', '28', '29', '30', '31', '32', '33', '34', '36', 'S', 'M', 'L', 'XL'].map((s) => <option key={s} value={s} />)}</datalist>
      <Switch id="rvp" checked={f.reviewPublic} onChange={(v) => setF({ ...f, reviewPublic: v })}>리뷰 쓸 때 체형 공개를 기본으로</Switch>
      <p className="sub">리뷰를 쓸 때 이 체형이 리뷰에 복사되고, 상품 상세의 "나와 비슷한 체형"(키·몸무게 ±3) 거르기에 씁니다. 모든 칸을 비우고 저장하면 지웁니다.</p>
      <div className="btns"><button type="submit" className="btn blk" disabled={busy}>저장</button></div>
    </form>
  )
}

function NoticeTab({ d, act, busy }) {
  const n = d.notification
  const save = (patch) => {
    const next = { sms: n.sms, email: n.email, push: n.push, nightPush: n.nightPush, likeAlert: n.likeAlert, ...patch }
    if (!next.push) next.nightPush = false
    act('/my/info/notification', next, '알림 설정을 저장했습니다.')
  }
  return (
    <div className="t-pane on">
      <Switch id="n1" checked={n.sms} disabled={busy} onChange={(v) => save({ sms: v })}>문자 광고 수신</Switch>
      <Switch id="n2" checked={n.email} disabled={busy} onChange={(v) => save({ email: v })}>이메일 광고 수신</Switch>
      <Switch id="n3" checked={n.push} disabled={busy} onChange={(v) => save({ push: v })}>앱 푸시 광고 수신</Switch>
      <Switch id="n4" checked={n.nightPush} disabled={busy || !n.push} onChange={(v) => save({ nightPush: v })}>야간(21~8시) 광고 푸시 <small>앱 푸시 광고 수신을 켜야 고를 수 있음</small></Switch>
      <Switch id="n5" checked={n.likeAlert} disabled={busy} onChange={(v) => save({ likeAlert: v })}>찜 알림 <small>가격 인하·재입고, 정보성</small></Switch>
      <p className="sub">{n.marketingAgreedOn ? `광고 수신 동의일 ${n.marketingAgreedOn} · 2년마다 재확인 안내. ` : '광고 수신에 동의하지 않았습니다. '}
        광고 수신을 켜면 마케팅 정보 수신에 동의한 것으로, 모두 끄면 동의를 철회한 것으로 기록합니다. 주문·배송 알림은 동의와 상관없이 보냅니다.</p>
    </div>
  )
}

function SocialTab({ d, act, busy }) {
  const [open, setOpen] = useState(null)
  const [account, setAccount] = useState('')
  const link = async (e) => {
    e.preventDefault()
    if (await act(`/my/info/social/${open}`, { account }, '연동했습니다. 이제 그 계정으로 로그인할 수 있습니다.')) { setOpen(null); setAccount('') }
  }
  return (
    <div className="t-pane on">
      {d.socials.map((s) => (
        <div key={s.provider}>
          <div className="swr"><b className="soc-n">{s.name}</b>
            {s.linked ? <>
              <span className="soc-st">{s.providerEmail} <small>연동 {s.linkedOn}</small></span>
              <button type="button" className="btn sm" disabled={busy} onClick={() => window.confirm(`${s.name} 연동을 해제할까요?`) && act(`/my/info/social/${s.provider}/unlink`, {}, `${s.name} 연동을 해제했습니다.`)}>해제</button>
            </> : <button type="button" className="btn sm" onClick={() => { setOpen(open === s.provider ? null : s.provider); setAccount('') }}>연동하기</button>}
          </div>
          {open === s.provider && (
            <form className="soc-practice" onSubmit={link}>
              <p className="demo-note"><b>연습용 {s.name} 로그인 창</b> · 실제 연동은 {s.name} 개발자 등록과 키가 필요해서, 적은 계정으로 연동한 것처럼 처리합니다. 실제 {s.name} 계정·비밀번호를 넣지 마세요.</p>
              <div className="my-row"><input className="in" type="email" placeholder={`${s.name} 계정 (이메일)`} value={account} onChange={(e) => setAccount(e.target.value)} autoFocus />
                <button type="submit" className="btn sm blk" disabled={busy || !account.trim()}>동의하고 연동</button></div>
            </form>
          )}
        </div>
      ))}
      <p className="sub">가입은 아이디·비밀번호로, 소셜은 가입 후 연동만 합니다(연동한 계정으로 로그인). 비밀번호가 있어 언제든 해제할 수 있습니다.</p>
    </div>
  )
}

function GradeTab({ d }) {
  const cur = d.grades.find((g) => g.current)
  const s = d.gradeStatus
  return (
    <div className="t-pane on">
      <div className="grades">
        {d.grades.map((g) => (
          <div key={g.gradeCode} className={'gd' + (g.current ? ' on' : '')}><b>{g.gradeName}</b><small>{won(g.minScore)}점 이상</small><span>적립 {g.pointRate}%</span><p>{g.slogan}</p></div>
        ))}
      </div>
      <table className="tb kv"><tbody>
        {cur && <tr><th>{cur.gradeName} 혜택</th><td>{cur.benefits.length ? cur.benefits.map((x, k) => <div key={k}>{x}</div>) : `구매 금액 ${cur.pointRate}% 적립`}</td></tr>}
        {s.score != null && <tr><th>이번 달 등급 점수</th><td>{won(s.score)}점 <small className="sub">({s.from} ~ {s.to})</small></td></tr>}
        <tr><th>다음 달 예상</th><td>지금까지 {won(s.nextScore)}점 · {s.nextGradeName}{s.upGradeName && <><br />{won(s.upScore)}점을 더 모으면 {s.upGradeName}</>}</td></tr>
        <tr><th>산정 기준</th><td>최근 6개월 배송 완료 금액(쿠폰·포인트·취소·반품 제외) + 활동 포인트(리뷰·이벤트 적립), 매월 1일 재산정</td></tr>
      </tbody></table>
    </div>
  )
}
