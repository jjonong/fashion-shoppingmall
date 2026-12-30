import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

export const LOG_TYPE = { LOGIN: '로그인', LOGIN_FAIL: '로그인 실패', VIEW: '개인정보 조회', UNMASK: '마스킹 해제', DOWNLOAD: '다운로드', UPDATE: '수정' }

/** 운영자 접속 기록 (2년 보관) */
export default function AdminLogs() {
  const [params, setParams] = useSearchParams()
  const type = params.get('type') || ''
  const adminId = params.get('adminId') || ''
  const page = params.get('page') || '1'
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [who, setWho] = useState(adminId)

  useEffect(() => {
    let alive = true
    api('/admin/access-logs?' + new URLSearchParams({ type, adminId, page })).then((d) => { if (alive) { setData(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [type, adminId, page])

  const go = (n) => setParams(Object.fromEntries(Object.entries({ type, adminId, ...n }).filter(([, v]) => v)))
  return (
    <>
      <h1 className="pt">접속 기록 <Info>2년간 보관 후 자동 삭제됩니다.</Info></h1>
      <div className="flt">
        <div className="chips">
          {[['', '전체'], ...Object.entries(LOG_TYPE)].map(([v, l]) => <button key={v} type="button" className={'chip' + (type === v ? ' on' : '')} onClick={() => go({ type: v })}>{l}</button>)}
        </div>
        <form className="p-search" onSubmit={(e) => { e.preventDefault(); go({ adminId: who.trim() }) }}>
          <input className="in sm" value={who} onChange={(e) => setWho(e.target.value)} placeholder="운영자 아이디" aria-label="운영자 아이디" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
      </div>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <p className="p-count sub">{won(data.total)}건</p>
          <div className="tb-scroll">
            <table className="tb p-tb">
              <Cols w={[150, 130, 130, 180, 0, 130]} />
              <thead><tr><th>일시</th><th>운영자</th><th>업무</th><th>대상</th><th>내용</th><th>접속 IP</th></tr></thead>
              <tbody>
                {data.rows.length === 0 && <tr><td colSpan="6" className="sub">기록이 없습니다.</td></tr>}
                {data.rows.map((l) => (
                  <tr key={l.adminId + l.logNo}><td>{at(l.createdAt)}</td><td>{l.adminName}<br /><small>{l.adminId}</small></td><td>{LOG_TYPE[l.accessType]}</td><td>{l.memberId || l.orderNo || '-'}</td><td className="ad-l">{l.accessDetail || '-'}</td><td>{l.ipAddress}</td></tr>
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
