import { useState } from 'react'
import { api } from '../../api.js'
import LoginDevices from '../../components/LoginDevices.jsx'
import { passwordProblem } from '../../rules.js'
import { usePartner } from './PartnerApp.jsx'

const EMPTY = { current: '', password: '', passwordConfirm: '' }

/** 비밀번호 변경: 다른 브라우저의 로그인은 끊김 */
export default function PartnerPassword() {
  const { user } = usePartner()
  const [f, setF] = useState(EMPTY)
  const [msg, setMsg] = useState(null)
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const problem = f.password ? passwordProblem(f.password, user.brandUserId) : null
  const submit = async (e) => {
    e.preventDefault()
    try {
      await api('/partner/password', { method: 'POST', body: f })
      setF(EMPTY)
      setMsg({ text: '비밀번호를 변경했습니다. 다른 브라우저의 로그인 세션이 종료되었습니다.' })
    } catch (err) {
      setMsg({ err: true, text: err.message })
    }
  }
  return (
    <>
      <h1 className="pt">비밀번호 · 로그인 기기</h1>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')}>{msg.text}</div>}
      <form className="box" style={{ maxWidth: 520 }} onSubmit={submit}>
        <h3>비밀번호 변경</h3>
        <input className="in" type="password" value={f.current} onChange={set('current')} placeholder="현재 비밀번호" aria-label="현재 비밀번호" autoComplete="current-password" />
        <input className="in" type="password" value={f.password} onChange={set('password')} placeholder="새 비밀번호 (8~20자, 2종류 이상)" aria-label="새 비밀번호" autoComplete="new-password" />
        <input className="in" type="password" value={f.passwordConfirm} onChange={set('passwordConfirm')} placeholder="새 비밀번호 확인" aria-label="새 비밀번호 확인" autoComplete="new-password" />
        {(problem || (f.passwordConfirm && f.passwordConfirm !== f.password)) && <p className="p-warn">{problem || '새 비밀번호와 확인 입력값이 일치하지 않습니다.'}</p>}
        <button type="submit" className="btn blk full" disabled={!f.current || !f.password || !!problem || f.password !== f.passwordConfirm}>변경</button>
      </form>
      <LoginDevices base="/partner" again={msg} />
    </>
  )
}
