import { useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import qrcode from 'qrcode-generator'
import { api } from '../../api.js'
import { passwordProblem } from '../../rules.js'
import KeepLogin from '../../components/KeepLogin.jsx'
import logo from '../../assets/logo.svg'
import { useAdmin } from './AdminApp.jsx'
import Info from '../../components/Info.jsx'

/** OTP 등록 QR: 비밀키가 밖으로 나가지 않게 브라우저 안에서 그림 */
function Qr({ text }) {
  const { n, d } = useMemo(() => {
    const q = qrcode(0, 'M')
    q.addData(text)
    q.make()
    const size = q.getModuleCount()
    let path = ''
    for (let r = 0; r < size; r++) for (let c = 0; c < size; c++) if (q.isDark(r, c)) path += `M${c + 4} ${r + 4}h1v1h-1z`
    return { n: size + 8, d: path }
  }, [text])
  return <svg className="ad-qr" viewBox={`0 0 ${n} ${n}`} shapeRendering="crispEdges" role="img" aria-label="OTP 등록 QR 코드"><path fill="#fff" d={`M0 0h${n}v${n}H0z`} /><path fill="#000" d={d} /></svg>
}

/** 운영자 로그인: 비밀번호 → OTP 번호(처음이면 등록) → 임시 비밀번호면 새 비밀번호 */
export default function AdminLogin() {
  const { setUser, info, setInfo } = useAdmin()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [id, setId] = useState(info.savedId || '')
  const [keep, setKeep] = useState({ saveId: !!info.savedId, autoLogin: false })
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [step, setStep] = useState(null) // 서버 응답 { step: OTP | ENROLL | PASSWORD, secret, uri }
  const [code, setCode] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const next = (d) => {
    setPassword('')
    setConfirm('')
    setCode('')
    if (d.step !== 'DONE') { setStep(d); return }
    setInfo({ ...info, passwordOld: d.passwordOld, savedId: keep.saveId ? d.user.adminId : null, autoLogin: keep.autoLogin })
    setUser(d.user)
    const r = params.get('redirect')
    navigate(r && /^\/admin(\/|\?|$)/.test(r) ? r : '/admin', { replace: true })
  }
  const send = (path, body) => async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      next(await api('/admin' + path, { method: 'POST', body }))
    } catch (err) {
      setError(err.message)
      setCode('')
      if (/부터 다시|잠긴|정지/.test(err.message)) setStep(null)
    } finally {
      setBusy(false)
    }
  }
  const problem = password ? passwordProblem(password, id.trim().toLowerCase()) : null

  return (
    <div className="pt-app ad-app p-login">
      <div className="p-login-box">
        <div className="p-login-h"><img src={logo} alt="H MALL" /><span>ADMIN</span></div>
        <h1>운영자 페이지 <Info>비밀번호와 인증번호 입력 오류가 총 5회 누적되면 계정이 잠깁니다. 계정 잠금 또는 휴대폰 변경 시 최고관리자에게 초기화를 요청해 주십시오.</Info></h1>
        {error && <div className="msg err">{error}</div>}
        {!step && (
          <form onSubmit={send('/login', { adminId: id, password, ...keep })}>
            <input className="in" value={id} onChange={(e) => setId(e.target.value)} placeholder="운영자 아이디" aria-label="운영자 아이디" autoComplete="username" autoFocus={!info.savedId} />
            <input className="in" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="비밀번호" aria-label="비밀번호" autoComplete="current-password" autoFocus={!!info.savedId} />
            <KeepLogin value={keep} onChange={setKeep} days={info.autoLoginDays} />
            <button type="submit" className="btn blk full" disabled={busy || !id.trim() || !password}>다음</button>
          </form>
        )}
        {(step?.step === 'OTP' || step?.step === 'ENROLL') && (
          <form onSubmit={send('/login/verify', { code })}>
            {step.step === 'ENROLL' ? (
              <>
                <p className="p-login-step"><b>OTP 앱 등록</b> 휴대폰의 OTP 앱(Google Authenticator 등)에서 <b>+ → QR 코드 스캔</b>을 선택한 후 QR 코드를 스캔하고 인증번호 6자리를 입력해 주십시오. 기본 카메라 앱으로는 등록할 수 없습니다.</p>
                <Qr text={step.uri} />
                <p className="sub ad-key">QR 코드 스캔이 어려운 경우 다음 키를 OTP 앱에 직접 입력해 주십시오. <code>{step.secret.match(/.{4}/g).join(' ')}</code></p>
              </>
            ) : <p className="p-login-step"><b>2차 인증</b> OTP 앱에 표시된 인증번호 6자리를 입력해 주십시오.</p>}
            <input className="in" value={code} onChange={(e) => setCode(e.target.value.replace(/[^0-9]/g, '').slice(0, 6))} placeholder="인증번호 6자리" aria-label="인증번호 6자리" inputMode="numeric" autoComplete="one-time-code" autoFocus />
            <button type="submit" className="btn blk full" disabled={busy || code.length !== 6}>{step.step === 'ENROLL' ? '등록하고 로그인' : '로그인'}</button>
            <div className="auth-row"><button type="button" className="lnk" onClick={() => { setStep(null); setError(null) }}>처음으로</button></div>
          </form>
        )}
        {step?.step === 'PASSWORD' && (
          <form onSubmit={send('/login/password', { password, passwordConfirm: confirm })}>
            <p className="p-login-step"><b>새 비밀번호</b> 임시 비밀번호로 로그인했습니다. 새 비밀번호를 설정해 주십시오.</p>
            <input className="in" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="새 비밀번호 (8~20자, 2종류 이상)" aria-label="새 비밀번호" autoComplete="new-password" autoFocus />
            <input className="in" type="password" value={confirm} onChange={(e) => setConfirm(e.target.value)} placeholder="새 비밀번호 확인" aria-label="새 비밀번호 확인" autoComplete="new-password" />
            {(problem || (confirm && confirm !== password)) && <p className="p-warn">{problem || '새 비밀번호와 확인 입력값이 일치하지 않습니다.'}</p>}
            <button type="submit" className="btn blk full" disabled={busy || !password || !!problem || confirm !== password}>저장하고 로그인</button>
          </form>
        )}
      </div>
    </div>
  )
}
