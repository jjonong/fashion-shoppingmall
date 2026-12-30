import { useEffect, useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'
import { State, Tabs } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

export const MEMBER_STATUS = { ACTIVE: '이용 중', DORMANT: '휴면', SUSPENDED: '이용 정지', WITHDRAWN: '탈퇴' }

/** 회원 찾기: 검색어는 개인정보일 수 있어 주소에 쓰지 않고 방문 기록 상태로만 (뒤로 가기 하면 그대로) */
export default function AdminMembers() {
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const grade = params.get('grade') || ''
  const page = Number(params.get('page')) || 1
  const q = useLocation().state?.q || ''
  const navigate = useNavigate()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [search, setSearch] = useState(q)

  useEffect(() => {
    let alive = true
    api('/admin/members/search', { method: 'POST', body: { q, status, grade, page } })
      .then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [q, status, grade, page])

  const go = (n, nextQ = q) => setParams(Object.fromEntries(Object.entries({ status, grade, ...n }).filter(([, v]) => v)), { state: { q: nextQ } })
  return (
    <>
      <h1 className="pt">회원 조회 <Info>아이디와 닉네임은 앞자리만 입력해도 검색할 수 있습니다. 이름·이메일·휴대폰 번호는 전체를 정확히 입력해 주십시오.</Info></h1>
      <Tabs label="회원 상태" value={status} onChange={(v) => go({ status: v })} items={[['', '전체', data?.counts.ALL], ...Object.entries(MEMBER_STATUS).map(([v, l]) => [v, l, data?.counts[v]])]} />
      <div className="flt">
        <select className="p-brand" value={grade} onChange={(e) => go({ grade: e.target.value })} aria-label="등급">
          <option value="">모든 등급</option>
          {data?.grades.map((g) => <option key={g.gradeCode} value={g.gradeCode}>{g.gradeName}</option>)}
        </select>
        <form className="p-search ad-find" onSubmit={(e) => { e.preventDefault(); go({}, search.trim()) }}>
          <input className="in sm" value={search} maxLength={100} onChange={(e) => setSearch(e.target.value)} placeholder="아이디·닉네임·이름·이메일·휴대폰" aria-label="회원 찾기" autoComplete="off" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
      </div>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="p-count sub">{won(data.total)}명</p>
          <div className="tb-scroll">
            <table className="tb p-tb">
              <Cols w={[130, 90, 0, 90, 120, 150, 150, 84]} />
              <thead><tr><th>아이디</th><th>이름</th><th>이메일</th><th>등급</th><th>상태</th><th>가입</th><th>마지막 로그인</th><th></th></tr></thead>
              <tbody>
                {data.rows.length === 0 && <tr><td colSpan="8" className="sub">회원이 없습니다.</td></tr>}
                {data.rows.map((m) => (
                  <tr key={m.memberId}>
                    <td>{m.memberId}<br /><small>{m.nickname}</small></td>
                    <td>{m.memberName}</td>
                    <td>{m.email || '-'}</td>
                    <td>{m.status === 'WITHDRAWN' ? '-' : m.gradeName}</td>
                    <td>{m.status === 'SUSPENDED' ? <><State code="SUSPENDED">이용 정지</State><br /><small>{m.suspendedUntil ? at(m.suspendedUntil) + '까지' : '기한 없음'}</small></> : <State code={m.status}>{MEMBER_STATUS[m.status]}</State>}</td>
                    <td>{at(m.joinedAt)}</td>
                    <td>{at(m.lastLoginAt)}</td>
                    <td><button type="button" className="btn sm" onClick={() => navigate('/admin/members/' + m.memberId)}>보기</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
