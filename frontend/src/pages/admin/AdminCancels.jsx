import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at } from './AdminApp.jsx'
import { Tabs } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'
import Cols from '../../components/Cols.jsx'

/** 취소 신청: 브랜드가 처리하지 않은 신청을 운영자가 대신 승인·거부 */
export default function AdminCancels() {
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || 'REQUESTED'
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)
  const load = useCallback(() => api('/admin/cancels?status=' + status).then(setData).catch((e) => setMsg({ err: true, text: e.message })), [status])
  useEffect(() => { load() }, [load])
  const act = async (fn) => {
    setMsg(null)
    try { setMsg({ text: (await fn()).message }) } catch (e) { setMsg({ err: true, text: e.message }) }
    await load()
  }
  const go = (v) => { setMsg(null); setParams(v === 'REQUESTED' ? {} : { status: v }) }
  return (
    <>
      <h1 className="pt">취소 관리 <Info>브랜드가 우선 처리하며, 처리가 지연되면 운영자가 대신 처리할 수 있습니다. 승인은 송장 등록 전까지만 가능합니다.</Info></h1>
      <Tabs label="취소 신청 상태" value={status} onChange={go} items={[['REQUESTED', '승인 대기'], ['ALL', '전체 신청']]} />
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {data && <><p className="p-count sub">{won(data.requests.length)}건{status === 'ALL' && ' (최근 100건까지)'}</p><CancelTable requests={data.requests} act={act} link /></>}
    </>
  )
}

/** @param link 주문 번호를 주문 상세로 잇기 */
export function CancelTable({ requests, act, link }) {
  return (
    <div className="tb-scroll">
      <table className="tb p-tb">
        <Cols w={[162, 0, 190, 130, 272]} />
        <thead><tr><th>신청</th><th>상품</th><th>사유</th><th>상태</th><th>처리</th></tr></thead>
        <tbody>
          {requests.length === 0 && <tr><td colSpan="5" className="sub">취소 신청이 없습니다.</td></tr>}
          {requests.map((c) => (
            <tr key={c.orderNo + '-' + c.cancelRequestNo}>
              <td>{link ? <Link className="lnk" to={'/admin/orders/' + c.orderNo}>{c.orderNo}-{c.cancelRequestNo}</Link> : c.cancelRequestNo + '번'}<br /><small>{at(c.createdAt)} · {c.requesterName}</small></td>
              <td className="ad-l">
                <b className="p-bn">{c.brandNameEn}</b>
                {c.items.map((i) => <div key={i.itemNo} className="p-item">{i.productName} ({i.option}) × {i.quantity} <small>· {i.itemStatusName}</small></div>)}
                <small>상품 금액 {won(c.amount)}원</small>
              </td>
              <td className="ad-l">{c.reasonName}{c.reason && <><br /><small>{c.reason}</small></>}</td>
              <td>
                {c.statusName}
                {c.status === 'REQUESTED' && waited(c.createdAt) > 0 && <><br /><b className="pp-warn">{waited(c.createdAt)}일째 대기</b></>}
                {c.closedAt && <><br /><small>{at(c.closedAt)}</small></>}
                {c.rejectReason && <><br /><small>{c.rejectReason}</small></>}
              </td>
              <td className="ad-l ad-do">{c.status === 'REQUESTED' ? <Decide c={c} act={act} /> : '-'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

const waited = (s) => Math.floor((Date.now() - new Date(s).getTime()) / 86400000)

function Decide({ c, act }) {
  const [reason, setReason] = useState('')
  const send = (action) => act(() => api(`/admin/cancels/${c.orderNo}/${c.cancelRequestNo}/${action}`, { method: 'POST', body: { reason } }))
  return (
    <>
      <input className="in sm ad-pw" value={reason} maxLength={150} onChange={(e) => setReason(e.target.value)} placeholder="사유 (필수, 고객에게 공개)" aria-label={`취소 신청 ${c.cancelRequestNo}번 사유`} />
      <div className="p-acts">
        <button type="button" className="btn sm blk" disabled={!reason.trim()} onClick={() => send('approve')}>승인 (환불)</button>
        <button type="button" className="btn sm" disabled={!reason.trim()} onClick={() => send('reject')}>거부</button>
      </div>
    </>
  )
}
