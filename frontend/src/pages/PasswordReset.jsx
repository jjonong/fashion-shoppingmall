import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useTitle } from '../AppContext.jsx'
import { passwordProblem } from '../rules.js'

/**
 * 비밀번호 재설정.
 * 1) 아이디 + 가입 이메일 → 재설정 링크를 메일로 (연습용: 메일 서버가 없어 링크를 화면에) 30분
 * 2) 링크(?token=)를 열면 새 비밀번호 → 로그인 잠금을 풀고 모든 기기의 자동 로그인을 끊음
 */
export default function PasswordReset() {
  const [params] = useSearchParams()
  const location = useLocation()
  const navigate = useNavigate()
  // 메일 링크의 토큰은 주소창에서 바로 지우고 방문 기록 상태로만 둠 (새로 고침해도 그대로, 주소 공유·Referer·방문 기록으로 새지 않게)
  const urlToken = params.get('token')
  const token = urlToken ?? location.state?.token
  useEffect(() => {
    if (urlToken) navigate('/password/reset', { replace: true, state: { token: urlToken } })
  }, [urlToken, navigate])
  useTitle('비밀번호 재설정')
  return (
    <div className="wrap auth"><h1 className="pt c">비밀번호 재설정</h1>
      <div className="auth-tabs"><Link className="at" to="/find/id">아이디 찾기</Link><span className="at on">비밀번호 재설정</span></div>
      {token ? <NewPassword token={token} /> : <RequestLink />}
    </div>
  )
}

function RequestLink() {
  const location = useLocation()
  const [f, setF] = useState({ memberId: location.state?.memberId ?? '', email: '' })
  const [sent, setSent] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      setSent(await api('/password/reset/request', { method: 'POST', body: f }))
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }
  if (sent) {
    return (
      <div className="find-ok">
        <p>{sent.message} 링크는 {sent.validMinutes}분간 유효합니다.</p>
        <p className="sub">메일을 받지 못하셨다면 아이디와 가입 시 등록한 이메일을 확인해 주세요.<br />개인정보 보호를 위해 입력 정보의 일치 여부는 안내하지 않습니다.</p>
        {sent.demoLink && (
          <div className="demo-mail">
            <p className="demo-note"><b>테스트용 메일함</b> · 테스트 환경에서는 이메일을 발송하지 않습니다.<br />아래에서 메일 내용을 확인해 주세요.</p>
            <p>H MALL 비밀번호 재설정 안내<br />아래 링크에서 새 비밀번호를 설정해 주세요.<br />본인이 요청하지 않았다면 이 메일을 무시해 주세요.</p>
            <Link className="btn blk full" to={sent.demoLink}>비밀번호 재설정하기</Link>
          </div>
        )}
        <button type="button" className="btn full" onClick={() => setSent(null)}>다시 요청</button>
      </div>
    )
  }
  return (
    <form onSubmit={submit}>
      {error && <div className="msg err" role="alert">{error}</div>}
      <input className="in" value={f.memberId} onChange={(e) => setF({ ...f, memberId: e.target.value })} placeholder="아이디" autoComplete="username" autoFocus={!f.memberId} />
      <input className="in" type="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} placeholder="가입한 이메일" autoComplete="email" autoFocus={!!f.memberId} />
      <button type="submit" className="btn blk full" disabled={busy || !f.memberId.trim() || !f.email.trim()}>재설정 링크 받기</button>
      <p className="sub">아이디와 가입 시 등록한 이메일이 일치하면 비밀번호 재설정 링크를 보내드립니다.<br />링크는 30분간 유효합니다.<br />아이디를 잊으셨다면 <Link className="lnk" to="/find/id">아이디 찾기</Link>를 이용해 주세요.</p>
    </form>
  )
}

function NewPassword({ token }) {
  const [target, setTarget] = useState(null)
  const [error, setError] = useState(null)
  const [pw, setPw] = useState({ password: '', passwordConfirm: '' })
  const [done, setDone] = useState(null)
  const [busy, setBusy] = useState(false)
  useEffect(() => {
    api('/password/reset?token=' + encodeURIComponent(token)).then(setTarget).catch((e) => setError(e.message))
  }, [token])

  if (done) {
    return (
      <div className="find-ok">
        <p>비밀번호가 변경되었습니다. 새 비밀번호로 로그인해 주세요.{done.revokedDevices > 0 && ` 자동 로그인한 기기 ${done.revokedDevices}대는 로그아웃했습니다.`}</p>
        <Link className="btn blk full" to="/login" state={{ memberId: done.memberId }}>로그인</Link>
      </div>
    )
  }
  if (error && !target) {
    return <div className="find-ok"><div className="msg err" role="alert">{error}</div><Link className="btn full" to="/password/reset">다시 요청</Link></div>
  }
  if (!target) return null
  const problem = pw.password ? passwordProblem(pw.password, target.memberId) : null
  const mismatch = pw.passwordConfirm && pw.password !== pw.passwordConfirm
  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      setDone(await api('/password/reset', { method: 'POST', body: { token, ...pw } }))
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }
  return (
    <form onSubmit={submit}>
      <p className="sub">아이디 <b>{target.memberId}</b> · {target.expiresAt.replace('T', ' ').slice(11, 16)}까지 유효한 링크입니다.</p>
      {error && <div className="msg err" role="alert">{error}</div>}
      <input className="in" type="password" value={pw.password} onChange={(e) => setPw({ ...pw, password: e.target.value })} placeholder="새 비밀번호 (8~20자, 영문·숫자·특수문자 2종 이상)" autoComplete="new-password" autoFocus />
      {problem && <p className="fe err-t">{problem}</p>}
      <input className="in" type="password" value={pw.passwordConfirm} onChange={(e) => setPw({ ...pw, passwordConfirm: e.target.value })} placeholder="새 비밀번호 확인" autoComplete="new-password" />
      {mismatch && <p className="fe err-t">비밀번호가 서로 다릅니다.</p>}
      <button type="submit" className="btn blk full" disabled={busy || !pw.password || !!problem || pw.password !== pw.passwordConfirm}>비밀번호 변경</button>
      <p className="sub">현재 비밀번호와 최근 사용한 비밀번호 3개는 다시 사용할 수 없습니다.<br />변경 시 계정 잠금과 모든 기기의 자동 로그인이 해제됩니다.</p>
    </form>
  )
}
