import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useTitle } from '../AppContext.jsx'

/** 휴면 해제 (/dormant?token=): 메일 링크를 열고 [휴면 해제]를 눌러야 풀림 (메일 프로그램이 링크를 미리 열어도 풀리지 않게) */
export default function Dormant() {
  const [params] = useSearchParams()
  const location = useLocation()
  const navigate = useNavigate()
  // 토큰은 주소창에서 바로 지우고 방문 기록 상태로만 둠
  const urlToken = params.get('token')
  const token = urlToken ?? location.state?.token
  const [memberId, setMemberId] = useState(null)
  const [done, setDone] = useState(false)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  useTitle('휴면 해제')
  useEffect(() => {
    if (urlToken) navigate('/dormant', { replace: true, state: { token: urlToken } })
  }, [urlToken, navigate])
  useEffect(() => {
    api('/dormant?token=' + encodeURIComponent(token ?? '')).then((r) => setMemberId(r.memberId)).catch((e) => setError(e.message))
  }, [token])

  const release = async () => {
    setBusy(true)
    setError(null)
    try {
      await api('/dormant/release', { method: 'POST', body: { token } })
      setDone(true)
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="wrap auth"><h1 className="pt c">휴면 해제</h1>
      {error && <div className="msg err" role="alert">{error}</div>}
      {done && (
        <div className="find-ok"><p>휴면을 해제했습니다. 다시 만나 반가워요. 로그인해 주세요.</p>
          <Link className="btn blk full" to="/login" state={{ memberId }}>로그인</Link></div>
      )}
      {!done && memberId && (
        <div className="find-ok"><p>아이디 <b>{memberId}</b>의 휴면을 해제하고 다시 이용합니다.</p>
          <button type="button" className="btn blk full" disabled={busy} onClick={release}>휴면 해제</button></div>
      )}
      {error && !memberId && <Link className="btn full" to="/login">로그인 화면으로</Link>}
    </div>
  )
}
