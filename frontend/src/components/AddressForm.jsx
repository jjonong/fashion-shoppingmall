import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { findAddress } from '../postcode.js'
import '../styles/address.css'

/**
 * 주문 배송지 변경 칸 (주문 상세·운영자 주문 상세가 같이 씀).
 * @param now      지금 배송지 (운영자가 가림을 풀지 않았으면 빈 값)
 * @param saved    로그인 회원: 저장된 배송지에서 선택
 * @param admin    운영자: 이름을 미입력 시 그대로, 변경 사유 필수
 * @param onSubmit 보낼 값 → 성공 여부와 상관없이 부른 쪽이 문장을 보여 줌
 */
export default function AddressForm({ now, saved = false, admin = false, busy, onSubmit, onClose }) {
  const [list, setList] = useState([])
  const [pick, setPick] = useState(null) // 저장된 배송지 번호, null이면 직접 입력
  const [f, setF] = useState({ recipientName: now.recipientName || '', phone: '', zipcode: now.zipcode || '', address1: now.address1 || '', address2: now.address2 || '' })
  const [request, setRequest] = useState(now.deliveryRequest || '')
  const [reason, setReason] = useState('')
  const [error, setError] = useState(null)

  useEffect(() => {
    if (!saved) return undefined
    let alive = true
    api('/my/orders/addresses').then((r) => alive && setList(r)).catch(() => {}) // 못 받으면 직접 입력만
    return () => { alive = false }
  }, [saved])

  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const search = async () => {
    try {
      const r = await findAddress()
      if (r) setF((x) => ({ ...x, ...r, address2: '' }))
    } catch (e) {
      setError(e.message)
    }
  }
  const chosen = list.find((a) => a.addressNo === pick)
  const ready = (chosen || (f.zipcode && f.address1 && (admin || f.recipientName.trim()))) && (!admin || reason.trim())
  const submit = (e) => {
    e.preventDefault()
    onSubmit({ ...(chosen ? { addressNo: pick } : f), deliveryRequest: request, ...(admin && { reason }) })
  }
  return (
    <form className="adr-chg" onSubmit={submit}>
      <p className="sub">송장이 입력되기 전까지 변경할 수 있습니다. 배송비가 달라지는 제주 · 도서산간으로는(또는 그 반대로는) 변경할 수 없습니다.</p>
      {list.length > 0 && (
        <div className="chips">
          {list.map((a) => <button type="button" key={a.addressNo} className={'chip' + (pick === a.addressNo ? ' on' : '')} aria-pressed={pick === a.addressNo} onClick={() => setPick(a.addressNo)}>{a.addressName || a.recipientName}</button>)}
          <button type="button" className={'chip' + (pick === null ? ' on' : '')} aria-pressed={pick === null} onClick={() => setPick(null)}>직접 입력</button>
        </div>
      )}
      {chosen ? <p className="adr-pick">{chosen.recipientName}{chosen.phone && ' · ' + chosen.phone}<br />({chosen.zipcode}) {chosen.address1} {chosen.address2}</p> : (
        <>
          <input className="in" value={f.recipientName} maxLength={50} onChange={set('recipientName')} placeholder={admin ? '받는 분 이름 (미입력 시 그대로)' : '받는 분 이름'} aria-label="받는 분 이름" />
          <input className="in" value={f.phone} maxLength={13} inputMode="numeric" onChange={set('phone')} placeholder={now.phone ? `휴대폰 번호 (미입력 시 ${now.phone} 그대로)` : '휴대폰 번호 (미입력 시 그대로)'} aria-label="받는 분 휴대폰 번호" />
          <div className="adr-chg-z"><input className="in" value={f.zipcode} readOnly placeholder="우편번호" aria-label="우편번호" onClick={search} /><button type="button" className="btn sm" onClick={search}>주소 찾기</button></div>
          <input className="in" value={f.address1} readOnly placeholder="주소 찾기로 입력" aria-label="기본 주소" onClick={search} />
          <input className="in" value={f.address2} maxLength={200} onChange={set('address2')} placeholder="상세 주소 (동·호수)" aria-label="상세 주소" />
        </>
      )}
      <input className="in" value={request} maxLength={100} onChange={(e) => setRequest(e.target.value)} placeholder="배송 요청사항 (선택)" aria-label="배송 요청사항" />
      {admin && <input className="in" value={reason} maxLength={150} onChange={(e) => setReason(e.target.value)} placeholder="변경 사유 (필수)" aria-label="변경 사유" />}
      {error && <p className="adr-err" role="alert">{error}</p>}
      <div className="adr-chg-b">
        <button type="submit" className="btn sm blk" disabled={busy || !ready}>배송지 변경</button>
        <button type="button" className="btn sm" onClick={onClose}>닫기</button>
      </div>
    </form>
  )
}
