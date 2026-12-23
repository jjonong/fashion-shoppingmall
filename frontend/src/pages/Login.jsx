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
  const [dormant, setDormant] = useState(null) // 휴면 계정: {} = 안내, {message, demoLink} = 해제 링크를 보냄
  const [saveId, setSaveId] = useState(false)
  const [autoLogin, setAutoLogin] = useState(false)
  const [providers, setProviders] = useState([])
  const [social, setSocial] = useState(null) // 연습용 소셜 로그인 창을 연 제공자
  const [socialAccount, setSocialAccount] = useState('')
  const guestTab = params.get('tab') === 'guest'
  const [guest, setGuest] = useState({ orderNo: '', password: '' })
  useTitle(guestTab ? '비회원 주문 조회' : '로그인')
  useEffect(() => { setError(null) }, [guestTab])

  // 비회원 주문 조회: 맞으면 서버 세션에 그 주문을 두고 주문 상세로
  const lookup = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      const r = await api('/guest/orders/lookup', { method: 'POST', body: guest })
      navigate('/guest/orders/' + r.orderNo)
    } catch (err) {
      setError(err.message)
      setGuest((g) => ({ ...g, password: '' }))
    } finally {
      setBusy(false)
    }
  }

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
    setDormant(null)
    try {
      const r = await api(path, { method: 'POST', body })
      setMember(r.member)
      setCartCount(r.cartCount)
      navigate(safeRedirect(params.get('redirect')), { replace: true })
    } catch (err) {
      setPassword('')
      if (err.data?.field === 'dormant') {
        setError(null)
        setDormant({})
      } else {
        setError(err.message)
      }
    } finally {
      setBusy(false)
    }
  }

  // 휴면 해제 링크: 방금 비밀번호를 맞힌 이 브라우저에서만 받을 수 있음
  const requestRelease = async () => {
    setBusy(true)
    setError(null)
    try {
      setDormant(await api('/dormant/request', { method: 'POST', body: {} }))
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="wrap auth"><h1 className="pt c">LOGIN</h1>
      <div className="auth-tabs">
        <Link className={'at' + (!guestTab ? ' on' : '')} to={'/login' + (params.get('redirect') ? '?redirect=' + encodeURIComponent(params.get('redirect')) : '')} replace>회원 로그인</Link>
        <Link className={'at' + (guestTab ? ' on' : '')} to="/login?tab=guest" replace>비회원 주문 조회</Link>
      </div>
      {guestTab && <>
        {error && <div className="msg err">{error}</div>}
        <form onSubmit={lookup}>
          <input className="in" value={guest.orderNo} onChange={(e) => setGuest({ ...guest, orderNo: e.target.value.replace(/[^0-9]/g, '').slice(0, 14) })} placeholder="주문 번호 14자리 (예: 20261128000001)" inputMode="numeric" autoFocus />
          <input className="in" type="password" value={guest.password} onChange={(e) => setGuest({ ...guest, password: e.target.value })} placeholder="주문 비밀번호" autoComplete="off" />
          <button type="submit" className="btn blk full" disabled={busy || guest.orderNo.length !== 14 || !guest.password}>주문 조회</button>
          <p className="sub">비회원 주문은 주문 번호와 주문할 때 정한 비밀번호로 조회합니다. 5번 틀리면 10분 동안 조회할 수 없습니다.<br />주문 번호는 주문 완료 문자·메일에 있습니다.</p>
        </form>
      </>}
      {!guestTab && <>
      {joined && !error && <div className="msg"><b>{joined}</b>님, 가입을 환영합니다. 로그인해 주세요.</div>}
      {error && <div className="msg err">{error}</div>}
      {dormant && (
        <div className="find-ok dormant-box" role="status">
          {!dormant.message && <>
            <p><b>휴면 상태인 계정입니다.</b><br />1년 이상 로그인하지 않아 계정을 쉬게 해 두었습니다. 가입한 이메일로 받은 링크를 열면 바로 다시 쓸 수 있습니다. 포인트와 쿠폰은 유효기간이 남은 만큼 그대로입니다.</p>
            <button type="button" className="btn blk full" disabled={busy} onClick={requestRelease}>휴면 해제 링크 받기</button>
          </>}
          {dormant.message && <p>{dormant.message}</p>}
          {dormant.demoLink && (
            <div className="demo-mail">
              <p className="demo-note"><b>연습용 메일함</b> · 메일 서버가 없어서 보낸 메일을 여기에 보여 줍니다. 실서비스에서는 메일로만 보내고 화면에는 나오지 않습니다.</p>
              <p>H MALL 휴면 해제 안내<br />아래 링크에서 휴면을 해제해 주세요. 요청하지 않았다면 이 메일을 무시하세요.</p>
              <Link className="btn blk full" to={dormant.demoLink}>휴면 해제하기</Link>
            </div>
          )}
        </div>
      )}
      <form onSubmit={submit}>
        <input className="in" value={memberId} onChange={(e) => setMemberId(e.target.value)} placeholder="아이디 (영문 소문자·숫자 4~20자)" autoComplete="username" autoFocus={!memberId} />
        <input className="in" type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="비밀번호" autoComplete="current-password" autoFocus={!!memberId} />
        <div className="auth-row">
          <input type="checkbox" className="tg ckb" id="save-id" checked={saveId} onChange={(e) => setSaveId(e.target.checked)} /><label htmlFor="save-id" className="ck"></label><label htmlFor="save-id">아이디 저장</label>
          <input type="checkbox" className="tg ckb" id="auto" checked={autoLogin} onChange={(e) => setAutoLogin(e.target.checked)} /><label htmlFor="auto" className="ck"></label><label htmlFor="auto">자동 로그인</label>
          <span className="r"><Link className="lnk" to="/find/id">아이디 찾기</Link> · <Link className="lnk" to="/password/reset">비밀번호 재설정</Link></span>
        </div>
        {autoLogin && <p className="sub auth-warn">30일 동안 로그인 상태를 유지합니다. 여러 사람이 쓰는 PC에서는 사용하지 마세요.</p>}
        <button type="submit" className="btn blk full" disabled={busy}>로그인</button>
        <Link className="btn full" to="/join">회원가입</Link>
        {providers.length > 0 && <div className="soc-h">소셜 계정으로 로그인 <small>가입 후 회원 정보에서 연동한 계정만</small></div>}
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
      </>}
    </div>
  )
}
