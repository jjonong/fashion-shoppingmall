import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { useTitle } from '../AppContext.jsx'
import IdentityForm from '../components/IdentityForm.jsx'

const PROVIDER = { KAKAO: '카카오', NAVER: '네이버', GOOGLE: 'Google', APPLE: 'Apple', FACEBOOK: 'Facebook', INSTAGRAM: 'Instagram' }
const STATUS = { DORMANT: '휴면 계정입니다. 로그인 후 휴면을 해제해 주세요.', SUSPENDED: '이용이 정지된 계정입니다.' }

/** 아이디 찾기: 가입할 때처럼 휴대폰 본인인증 → 가입한 아이디 */
export default function FindId() {
  const [found, setFound] = useState(null)
  const [busy, setBusy] = useState(false)
  useTitle('아이디 찾기')
  const find = async (f) => {
    setBusy(true)
    try {
      setFound(await api('/find/id', { method: 'POST', body: f }))
    } finally {
      setBusy(false)
    }
  }
  return (
    <div className="wrap auth"><h1 className="pt c">아이디 찾기</h1>
      <div className="auth-tabs"><span className="at on">아이디 찾기</span><Link className="at" to="/password/reset">비밀번호 재설정</Link></div>
      {found ? (
        <div className="find-ok">
          <p>본인인증한 정보로 가입한 아이디입니다.</p>
          <div className="find-id"><b>{found.memberId}</b><small>{found.joinedAt.slice(0, 10)} 가입</small></div>
          {found.providers.length > 0 && <p className="sub">연동한 소셜 계정: {found.providers.map((p) => PROVIDER[p] ?? p).join(' · ')}</p>}
          {STATUS[found.status] && <p className="sub">{STATUS[found.status]}</p>}
          <Link className="btn blk full" to="/login" state={{ memberId: found.memberId }}>로그인</Link>
          <Link className="btn full" to="/password/reset" state={{ memberId: found.memberId }}>비밀번호 재설정</Link>
        </div>
      ) : (
        <IdentityForm base="/find" submitLabel="아이디 찾기" onSubmit={find} busy={busy}
          note={<><b>테스트용 본인인증</b> · 가입 시 인증한 이름, 생년월일, 성별, 휴대폰 번호를 입력해 주세요.<br />인증번호는 문자 대신 화면에 표시됩니다.</>} />
      )}
    </div>
  )
}
