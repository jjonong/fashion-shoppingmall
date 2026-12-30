import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { State } from './AdminUi.jsx'
import SellerWizard from './SellerWizard.jsx'
import { useAdmin } from './AdminApp.jsx'
import { sellerDrafts } from './sellerDrafts.js'
import Cols from '../../components/Cols.jsx'
import { BrandMarks } from '../../components/BrandMark.jsx'

export const SELLER_STATUS = { ACTIVE: '거래 중', SUSPENDED: '거래 정지', TERMINATED: '계약 해지' }
const ACCOUNT = { NONE: '없음', UNVERIFIED: '예금주 확인 전', VERIFIED: '확인' }

/** 입점사 목록. adding = 신규 입점 등록 팝업을 연 채로 (/admin/sellers/new) */
export default function AdminSellers({ adding }) {
  const navigate = useNavigate()
  const { state } = useLocation()
  const drafts = sellerDrafts(useAdmin().user.adminId).length
  const [added, setAdded] = useState(null) // 방금 등록한 입점사: 목록을 새로 부르고 그 줄을 잠깐 비춤
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const q = params.get('q') || ''
  const [rows, setRows] = useState(null)
  const [error, setError] = useState(null)
  const [search, setSearch] = useState(q)

  useEffect(() => {
    let alive = true
    api('/admin/sellers?' + new URLSearchParams({ status, q })).then((d) => { if (alive) { setRows(d); setError(null) } }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [status, q, added])

  const go = (n) => setParams(Object.fromEntries(Object.entries({ status, q, ...n }).filter(([, v]) => v)))
  return (
    <>
      <h1 className="pt">입점사 조회</h1>
      <div className="flt">
        <div className="chips">{[['', '전체'], ...Object.entries(SELLER_STATUS)].map(([v, l]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v })}>{l}</button>)}</div>
        <form className="p-search ad-find" onSubmit={(e) => { e.preventDefault(); go({ q: search.trim() }) }}>
          <input className="in sm" value={search} maxLength={100} onChange={(e) => setSearch(e.target.value)} placeholder="입점사·브랜드 이름·사업자등록번호" aria-label="입점사 찾기" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
        {drafts > 0 && <Link className="btn sm ad-add" to={'/admin/sellers/new' + (params.size ? '?' + params : '')} state={{ list: true }} onClick={() => setAdded(null)}>임시저장 목록 {drafts}</Link>}
        <Link className="btn sm blk ad-add" to={'/admin/sellers/new' + (params.size ? '?' + params : '')} onClick={() => setAdded(null)}>+ 신규 입점 등록</Link>
      </div>
      {error && <div className="msg err">{error}</div>}
      {rows && (
        <>
          <p className="p-count sub">{won(rows.length)}곳</p>
          <div className="tb-scroll">
            <table className="tb p-tb">
              <Cols w={[0, 170, 110, 90, 110, 130, 120, 84]} />
              <thead><tr><th>입점사</th><th>브랜드</th><th>상태</th><th>관리자</th><th>수수료율</th><th>정산 계좌</th><th>계약 시작</th><th></th></tr></thead>
              <tbody>
                {rows.length === 0 && <tr><td colSpan="8" className="sub">입점사가 없습니다.</td></tr>}
                {rows.map((s) => (
                  <tr key={s.sellerId} className={!adding && added === s.sellerId ? 'nsw-new' : undefined}>
                    <td>{s.sellerName}<br /><small>{s.sellerId}</small></td>
                    <td><BrandMarks brands={s.brands} /></td>
                    <td><State code={s.status}>{SELLER_STATUS[s.status]}</State></td>
                    <td>{s.userCount}명</td>
                    <td>{s.commissionRate == null ? '-' : s.commissionRate.toFixed(2) + '%'}</td>
                    <td>{s.accountState === 'UNVERIFIED' ? <b className="pp-warn">{ACCOUNT.UNVERIFIED}</b> : ACCOUNT[s.accountState]}</td>
                    <td>{s.contractStartDate}</td>
                    <td><Link className="btn sm" to={`/admin/sellers/${s.sellerId}`}>보기</Link></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}
      {adding && <SellerWizard list={state?.list} onDone={setAdded} onClose={() => navigate('/admin/sellers' + (params.size && !added ? '?' + params : ''), { replace: true })} />}
    </>
  )
}
