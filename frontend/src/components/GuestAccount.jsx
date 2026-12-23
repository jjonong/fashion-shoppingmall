import { useState } from 'react'

/**
 * 비회원 신청의 환불 계좌 한 줄 (취소·반품·교환 내역의 표 안). 신청이 끝나기 전까지 넣거나 바꿀 수 있음
 * @param row accountReason(계좌로 환불하는 이유)·refundAccount(끝 4자리만)
 * @param onSave 입력한 계좌를 받아 저장, 되면 true
 */
export default function GuestAccount({ row, banks, busy, onSave }) {
  const [open, setOpen] = useState(false)
  const [acc, setAcc] = useState({ bankCode: '', accountNo: '', holder: '' })
  const a = row.refundAccount
  return (
    <tr><th>환불 계좌</th><td>
      {a ? <>{a.bankName} {a.accountNo} · {a.holder}</> : <b className="cl-warn">입력해 주세요</b>} <small className="sub">{row.accountReason}</small>
      {!open && <button type="button" className="btn sm cl-chg" onClick={() => setOpen(true)}>{a ? '변경' : '계좌 입력'}</button>}
      {open && (
        <div className="cl-acc cl-gacc">
          <select value={acc.bankCode} onChange={(e) => setAcc({ ...acc, bankCode: e.target.value })} aria-label="은행">
            <option value="">은행</option>
            {banks.map((b) => <option key={b.code} value={b.code}>{b.name}</option>)}
          </select>
          <input className="in" value={acc.accountNo} inputMode="numeric" maxLength={20} onChange={(e) => setAcc({ ...acc, accountNo: e.target.value.replace(/[^\d-]/g, '') })} placeholder="계좌번호 (숫자만)" aria-label="계좌번호" />
          <input className="in" value={acc.holder} maxLength={50} onChange={(e) => setAcc({ ...acc, holder: e.target.value })} placeholder="예금주" aria-label="예금주" />
          <div className="gst-row">
            <button type="button" className="btn sm blk" disabled={busy} onClick={async () => { if (await onSave(acc)) { setOpen(false); setAcc({ bankCode: '', accountNo: '', holder: '' }) } }}>저장</button>
            <button type="button" className="btn sm" onClick={() => setOpen(false)}>닫기</button>
          </div>
        </div>
      )}
    </td></tr>
  )
}
