import { useEffect, useState } from 'react'
import { api } from '../api.js'

const left = (n) => `${Math.floor(n / 60)}:${String(n % 60).padStart(2, '0')}`

/**
 * 비회원 주문서의 주문자 칸: 이름·휴대폰(인증번호) + 이메일 + 주문 비밀번호. 인증한 이름·번호는 서버 세션에 있고 주문은 그 값을 씀.
 * @param guest {email, password, passwordConfirm}
 * @param onVerified 인증을 마치면 {name, phone(가린 번호), digits(방금 입력한 번호, 전에 인증했으면 없음)}
 */
export default function GuestOrdererForm({ verified, onVerified, guest, setGuest }) {
  const [f, setF] = useState({ name: '', phone: '', smsCode: '' })
  const [sms, setSms] = useState(null)
  const [n, setN] = useState(0)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  useEffect(() => { api('/guest/phone').then((r) => { if (r.verified) onVerified(r.verified) }).catch(() => {})
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])
  useEffect(() => setN(sms?.leftSeconds ?? 0), [sms])
  useEffect(() => {
    if (n <= 0) return undefined
    const t = setTimeout(() => setN(n - 1), 1000)
    return () => clearTimeout(t)
  }, [n])

  const run = async (fn) => {
    if (busy) return
    setBusy(true)
    setError(null)
    try { await fn() } catch (e) { setError(e.message) } finally { setBusy(false) }
  }
  const send = () => run(async () => {
    setSms(await api('/guest/phone/send', { method: 'POST', body: f }))
    setF((x) => ({ ...x, smsCode: '' }))
  })
  const verify = () => run(async () => {
    const r = await api('/guest/phone/verify', { method: 'POST', body: f })
    setSms(null)
    onVerified({ ...r.verified, digits: f.phone.replace(/\D/g, '') })
  })
  const onEnter = (fn) => (e) => { if (e.key === 'Enter') fn() }
  const setG = (k) => (e) => setGuest({ ...guest, [k]: e.target.value })
  const pwDiff = guest.passwordConfirm && guest.password !== guest.passwordConfirm

  return (
    <>
      <table className="tb kv adr-tb gst-tb"><tbody>
        {verified ? (
          <tr><th>주문자</th><td>{verified.name} · {verified.phone} <small className="sub">휴대폰 인증 완료</small>
            <button type="button" className="btn sm cl-chg" onClick={() => onVerified(null)}>다시 인증</button></td></tr>
        ) : (
          <>
            <tr><th>이름</th><td><input className="in" value={f.name} maxLength={20} autoComplete="name" onChange={(e) => setF({ ...f, name: e.target.value })} placeholder="주문자 이름" aria-label="주문자 이름" /></td></tr>
            <tr><th>휴대폰</th><td>
              <div className="gst-row"><input className="in" value={f.phone} inputMode="numeric" maxLength={13} autoComplete="tel" onChange={(e) => setF({ ...f, phone: e.target.value.replace(/[^\d-]/g, '') })} onKeyDown={onEnter(send)} placeholder="01012345678" aria-label="주문자 휴대폰 번호" />
                <button type="button" className="btn sm" disabled={busy || !f.name.trim() || !f.phone} onClick={send}>{sms ? '다시 받기' : '인증번호 받기'}</button></div>
              {sms && <>
                <div className="gst-row"><input className="in" value={f.smsCode} inputMode="numeric" maxLength={6} autoComplete="one-time-code" onChange={(e) => setF({ ...f, smsCode: e.target.value.replace(/\D/g, '') })} onKeyDown={onEnter(verify)} placeholder="인증번호 6자리" aria-label="인증번호" />
                  <button type="button" className="btn sm blk" disabled={busy || n <= 0 || f.smsCode.length !== 6} onClick={verify}>확인</button>
                  <span className="gst-time">{n > 0 ? left(n) : '시간 지남'}</span></div>
                <small className="sub">테스트용 인증번호 (문자 미발송): <b>{sms.demoCode}</b></small>
              </>}
              {error && <p className="err-tx" role="alert">{error}</p>}
            </td></tr>
          </>
        )}
        <tr><th>이메일</th><td><input className="in" type="email" value={guest.email} maxLength={100} autoComplete="email" onChange={setG('email')} placeholder="주문 안내를 받을 이메일" aria-label="주문자 이메일" /></td></tr>
        <tr><th>주문 비밀번호</th><td>
          <input className="in" type="password" value={guest.password} maxLength={20} autoComplete="new-password" onChange={setG('password')} placeholder="8~20자, 영문·숫자·특수문자 중 2종류" aria-label="주문 비밀번호" />
          <input className="in" type="password" value={guest.passwordConfirm} maxLength={20} autoComplete="new-password" onChange={setG('passwordConfirm')} placeholder="한 번 더 입력" aria-label="주문 비밀번호 확인" />
          {pwDiff ? <p className="err-tx">비밀번호가 서로 다릅니다.</p> : <small className="sub">비회원 주문 조회 시 주문 번호와 비밀번호가 필요합니다.<br />비밀번호는 분실 시 확인할 수 없으니 꼭 기억해 주세요.</small>}
        </td></tr>
      </tbody></table>
    </>
  )
}
