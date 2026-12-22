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
  const [providers, setProviders] = useState([])
  const [social, setSocial] = useState(null) // 연습용 소셜 로그인 창을 연 제공자
  const [socialAccount, setSocialAccount] = useState('')
  useTitle('로그인')

  // 저장한 아이디: 쿠키는 HttpOnly라 서버에 물어봄 (가입 직후 넘어온 아이디가 있으면 그것을)
  useEffect(() => {
    api('/login/form').then((r) => {
      setProviders(r.providers ?? [])
      if (!r.savedId) return
      setSaveId(true)
      setMemberId((id) => id || r.savedId)
    }).catch(() => {})
  }, [])

  const submit = (e) => {
    e.preventDefault()
    run('/login', { memberId, password, saveId, autoLogin })
  }

  // 연습용 소셜 로그인: 회원 정보에서 연동한 계정(이메일)만
  const socialLogin = (e) => {
    e.preventDefault()
    run('/login/social', { provider: social.code, account: socialAccount, autoLogin })
  }

  const run = async (path, body) => {
    setBusy(true)
    try {
      const r = await api(path, { method: 'POST', body })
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
        <div className="soc-h">소셜 계정으로 로그인 <small>가입 후 회원 정보에서 연동한 계정만</small></div>
        <div className="soc">{providers.map((p) => (
          <button key={p.code} type="button" className={'chip' + (social?.code === p.code ? ' on' : '')} onClick={() => { setSocial(social?.code === p.code ? null : p); setSocialAccount(''); setError(null) }}>{p.name}</button>
        ))}</div>
        <p className="sub">5회 연속 틀리면 30분 동안 잠깁니다. 로그인 시도는 성공·실패 모두 로그인 기록에 3개월 보관합니다.</p>
      </form>
      {social && (
        <form className="soc-practice" onSubmit={socialLogin}>
          <p className="demo-note"><b>연습용 {social.name} 로그인 창</b> · 실제 소셜 로그인은 {social.name} 개발자 등록과 키가 필요해서, 회원 정보에서 연동할 때 적은 계정을 그대로 적으면 로그인한 것으로 처리합니다. 실제 {social.name} 비밀번호는 넣지 마세요.</p>
          <div className="my-row"><input className="in" type="email" placeholder={`${social.name} 계정 (이메일)`} value={socialAccount} onChange={(e) => setSocialAccount(e.target.value)} autoFocus />
            <button type="submit" className="btn sm blk" disabled={busy || !socialAccount.trim()}>{social.name}로 로그인</button></div>
        </form>
      )}
    </div>
  )
}
