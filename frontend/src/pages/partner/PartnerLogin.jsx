import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../../api.js'
import { passwordProblem } from '../../rules.js'
import KeepLogin from '../../components/KeepLogin.jsx'
import logo from '../../assets/logo.svg'
import { usePartner } from './PartnerApp.jsx'

/** 브랜드 관리자 로그인: 아이디·비밀번호 → 휴대폰 인증번호(연습용은 화면에 보여 줌) */
export default function PartnerLogin() {
  const { setUser, demo, saved, setSaved } = usePartner()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [id, setId] = useState(saved.id || '')
  const [keep, setKeep] = useState({ saveId: !!saved.id, autoLogin: false })
  const [password, setPassword] = useState('')
  const [step, setStep] = useState(null) // { demoCode, validMinutes }
  const [code, setCode] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const redirect = () => {
    const r = params.get('redirect')
    return r && r.startsWith('/partner') && !r.startsWith('//') ? r : '/partner'
  }

  const enter = (user) => {
    setSaved({ ...saved, id: keep.saveId ? user.brandUserId : null })
    setUser(user)
  }

  const run = async (fn) => {
    setBusy(true)
    setError(null)
    try { await fn() } catch (e) { setError(e.message) } finally { setBusy(false) }
  }

  const submitPassword = (e) => {
    e.preventDefault()
    run(async () => {
      const d = await api('/partner/login', { method: 'POST', body: { brandUserId: id, password, ...keep } })
      setPassword('')
      setCode('')
      setStep(d)
    })
  }

  const submitCode = (e) => {
    e.preventDefault()
    run(async () => {
      try {
        const d = await api('/partner/login/verify', { method: 'POST', body: { code } })
        if (d.passwordRequired) { setStep({ password: true }); return }
        enter(d.user)
        navigate(redirect(), { replace: true })
      } catch (err) {
        if (/처음부터|다시 입력/.test(err.message)) setStep(null)
        throw err
      }
    })
  }

  const submitNew = (e) => {
    e.preventDefault()
    run(async () => {
      try {
        const d = await api('/partner/login/password', { method: 'POST', body: { password, passwordConfirm: confirm } })
        enter(d.user)
        navigate(redirect(), { replace: true })
      } catch (err) {
        if (/처음부터/.test(err.message)) { setStep(null); setPassword(''); setConfirm('') }
        throw err
      }
    })
  }
  const problem = step?.password && password ? passwordProblem(password, id.trim().toLowerCase()) : null

  const resend = () => run(async () => { setStep(await api('/partner/login/resend', { method: 'POST' })); setCode('') })

  return (
    <div className="pt-app ad-app p-login">
      <div className="p-login-box">
        <div className="p-login-h"><img src={logo} alt="H MALL" /><span>PARTNER</span></div>
        <h1>브랜드 관리자 센터</h1>
        <p className="sub">입점사·브랜드 관리자 전용입니다. 고객 계정과 따로 로그인합니다.</p>
        {error && <div className="msg err">{error}</div>}
        {!step ? (
          <form onSubmit={submitPassword}>
            <input className="in" value={id} onChange={(e) => setId(e.target.value)} placeholder="브랜드 관리자 아이디" autoComplete="username" autoFocus={!saved.id} />
            <input className="in" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="비밀번호" autoComplete="current-password" autoFocus={!!saved.id} />
            <KeepLogin value={keep} onChange={setKeep} days={saved.days} />
            <button type="submit" className="btn blk full" disabled={busy || !id.trim() || !password}>다음</button>
            <p className="sub">5회 연속 틀리면 30분 동안 잠깁니다. 로그인 성공·실패는 접속 기록에 2년 보관합니다.</p>
            {/* 내 PC(npm run dev)에서만: 빌드본(공개 서버)에는 계정·비밀번호 글자 자체가 들어가지 않음 */}
            {import.meta.env.DEV && demo && <p className="demo-note"><b>연습용 계정</b> an_admin(눈컴퍼니 대표) · ss_admin(소라 스튜디오 담당) · ms_admin(모노웍스 대표) · tl_admin(트레드 랩 담당) · hb_admin(하루트레이딩 대표) · mp_admin(메종 포리) / 비밀번호 partner1234!</p>}
          </form>
        ) : step.password ? (
          <form onSubmit={submitNew}>
            <p className="p-login-step"><b>새 비밀번호</b> 임시 비밀번호로 로그인했습니다. 앞으로 쓸 비밀번호를 정해 주세요.</p>
            <input className="in" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="새 비밀번호 (8~20자, 2종류 이상)" aria-label="새 비밀번호" autoComplete="new-password" autoFocus />
            <input className="in" type="password" value={confirm} onChange={(e) => setConfirm(e.target.value)} placeholder="새 비밀번호 확인" aria-label="새 비밀번호 확인" autoComplete="new-password" />
            {(problem || (confirm && confirm !== password)) && <p className="p-warn">{problem || '새 비밀번호가 서로 다릅니다.'}</p>}
            <button type="submit" className="btn blk full" disabled={busy || !password || !!problem || confirm !== password}>저장하고 로그인</button>
          </form>
        ) : (
          <form onSubmit={submitCode}>
            <p className="p-login-step"><b>2단계 · 휴대폰 인증</b> 등록된 휴대폰으로 보낸 인증번호 6자리를 {step.validMinutes}분 안에 입력해 주세요.</p>
            {step.demoCode && <p className="demo-note">연습용: 문자 발송은 유료라 인증번호를 화면에 보여 줍니다 → <b>{step.demoCode}</b></p>}
            <input className="in" value={code} onChange={(e) => setCode(e.target.value.replace(/[^0-9]/g, '').slice(0, 6))} placeholder="인증번호 6자리" inputMode="numeric" autoComplete="one-time-code" autoFocus />
            <button type="submit" className="btn blk full" disabled={busy || code.length !== 6}>로그인</button>
            <div className="auth-row">
              <button type="button" className="lnk" onClick={resend} disabled={busy}>인증번호 다시 받기</button>
              <button type="button" className="lnk r" onClick={() => { setStep(null); setError(null) }}>처음으로</button>
            </div>
            <p className="sub">5번 틀리면 처음부터 다시 로그인합니다.</p>
          </form>
        )}
        <p className="p-login-f"><Link className="lnk" to="/">쇼핑몰로 돌아가기</Link></p>
      </div>
    </div>
  )
}
