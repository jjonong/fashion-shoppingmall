import { useEffect, useRef, useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'

/**
 * 회원가입 1단계: 연습용 휴대폰 본인인증.
 * 실제 서비스는 PASS 같은 본인확인기관 화면에서 인증하지만 계약이 필요해서, 본인확인기관 화면 순서대로 직접 입력하고
 * 인증번호는 문자 대신 화면에 보여 준다. 인증번호를 받은 뒤 입력 정보를 바꾸면 다시 받아야 한다(서버가 확인).
 */
export default function JoinIdentity() {
  const { member } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [info, setInfo] = useState(null) // 통신사 목록·생년월일 범위·보낸 인증번호
  const [f, setF] = useState({ name: '', birthDate: '', gender: '', carrier: '', phone1: '010', phone2: '', phone3: '', smsCode: '' })
  const [error, setError] = useState(location.state?.error ?? null) // 가입 화면에서 돌아온 경우(같은 사람 가입 등)
  const [notice, setNotice] = useState(null)
  const [left, setLeft] = useState(0) // 인증번호 남은 초
  const [busy, setBusy] = useState(false)
  const phoneRefs = [useRef(null), useRef(null), useRef(null)]
  const codeRef = useRef(null)
  useTitle('회원가입')

  const load = () => api('/join/identity').then((r) => { setInfo(r); setLeft(r.sms?.leftSeconds ?? 0) })
  useEffect(() => { load() }, [])

  // 인증번호 남은 시간
  useEffect(() => {
    if (left <= 0) return
    const t = setTimeout(() => setLeft(left - 1), 1000)
    return () => clearTimeout(t)
  }, [left])

  if (member) return <Navigate to="/" replace />

  const set = (name) => (e) => setF({ ...f, [name]: e.target.value })
  // 휴대폰·인증번호 칸: 숫자만, 칸이 차면 다음 칸으로
  const setDigits = (name, max, next) => (e) => {
    const v = e.target.value.replace(/[^0-9]/g, '').slice(0, max)
    setF({ ...f, [name]: v })
    if (v.length >= max && next) next.current?.focus()
  }

  const send = async () => {
    setBusy(true)
    try {
      const sms = await api('/join/identity/send', { method: 'POST', body: f })
      setInfo({ ...info, sms })
      setLeft(sms.leftSeconds)
      setError(null)
      setNotice('인증번호를 보냈습니다. 3분 안에 입력해 주세요.')
      setF({ ...f, smsCode: '' })
      setTimeout(() => codeRef.current?.focus())
    } catch (e) {
      setError(e.message)
      setNotice(null)
    } finally {
      setBusy(false)
    }
  }

  // Enter를 누르거나 [본인인증 하고 다음]: 인증번호 확인
  const verify = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      await api('/join/identity/verify', { method: 'POST', body: f })
      navigate('/join/form')
    } catch (err) {
      setError(err.message)
      setNotice(null)
      load() // 5번 틀리거나 시간이 지나 서버가 인증번호를 지웠으면 칸을 닫음
    } finally {
      setBusy(false)
    }
  }

  if (!info) return <div className="wrap auth"><h1 className="pt c">JOIN</h1></div>
  const sms = info.sms

  return (
    <div className="wrap auth"><h1 className="pt c">JOIN</h1>
      <div className="jsteps"><span className="js on"><b>01</b>본인인증</span><span className="js"><b>02</b>약관 동의</span><span className="js"><b>03</b>정보 입력</span><span className="js"><b>04</b>취향 선택</span></div>
      <section>
        <h3>휴대폰 본인인증</h3>
        <p className="sub">가입은 본인인증이 필수입니다. 이름·휴대폰·생년월일·성별은 인증 결과로 채워지고 뒤 단계에서 고칠 수 없습니다. 만 14세 미만은 가입할 수 없습니다.</p>
        <p className="sub">이름·생년월일·성별·통신사·휴대폰 번호를 입력하고 인증번호를 받아 주세요. 인증번호를 받은 뒤 정보를 바꾸면 다시 받아야 합니다.</p>
        <p className="demo-note"><b>연습용 본인인증</b> · 실제 서비스는 PASS 같은 본인확인기관 화면에서 인증하지만, 계약이 필요해서 지금은 직접 입력합니다. 인증번호도 문자 대신 이 화면에 보여 줍니다. 같은 이름·생년월일·휴대폰으로는 한 번만 가입할 수 있습니다.</p>
        {error && <div className="msg err">{error}</div>}
        {notice && !error && <div className="msg">{notice}</div>}
        <form className="idt-in" onSubmit={verify}>
          <label className="fl">이름<input className="in" value={f.name} onChange={set('name')} placeholder="실명" maxLength={20} autoComplete="name" autoFocus /></label>
          {/* 날짜 칸에 범위가 없으면 브라우저가 연도를 6자리까지 받음 */}
          <label className="fl">생년월일<input className="in" type="date" value={f.birthDate} onChange={set('birthDate')} min={info.birthMin} max={info.today} /></label>
          <div className="fl">성별
            <div className="gender">
              <label><input type="radio" name="gender" value="F" checked={f.gender === 'F'} onChange={set('gender')} /> 여</label>
              <label><input type="radio" name="gender" value="M" checked={f.gender === 'M'} onChange={set('gender')} /> 남</label>
            </div>
          </div>
          <div className="fl">휴대폰 번호
            <div className="ph">
              <select className="in carrier" value={f.carrier} onChange={set('carrier')} aria-label="통신사">
                <option value="">통신사</option>
                {info.carriers.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}
              </select>
              <input ref={phoneRefs[0]} className="in num" value={f.phone1} onChange={setDigits('phone1', 3, phoneRefs[1])} inputMode="numeric" aria-label="휴대폰 번호 앞 3자리" />
              <span>-</span>
              <input ref={phoneRefs[1]} className="in num" value={f.phone2} onChange={setDigits('phone2', 4, phoneRefs[2])} inputMode="numeric" aria-label="휴대폰 번호 가운데 4자리" />
              <span>-</span>
              <input ref={phoneRefs[2]} className="in num" value={f.phone3} onChange={setDigits('phone3', 4)} inputMode="numeric" aria-label="휴대폰 번호 끝 4자리" />
              <button type="button" className="btn sm" onClick={send} disabled={busy}>{sms ? '다시 받기' : '인증번호 받기'}</button>
            </div>
          </div>
          {sms && (
            <div className="fl">인증번호
              <div className="ph">
                <input ref={codeRef} className="in num code" value={f.smsCode} onChange={setDigits('smsCode', 6)} inputMode="numeric" placeholder="6자리" autoComplete="one-time-code" />
                <span className={'timer' + (left <= 0 ? ' over' : '')}>{left <= 0 ? '시간 초과' : `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`}</span>
              </div>
              <small className="demo-code">연습용 인증번호 <b>{sms.demoCode}</b> (실제 서비스는 문자로 받습니다)</small>
            </div>
          )}
          <button type="submit" className="btn blk full" disabled={busy}>본인인증 하고 다음</button>
        </form>
      </section>
    </div>
  )
}
