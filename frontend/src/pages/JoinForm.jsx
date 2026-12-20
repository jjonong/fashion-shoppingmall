import { Fragment, useEffect, useRef, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import { useTitle } from '../AppContext.jsx'

/** 비밀번호 규칙 (서버 MemberRules.passwordProblem과 같음, 서버가 한 번 더 검사). 맞으면 null */
function passwordProblem(p, id) {
  if (p.length < 8 || p.length > 20) return '비밀번호는 8~20자로 입력해 주세요.'
  if (/[^\x21-\x7e]/.test(p)) return '비밀번호에는 공백·한글을 쓸 수 없습니다.'
  const kinds = (/[A-Za-z]/.test(p) ? 1 : 0) + (/[0-9]/.test(p) ? 1 : 0) + (/[^A-Za-z0-9]/.test(p) ? 1 : 0)
  if (kinds < 2) return '비밀번호는 영문·숫자·특수문자 중 2종류 이상을 섞어 주세요.'
  if (id && p.toLowerCase().includes(id.toLowerCase())) return '비밀번호에 아이디를 넣을 수 없습니다.'
  return null
}

const EMPTY = {
  terms: [], smsMarketing: false, emailMarketing: false, pushMarketing: false, nightPushMarketing: false,
  memberId: '', password: '', passwordConfirm: '', emailLocal: '', emailDomain: '', nickname: '', styles: [],
}

/**
 * 회원가입 2~4단계 (약관 동의 → 정보 입력 → 취향 선택)를 한 화면에서 입력하고 [가입 완료]로 한 번에 보냄.
 * 서버가 맞지 않는 칸을 알려 주면 그 단계를 열고 칸 아래에 문장을 보여 준다.
 */
export default function JoinForm() {
  const navigate = useNavigate()
  const [info, setInfo] = useState(null) // 본인인증 결과·약관·스타일
  const [noIdentity, setNoIdentity] = useState(false)
  const [step, setStep] = useState(2)
  const [f, setF] = useState(EMPTY)
  const [emailPick, setEmailPick] = useState('') // 고른 도메인 ('' = 직접 입력)
  const [errors, setErrors] = useState({}) // 서버가 알려 준 칸별 오류
  const [dup, setDup] = useState({}) // 중복 확인 결과
  const [termsMsg, setTermsMsg] = useState(null)
  const [styleOver, setStyleOver] = useState(false)
  const [busy, setBusy] = useState(false)
  const [emailCode, setEmailCode] = useState(null) // 보낸 이메일 인증번호 { email, demoCode, leftSeconds }
  const [emailLeft, setEmailLeft] = useState(0) // 인증번호 남은 시간(초)
  const [emailInput, setEmailInput] = useState('') // 입력한 인증번호
  const [verifiedEmail, setVerifiedEmail] = useState(null) // 인증을 마친 주소
  const refs = { password: useRef(null), passwordConfirm: useRef(null), emailLocal: useRef(null), emailDomain: useRef(null), emailCode: useRef(null) }
  useTitle('회원가입')

  useEffect(() => {
    api('/join/form').then((r) => {
      setInfo(r)
      // 화면을 다시 열면 인증 중이던(또는 인증한) 주소를 칸에 다시 채움
      const email = r.verifiedEmail ?? r.emailCode?.email
      if (email) {
        const at = email.lastIndexOf('@')
        const domain = email.slice(at + 1)
        setF((old) => ({ ...old, emailLocal: email.slice(0, at), emailDomain: domain }))
        setEmailPick(r.emailDomains.includes(domain) ? domain : '')
      }
      setVerifiedEmail(r.verifiedEmail)
      setEmailCode(r.emailCode)
      setEmailLeft(r.emailCode?.leftSeconds ?? 0)
    }).catch(() => setNoIdentity(true))
  }, [])

  // 이메일 인증번호 남은 시간
  useEffect(() => {
    if (emailLeft <= 0) return
    const t = setTimeout(() => setEmailLeft(emailLeft - 1), 1000)
    return () => clearTimeout(t)
  }, [emailLeft])

  if (noIdentity) return <Navigate to="/join" replace />
  if (!info) return <div className="wrap auth"><h1 className="pt c">JOIN</h1></div>

  const maxStyles = info.maxStyles
  const marketingTerm = info.terms.find((t) => t.termsType === 'MARKETING')
  const required = info.terms.filter((t) => t.isRequired === 'Y').map((t) => t.termsType)
  const termsOk = required.every((t) => f.terms.includes(t))
  const pwRule = f.password ? passwordProblem(f.password, f.memberId.trim()) : null
  const pwSame = f.passwordConfirm ? f.password === f.passwordConfirm : null
  const filled = ['memberId', 'emailLocal', 'emailDomain', 'nickname'].every((n) => f[n].trim() !== '')
  const email = f.emailLocal.trim() && f.emailDomain.trim() ? `${f.emailLocal.trim()}@${f.emailDomain.trim()}` : ''
  const same = (a, b) => !!a && !!b && a.toLowerCase() === b.toLowerCase() // 이메일은 대소문자 구분 없음(DB와 같게)
  const emailOk = same(email, verifiedEmail)
  const codeSent = !emailOk && emailCode && same(email, emailCode.email) // 지금 칸의 주소로 보낸 인증번호
  const infoOk = filled && f.password !== '' && !pwRule && f.password === f.passwordConfirm && emailOk

  // 값을 바꾸면 그 칸의 서버 오류·중복 확인 결과는 지움
  const change = (patch, ...fields) => {
    setF((old) => ({ ...old, ...patch }))
    setErrors((old) => { const e = { ...old }; fields.forEach((k) => delete e[k]); return e })
    setDup((old) => { const d = { ...old }; fields.forEach((k) => delete d[k]); return d })
  }
  const input = (name, dupKey = name) => (e) => change({ [name]: e.target.value }, dupKey)

  // ---------------------------------------------------------------- 약관 · 마케팅 수신 채널
  // 마케팅 정보 수신 동의 ↔ 수신 채널
  //  · 동의를 체크하면 문자·이메일·앱 푸시를 켜고(야간 푸시는 따로 동의해야 해서 켜지 않음), 풀면 채널을 모두 끔
  //  · 채널을 하나라도 고르면 동의를 체크하고, 채널을 다 끄면 동의도 풂
  //  · 야간 푸시를 켜면 앱 푸시도 켜고, 앱 푸시를 끄면 야간 푸시도 끔
  const withMarketing = (terms, on, old) => {
    const channels = on
      ? (old.smsMarketing || old.emailMarketing || old.pushMarketing
        ? {} : { smsMarketing: true, emailMarketing: true, pushMarketing: true })
      : { smsMarketing: false, emailMarketing: false, pushMarketing: false, nightPushMarketing: false }
    return { terms, ...channels }
  }
  const toggleTerm = (type) => {
    const on = !f.terms.includes(type)
    const terms = on ? [...f.terms, type] : f.terms.filter((t) => t !== type)
    change(type === 'MARKETING' ? withMarketing(terms, on, f) : { terms }, 'terms', 'marketing')
    setTermsMsg(null)
  }
  const allOn = info.terms.every((t) => f.terms.includes(t.termsType))
  const toggleAll = () => {
    const terms = allOn ? [] : info.terms.map((t) => t.termsType)
    change(marketingTerm ? withMarketing(terms, !allOn, f) : { terms }, 'terms', 'marketing')
    setTermsMsg(null)
  }
  const toggleChannel = (name) => {
    const next = { ...f, [name]: !f[name] }
    if (name === 'nightPushMarketing' && next.nightPushMarketing) next.pushMarketing = true
    if (name === 'pushMarketing' && !next.pushMarketing) next.nightPushMarketing = false
    if (marketingTerm) {
      const on = next.smsMarketing || next.emailMarketing || next.pushMarketing
      next.terms = on ? [...new Set([...f.terms, 'MARKETING'])] : f.terms.filter((t) => t !== 'MARKETING')
    }
    change(next, 'marketing', 'terms')
  }

  // ---------------------------------------------------------------- 이메일: 아이디 칸 @ 도메인 칸
  const emailLocalChanged = (e) => {
    const v = e.target.value
    const at = v.indexOf('@')
    if (at < 0) return change({ emailLocal: v }, 'email')
    // 아이디 칸에 @를 치거나 주소를 통째로 붙여 넣으면 @ 뒤를 도메인 칸으로
    const domain = v.slice(at + 1).replace(/@/g, '')
    const pick = info.emailDomains.includes(domain) ? domain : ''
    setEmailPick(pick)
    change({ emailLocal: v.slice(0, at), emailDomain: domain }, 'email')
    if (!pick) setTimeout(() => refs.emailDomain.current?.focus()) // 이어서 치는 글자가 도메인 칸으로
  }
  const pickChanged = (e) => {
    setEmailPick(e.target.value)
    change({ emailDomain: e.target.value }, 'email')
    if (!e.target.value) setTimeout(() => refs.emailDomain.current?.focus())
  }

  // [인증번호 받기]: 서버가 형식·중복을 확인하고 인증번호를 만듦(연습용: 메일 대신 화면에 보여 줌)
  const sendEmailCode = async () => {
    setBusy(true)
    try {
      const r = await api('/join/email/send', { method: 'POST', body: { email } })
      setEmailCode(r)
      setEmailLeft(r.leftSeconds)
      setVerifiedEmail(null) // 서버도 앞의 인증을 지움
      setEmailInput('')
      setErrors((old) => { const e = { ...old }; delete e.email; delete e.emailCode; return e })
      setTimeout(() => refs.emailCode.current?.focus())
    } catch (e) {
      setErrors((old) => ({ ...old, email: e.message }))
    } finally {
      setBusy(false)
    }
  }
  // [확인]: 맞으면 인증 완료
  const verifyEmailCode = async () => {
    setBusy(true)
    try {
      const r = await api('/join/email/verify', { method: 'POST', body: { email, code: emailInput } })
      setVerifiedEmail(r.email)
      setEmailCode(null)
      setEmailLeft(0)
      setErrors((old) => { const e = { ...old }; delete e.email; delete e.emailCode; return e })
    } catch (e) {
      setErrors((old) => ({ ...old, emailCode: e.message }))
      if (/다시 받아/.test(e.message)) setEmailCode(null) // 시간 초과·5번 틀림: 서버도 인증번호를 지움
    } finally {
      setBusy(false)
    }
  }

  const check = async (field) => {
    const r = await api(`/join/check?field=${field}&value=${encodeURIComponent(f[field])}`)
    setDup((old) => ({ ...old, [field]: r }))
  }

  // ---------------------------------------------------------------- 취향: 최대 개수까지만
  const toggleStyle = (code) => {
    if (f.styles.includes(code)) {
      setStyleOver(false)
      return change({ styles: f.styles.filter((s) => s !== code) }, 'style')
    }
    if (f.styles.length >= maxStyles) return setStyleOver(true)
    change({ styles: [...f.styles, code] }, 'style')
  }

  // ---------------------------------------------------------------- 단계 이동
  // 넘어가기 전에 앞 단계를 확인: 문제가 있으면 그 단계를 열고 그 칸으로
  const go = (target) => {
    if (target > 2 && !termsOk) {
      setStep(2)
      setTermsMsg('필수 약관에 모두 동의해 주세요.')
      return false
    }
    if (target > 3) {
      const bad = !f.password || pwRule ? 'password' : f.password !== f.passwordConfirm ? 'passwordConfirm' : !emailOk ? 'emailLocal' : null
      if (bad === 'emailLocal' && !errors.email) setErrors((old) => ({ ...old, email: '이메일 인증을 해 주세요.' }))
      if (bad) {
        setStep(3)
        setTimeout(() => refs[bad].current?.focus())
        return false
      }
    }
    setStep(target)
    return true
  }

  const submit = async (e) => {
    e.preventDefault()
    if (!go(4)) return
    setBusy(true)
    try {
      const r = await api('/join', { method: 'POST', body: f })
      navigate('/login', { replace: true, state: { joined: r.nickname, memberId: r.memberId } })
    } catch (err) {
      if (err.status === 409 || err.status === 403) {
        // 본인인증 결과로 가입할 수 없음(같은 사람 가입 등) → 1단계부터 다시
        navigate('/join', { replace: true, state: { error: err.message } })
        return
      }
      setErrors({ [err.data?.field ?? 'form']: err.message })
      setStep(err.data?.step ?? 3)
    } finally {
      setBusy(false)
    }
  }

  const err = (k) => errors[k] && <span className="err-t">{errors[k]}</span>
  const dupMsg = (k) => dup[k] && <small className={'dupmsg on' + (dup[k].available ? '' : ' no')}>{dup[k].message}</small>
  const pwMsg = (text, ok) => <span className={'pwmsg on' + (ok ? ' ok' : '')}>{text}</span>
  const stepLabel = (n, label, done) => (
    <span className={'js' + (step === n ? ' on' : done ? ' done' : '')} onClick={() => go(n)} role="button" tabIndex={0}><b>0{n}</b>{label}</span>
  )
  const id = info.identity

  return (
    <div className="wrap auth"><h1 className="pt c">JOIN</h1>
      <div className="jsteps">
        <span className="js done"><b>01</b>본인인증</span>
        {stepLabel(2, '약관 동의', termsOk)}{stepLabel(3, '정보 입력', infoOk)}{stepLabel(4, '취향 선택', false)}
      </div>

      <form onSubmit={submit}>
        {/* 02 약관 동의 */}
        <section className={'t-pane' + (step === 2 ? ' on' : '')}><h3>약관 동의</h3>
          <table className="tb kv"><tbody>
            <tr><th>이름</th><td>{id.name}</td></tr><tr><th>휴대폰</th><td>{id.phone}</td></tr>
            <tr><th>생년월일 · 성별</th><td>{id.birthDate} · {id.gender}</td></tr>
          </tbody></table>
          {errors.terms && <div className="msg err">{errors.terms}</div>}
          <div className="agree-all"><input type="checkbox" className="tg ckb" id="ta" checked={allOn} onChange={toggleAll} /><label htmlFor="ta" className="ck"></label><label htmlFor="ta"><b>전체 동의</b></label></div>
          {info.terms.map((t, i) => (
            <div className="agree" key={t.termsType}>
              <input type="checkbox" className="tg ckb" id={'jt' + i} checked={f.terms.includes(t.termsType)} onChange={() => toggleTerm(t.termsType)} />
              <label htmlFor={'jt' + i} className="ck"></label>
              <label htmlFor={'jt' + i}>{t.isRequired === 'Y' ? '[필수]' : '[선택]'} {t.termsName}</label>
              <details className="acc sm"><summary>보기</summary><p style={{ whiteSpace: 'pre-line' }}>{t.termsContent}</p></details>
            </div>
          ))}
          <div className="sub-ch">마케팅 수신 채널
            {[['smsMarketing', '문자'], ['emailMarketing', '이메일'], ['pushMarketing', '앱 푸시'], ['nightPushMarketing', '야간(21~8시) 푸시']].map(([name, label], i) => (
              <Fragment key={name}><input type="checkbox" className="tg mk" id={'mk' + i} checked={f[name]} onChange={() => toggleChannel(name)} /><label htmlFor={'mk' + i} className="chip">{label}</label></Fragment>
            ))}
          </div>
          {err('marketing')}
          <p className="sub">마케팅 정보 수신에 동의하면 받을 채널을 하나 이상 골라 주세요. 야간 푸시는 앱 푸시를 켜야 고를 수 있습니다.</p>
          {termsMsg && pwMsg(termsMsg, false)}
          <button type="button" className="btn blk full" onClick={() => go(3)}>다음</button>
        </section>

        {/* 03 정보 입력 */}
        <section className={'t-pane' + (step === 3 ? ' on' : '')}><h3>정보 입력</h3>
          <div className="fl">아이디
            <div className="dup"><input className={'in' + (errors.memberId ? ' bad' : '')} value={f.memberId} onChange={input('memberId')} autoComplete="username" /><button type="button" className="btn sm" onClick={() => check('memberId')}>중복 확인</button>{dupMsg('memberId')}</div>
            {err('memberId')}
            <small>영문 소문자로 시작, 영문 소문자·숫자 4~20자. 바꿀 수 없고 탈퇴 후에도 다시 쓸 수 없습니다.</small>
          </div>
          <label className="fl">비밀번호
            <input ref={refs.password} className={'in' + (errors.password || pwRule ? ' bad' : '')} type="password" value={f.password} onChange={input('password')} autoComplete="new-password" />
            {f.password && (pwRule ? pwMsg(pwRule, false) : pwMsg('사용할 수 있는 비밀번호입니다.', true))}
            {err('password')}
            <small>8~20자, 영문·숫자·특수문자 중 2종류 이상, 아이디는 넣을 수 없습니다.</small>
          </label>
          <label className="fl">비밀번호 확인
            <input ref={refs.passwordConfirm} className={'in' + (errors.passwordConfirm || pwSame === false ? ' bad' : '')} type="password" value={f.passwordConfirm} onChange={input('passwordConfirm')} autoComplete="new-password" />
            {pwSame === true && pwMsg('비밀번호가 일치합니다.', true)}
            {pwSame === false && pwMsg('비밀번호가 서로 다릅니다.', false)}
            {err('passwordConfirm')}
          </label>
          <div className="fl">이메일
            <div className="dup em">
              <input ref={refs.emailLocal} className={'in' + (errors.email ? ' bad' : '')} value={f.emailLocal} onChange={emailLocalChanged} maxLength={64} aria-label="이메일 아이디" />
              <span className="at">@</span>
              <input ref={refs.emailDomain} className={'in' + (errors.email ? ' bad' : '')} value={f.emailDomain} onChange={input('emailDomain', 'email')} readOnly={emailPick !== ''} maxLength={100} aria-label="이메일 도메인" />
              <select className="in pick" value={emailPick} onChange={pickChanged} aria-label="이메일 도메인 고르기">
                <option value="">직접 입력</option>
                {info.emailDomains.map((d) => <option key={d}>{d}</option>)}
              </select>
              {emailOk
                ? <button type="button" className="btn sm em-done" disabled>인증 완료 ✓</button>
                : <button type="button" className="btn sm" onClick={sendEmailCode} disabled={busy || !email}>{codeSent ? '다시 받기' : '인증번호 받기'}</button>}
            </div>
            {err('email')}
            {emailOk && pwMsg('인증된 이메일입니다.', true)}
            {codeSent && (
              <>
                <div className="em-code">
                  <input ref={refs.emailCode} className={'in' + (errors.emailCode ? ' bad' : '')} value={emailInput} onChange={(e) => { setEmailInput(e.target.value.replace(/[^0-9]/g, '').slice(0, 6)); setErrors((old) => { const x = { ...old }; delete x.emailCode; return x }) }}
                    onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); if (emailInput.length === 6) verifyEmailCode() } }}
                    inputMode="numeric" placeholder="인증번호 6자리" autoComplete="one-time-code" aria-label="이메일 인증번호" />
                  <span className="timer">{emailLeft <= 0 ? '시간 초과' : `${Math.floor(emailLeft / 60)}:${String(emailLeft % 60).padStart(2, '0')}`}</span>
                  <button type="button" className="btn sm" onClick={verifyEmailCode} disabled={busy || emailInput.length !== 6 || emailLeft <= 0}>확인</button>
                </div>
                {err('emailCode')}
                <small className="em-demo">연습용 인증번호 <b>{emailCode.demoCode}</b> (실제 서비스는 {emailCode.email}로 메일을 보냅니다)</small>
              </>
            )}
            <small>가입할 때 이메일 인증이 필요합니다. 인증번호는 10분 동안 쓸 수 있고, 대소문자는 구분하지 않습니다.</small>
          </div>
          <div className="fl">닉네임
            <div className="dup"><input className={'in' + (errors.nickname ? ' bad' : '')} value={f.nickname} onChange={input('nickname')} /><button type="button" className="btn sm" onClick={() => check('nickname')}>중복 확인</button>{dupMsg('nickname')}</div>
            {err('nickname')}
            <small>2~12자 한글·영문·숫자·_.</small>
          </div>
          {(errors.joinChannel || errors.form) && <div className="msg err">{errors.joinChannel || errors.form}</div>}
          <button type="button" className="btn blk full" onClick={() => go(4)}>다음</button>
          <button type="button" className="btn full" onClick={() => setStep(2)}>이전</button>
        </section>

        {/* 04 취향 선택 */}
        <section className={'t-pane' + (step === 4 ? ' on' : '')}><h3>어떤 스타일을 좋아하세요? <small>최대 {maxStyles}개 · 건너뛰어도 됩니다</small></h3>
          {errors.style && <div className="msg err">{errors.style}</div>}
          <p className={'sty-count' + (styleOver ? ' over' : '')}>
            {styleOver ? `스타일은 최대 ${maxStyles}개까지 고를 수 있습니다. 바꾸려면 고른 것을 먼저 풀어 주세요.` : `${f.styles.length} / ${maxStyles}개 선택`}
          </p>
          <div className="styles">
            {info.styles.map((s, i) => {
              const on = f.styles.includes(s.styleCode)
              return (
                <Fragment key={s.styleCode}>
                  <input type="checkbox" className={'tg sy' + (!on && f.styles.length >= maxStyles ? ' full' : '')} id={'sy' + i} checked={on} onChange={() => toggleStyle(s.styleCode)} />
                  <label htmlFor={'sy' + i} className="sty"><b>{s.styleName}</b><small>{s.styleCode}</small></label>
                </Fragment>
              )
            })}
          </div>
          <button type="submit" className="btn blk full" disabled={busy}>가입 완료</button>
          <button type="button" className="btn full" onClick={() => setStep(3)}>이전</button>
          <p className="sub">가입 완료를 누르면 약관·정보·취향을 한 번에 확인하고, 맞지 않는 칸이 있으면 그 단계로 돌아가 알려 줍니다.</p>
        </section>
      </form>
    </div>
  )
}
