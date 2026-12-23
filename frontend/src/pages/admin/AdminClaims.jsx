import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { ClaimTable } from '../partner/ClaimDesk.jsx'
import { Pager, useAdmin } from './AdminApp.jsx'

const TYPES = [['', '반품 · 교환'], ['RETURN', '반품'], ['EXCHANGE', '교환']]
const STATUSES = [['', '처리할 일'], ['REQUESTED', '신청'], ['COLLECTING', '회수중'], ['COLLECTED', '검수'], ['RESHIPPING', '재배송중'], ['CLOSED', '끝난 신청'], ['ALL', '전체']]

/** 반품·교환: 퇴점한 브랜드의 신청이나 브랜드가 처리하지 않은 신청을 운영자가 대신 처리 (화면과 규칙은 브랜드 관리자 센터와 같음) */
export default function AdminClaims() {
  const { user, info } = useAdmin()
  const [params, setParams] = useSearchParams()
  const type = params.get('type') || ''
  const status = params.get('status') || ''
  const closed = params.get('closed') || ''
  const page = params.get('page') || '1'
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)

  const load = useCallback(() => api('/admin/claims?' + new URLSearchParams({ type, status: status || 'TODO', closed: closed || 'false', page })).then(setData)
    .catch((e) => setMsg({ err: true, text: e.message })), [type, status, closed, page])
  useEffect(() => { load() }, [load])
  const go = (n) => { setMsg(null); setParams(Object.fromEntries(Object.entries({ type, status, closed, ...n }).filter(([, v]) => v))) }
  const act = async (fn) => {
    setMsg(null)
    try { setMsg({ text: (await fn()).message }) } catch (e) { setMsg({ err: true, text: e.message }) }
    await load()
  }
  return (
    <>
      <h1 className="pt">취소 · 반품 · 교환</h1>
      <div className="flt">
        <div className="chips">
          <Link className="chip" to="/admin/cancels">취소 신청</Link>
          {TYPES.map(([v, l]) => <button key={v} type="button" className={'chip' + (type === v ? ' on' : '')} onClick={() => go({ type: v })}>{l}</button>)}
        </div>
        <div className="chips">{STATUSES.map(([v, l]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v })}>{l}</button>)}</div>
        <div className="chips"><button type="button" className={'chip' + (closed ? ' on' : '')} aria-pressed={!!closed} onClick={() => go({ closed: closed ? '' : 'true' })}>퇴점한 브랜드만</button></div>
      </div>
      <p className="sub">퇴점한 브랜드는 처리할 브랜드 관리자가 없어 여기서 끝까지 처리합니다. 운영 중인 브랜드는 브랜드가 먼저 처리합니다.</p>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {data && (
        <>
          <p className="p-count sub">{won(data.total)}건</p>
          <ClaimTable claims={data.claims} carriers={data.carriers} act={act} demo={info.demo} base="/admin" admin={{ unmask: user.permissions.includes('PERSONAL_UNMASK') }} empty="조건에 맞는 신청이 없습니다." />
          <Pager page={data.page} pages={data.totalPages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
