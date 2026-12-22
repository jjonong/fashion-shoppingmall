import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'

/** 로그인 후 돌아갈 주소: 우리 사이트 안의 경로만 (다른 사이트로 보내는 주소 조작 방지) */
function safeRedirect(r) {
  return r && r.startsWith('/') && !r.startsWith('//') && !r.includes('\\') ? r : '/'
}

export default function Login() {
  const { setMember, setCartCount } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [params] = useSearchParams()
  const joined = location.state?.joined // 가입 직후: 환영 문장 + 아이디 채움
  const [memberId, setMemberId] = useState(location.state?.memberId ?? '')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [saveId, setSaveId] = useState(false)
  const [autoLogin, setAutoLogin] = useState(false)
  useTitle('로그인')

  // 저장한 아이디: 쿠키는 HttpOnly라 서버에 물어봄 (가입 직후 넘어온 아이디가 있으면 그것을)
  useEffect(() => {
    api('/login/form').then((r) => {
      if (!r.savedId) return
      setSaveId(true)
      setMemberId((id) => id || r.savedId)
    }).catch(() => {})
  }, [])

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      const r = await api('/login', { method: 'POST', body: { memberId, password, saveId, autoLogin } })
      setMember(r.member)
      setCartCount(r.cartCount)
      navigate(safeRedirect(params.get('redirect')), { replace: true })
    } catch (err) {
      setError(err.message)
      setPassword('')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="wrap auth"><h1 className="pt c">LOGIN</h1>
      <div className="auth-tabs"><span className="at" style={{ borderBottom: '2px solid #111', color: '#111' }}>회원 로그인</span></div>
      {joined && !error && <div className="msg"><b>{joined}</b>님, 가입을 환영합니다. 로그인해 주세요.</div>}
      {error && <div className="msg err">{error}</div>}
      <form onSubmit={submit}>
        <input className="in" value={memberId} onChange={(e) => setMemberId(e.target.value)} placeholder="아이디 (영문 소문자·숫자 4~20자)" autoComplete="username" autoFocus={!memberId} />
        <input className="in" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="비밀번호" autoComplete="current-password" autoFocus={!!memberId} />
        <div className="auth-row">
          <input type="checkbox" className="tg ckb" id="save-id" checked={saveId} onChange={(e) => setSaveId(e.target.checked)} /><label htmlFor="save-id" className="ck"></label><label htmlFor="save-id">아이디 저장</label>
          <input type="checkbox" className="tg ckb" id="auto" checked={autoLogin} onChange={(e) => setAutoLogin(e.target.checked)} /><label htmlFor="auto" className="ck"></label><label htmlFor="auto">자동 로그인</label>
        </div>
        {autoLogin && <p className="sub auth-warn">30일 동안 로그인 상태를 유지합니다. 여러 사람이 쓰는 PC에서는 사용하지 마세요.</p>}
        <button type="submit" className="btn blk full" disabled={busy}>로그인</button>
        <Link className="btn full" to="/join">회원가입</Link>
        <p className="sub">5회 연속 틀리면 30분 동안 잠깁니다. 로그인 시도는 성공·실패 모두 로그인 기록에 3개월 보관합니다.</p>
      </form>
    </div>
  )
}
