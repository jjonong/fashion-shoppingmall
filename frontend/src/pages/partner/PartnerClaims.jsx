import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { ClaimTable } from './ClaimDesk.jsx'
import { useBrandQuery, usePartner } from './PartnerApp.jsx'

const TYPES = [['', '전체'], ['RETURN', '반품'], ['EXCHANGE', '교환']]
const STATUSES = [['TODO', '처리 대기'], ['REQUESTED', '신청'], ['COLLECTING', '회수중'], ['COLLECTED', '검수'], ['RESHIPPING', '재배송중'], ['CLOSED', '처리 완료'], ['ALL', '전체']]

/**
 * 반품·교환 처리 (시안 partner-claims.html): 승인 → 입고 확인 → 검수 → 반품은 환불, 교환은 재배송.
 * 한 줄 = 신청 1건, 줄을 열면 그 단계에서 할 일과 처리 이력.
 */
export default function PartnerClaims() {
  const q = useBrandQuery()
  const { demo } = usePartner()
  const [params, setParams] = useSearchParams()
  const type = params.get('type') || ''
  const status = params.get('status') || 'TODO'
  const page = Number(params.get('page')) || 1
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)

  const load = useCallback(() => api(q('/partner/claims', { type, status, page })).then(setData).catch((e) => setError(e.message)), [q, type, status, page])
  useEffect(() => { load() }, [load])

  const go = (next) => {
    const p = new URLSearchParams()
    Object.entries({ type, status, ...next }).forEach(([k, v]) => { if (v && !(k === 'status' && v === 'TODO')) p.set(k, v) })
    setNotice(null)
    setError(null)
    setParams(p)
  }

  /** 처리 요청 → 서버 문장(없으면 done) → 목록 다시 */
  const act = async (fn, done) => {
    setNotice(null)
    setError(null)
    try {
      const r = await fn()
      setNotice(r?.message ?? done)
    } catch (e) {
      setError(e.message)
    }
    await load()
  }

  return (
    <>
      <h1 className="pt">취소 · 반품 · 교환</h1>
      <div className="flt">
        <div className="chips">
          <Link className="chip" to="/partner/cancels">취소 신청</Link>
          {TYPES.map(([v, label]) => <button key={v} type="button" className={'chip' + (type === v ? ' on' : '')} onClick={() => go({ type: v })}>{v ? label : '반품 · 교환'}</button>)}
        </div>
        <div className="chips">
          {STATUSES.map(([v, label]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v })}>{label}</button>)}
        </div>
      </div>
      {notice && <div className="msg" role="status">{notice}</div>}
      {error && <div className="msg err" role="alert">{error}</div>}
      {data && (
        <>
          <p className="sub p-count">{won(data.total)}건</p>
          <ClaimTable claims={data.claims} carriers={data.carriers} act={act} demo={demo} base="/partner" empty={status === 'TODO' ? '처리 대기 중인 반품·교환 신청이 없습니다.' : '조건에 맞는 신청이 없습니다.'} />
          {data.totalPages > 1 && (
            <div className="pager">
              {Array.from({ length: data.totalPages }, (_, i) => i + 1).map((n) => (
                <button key={n} type="button" className={n === data.page ? 'on' : ''} onClick={() => go({ page: n > 1 ? String(n) : '' })}>{n}</button>
              ))}
            </div>
          )}
        </>
      )}
    </>
  )
}
