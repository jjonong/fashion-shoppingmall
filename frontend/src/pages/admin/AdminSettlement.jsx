import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, useAdmin } from './AdminApp.jsx'
import { month, SHEET_STATUS } from './AdminSettlements.jsx'

const minus = (n) => (n > 0 ? '−' + won(n) : won(Math.abs(n)))
const EMPTY = { reason: '', amount: '', sign: '-', brandId: '', taxInvoiceNo: '' }

/** 정산서 한 장: 지급·보류·조정·세금계산서 */
export default function AdminSettlement() {
  const { sellerId, ym } = useParams()
  const { user } = useAdmin()
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)
  const [open, setOpen] = useState(null)
  const [f, setF] = useState(EMPTY)
  const [accountNo, setAccountNo] = useState(undefined)
  const [busy, setBusy] = useState(false)
  const base = `/admin/settlements/${sellerId}/${ym}`

  const load = useCallback(() => api(base).then(setData).catch((e) => setMsg({ err: true, text: e.message })), [base])
  useEffect(() => { setData(null); setAccountNo(undefined); setOpen(null); setMsg(null); load() }, [load])

  if (!data) return <><h1 className="pt">정산</h1>{msg && <div className="msg err">{msg.text}</div>}<Link className="lnk" to="/admin/settlements">정산 목록</Link></>

  const s = data.data.sheet
  const account = data.data.account
  const send = async (path, body) => {
    setBusy(true)
    setMsg(null)
    try {
      const r = await api(path, { method: 'POST', body: body ?? {} })
      if (path.endsWith('/view')) setAccountNo(r.accountNo)
      else { setOpen(null); setMsg({ text: r.message }); await load() }
    } catch (e) {
      setMsg({ err: true, text: e.message })
    } finally {
      setBusy(false)
    }
  }
  const start = (kind) => { setOpen(kind); setMsg(null); setF({ ...EMPTY, brandId: data.brands[0]?.brandId ?? '', taxInvoiceNo: s.taxInvoiceNo ?? '' }) }
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const amount = Number(f.amount.replace(/\D/g, '')) * (f.sign === '-' ? -1 : 1)
  const editable = s.status === 'CALCULATED' || s.status === 'HELD'
  const FORMS = {
    pay: ['지급 완료 처리', `은행에서 ${won(s.settleAmount)}원을 이체한 뒤 눌러 주세요.\n되돌릴 수 없습니다.`, true, () => send(base + '/pay', { amount: s.settleAmount })],
    hold: ['보류', '보류 기간에는 정산금을 지급할 수 없습니다.\n보류 사유는 브랜드에도 공개됩니다.\n이미 확정된 정산은 보류 해제 후 다시 확정해야 합니다.', f.reason.trim(), () => send(base + '/hold', { reason: f.reason })],
    release: ['보류 해제', '브랜드 대표 관리자가 정산을 확정하면 지급할 수 있습니다.\n계약이 종료된 입점사는 바로 지급 대기 상태로 전환됩니다.', true, () => send(base + '/release')],
    adjust: ['조정', '조정 금액은 정산금에 가산 또는 차감됩니다.\n조정 사유는 브랜드에도 공개됩니다.', amount !== 0 && f.reason.trim(), () => send(base + '/adjust', { brandId: f.brandId, amount, reason: f.reason })],
    tax: ['세금계산서 승인번호', `수수료 ${won(s.commissionAmount)}원 + 부가세 ${won(s.commissionVatAmount)}원으로 발행한 세금계산서의 국세청 승인번호입니다.`, f.taxInvoiceNo.trim(), () => send(base + '/tax-invoice', { taxInvoiceNo: f.taxInvoiceNo })],
  }
  const button = (kind, label, black) => <button type="button" className={'btn sm' + (black ? ' blk' : '')} onClick={() => start(kind)}>{label}</button>

  return (
    <>
      <h1 className="pt">{data.seller.sellerName} <small className="sub">{month(s.ym)} 정산</small></h1>
      <p><Link className="lnk" to="/admin/settlements">정산 목록</Link></p>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')}>{msg.text}</div>}
      <div className="p-acts ad-bar">
        {s.status === 'CONFIRMED' && s.settleAmount > 0 && button('pay', '지급 완료 처리', true)}
        {s.status === 'HELD' && button('release', '보류 해제', true)}
        {editable && button('adjust', '조정')}
        {(s.status === 'CALCULATED' || s.status === 'CONFIRMED') && button('hold', '보류')}
        {(s.status === 'CONFIRMED' || s.status === 'PAID') && button('tax', s.taxInvoiceNo ? '승인번호 수정' : '세금계산서 승인번호')}
      </div>
      {open && (
        <form className="box ad-new ad-form" onSubmit={(e) => { e.preventDefault(); FORMS[open][3]() }}>
          <h3>{FORMS[open][0]}</h3>
          <p className="sub">{FORMS[open][1]}</p>
          {open === 'adjust' && (
            <>
              <select className="p-brand" value={f.brandId} onChange={set('brandId')} aria-label="브랜드">{data.brands.map((b) => <option key={b.brandId} value={b.brandId}>{b.brandNameEn}</option>)}</select>
              <div className="ad-amt">
                <select className="p-brand" value={f.sign} onChange={set('sign')} aria-label="더하기 빼기"><option value="-">빼기</option><option value="+">더하기</option></select>
                <input className="in" inputMode="numeric" value={f.amount && won(Number(f.amount.replace(/\D/g, '')))} onChange={(e) => setF({ ...f, amount: e.target.value.replace(/\D/g, '').slice(0, 9) })} placeholder="금액 (원)" aria-label="금액" />
              </div>
              {amount !== 0 && <p className="sub">조정 뒤 정산 금액 {won(s.settleAmount + amount)}원</p>}
            </>
          )}
          {(open === 'hold' || open === 'adjust') && <input className="in" value={f.reason} maxLength={200} onChange={set('reason')} placeholder="사유 (필수)" aria-label="사유" />}
          {open === 'tax' && <input className="in" value={f.taxInvoiceNo} maxLength={26} onChange={set('taxInvoiceNo')} placeholder="20261210-41000012-00000101" aria-label="승인번호" />}
          <div className="p-acts">
            <button type="submit" className="btn sm blk" disabled={busy || !FORMS[open][2]}>{open === 'tax' ? '저장' : FORMS[open][0]}</button>
            <button type="button" className="btn sm" onClick={() => setOpen(null)}>닫기</button>
          </div>
        </form>
      )}
      <div className="kpis ad-sum">
        {[['상품 금액', won(s.productAmount)], ['브랜드 부담 할인', minus(s.brandBurdenAmount)], ['수수료 + 부가세', minus(s.commissionAmount + s.commissionVatAmount)], ['배송비', won(s.shippingFee)], ['조정', won(s.adjustAmount)], ['정산 금액', won(s.settleAmount)]].map(([l, v]) => <div key={l} className="kpi"><span>{l}</span><b>{v}</b></div>)}
      </div>
      <section className="box">
        <table className="tb kv"><tbody>
          <tr><th>상태</th><td>{SHEET_STATUS[s.status]}{s.confirmedAt && ` · 확정 ${at(s.confirmedAt)}`}{s.payoutAt && ` · 지급 ${at(s.payoutAt)}`}{s.holdReason && <p className="p-warn">보류 사유: {s.holdReason}</p>}{s.settleAmount < 0 && <p className="p-warn">0원보다 적어 지급하지 않고 다음 정산에서 뺍니다.</p>}</td></tr>
          <tr><th>지급 예정일</th><td>{s.payDueDate}</td></tr>
          <tr><th>{s.payoutAccount ? '지급한 계좌' : '정산 계좌'}</th><td>
            {s.payoutAccount || (account ? `${account.bankName} ${accountNo || account.accountNo} · ${account.holder}` : '등록된 계좌가 없습니다.')}
            {!s.payoutAccount && account && (
              <>
                <p className="sub">{account.verifiedAt ? `예금주 확인 ${at(account.verifiedAt)}` : <b className="pp-warn">예금주 확인 전</b>} · 사업자 {data.seller.sellerName} (대표 {data.seller.ceoName})</p>
                {accountNo === null && <p className="p-warn">예시 데이터라 계좌번호를 확인할 수 없습니다.</p>}
                <div className="p-acts">
                  {accountNo === undefined && <button type="button" className="btn sm" disabled={busy} onClick={() => send(`/admin/settlements/${sellerId}/account/view`)}>계좌번호 보기</button>}
                  {!account.verifiedAt && <button type="button" className="btn sm" disabled={busy} onClick={() => send(`/admin/settlements/${sellerId}/account/verify`)}>예금주 확인 완료</button>}
                </div>
                {!account.verifiedAt && <p className="sub">통장 사본의 예금주와 사업자 정보가 일치하는지 확인해 주세요.</p>}
              </>
            )}
          </td></tr>
          <tr><th>세금계산서</th><td>{s.taxInvoiceNo || '-'}</td></tr>
          <tr><th>입점사</th><td>{user.permissions.includes('SELLER_MANAGE') ? <Link className="lnk" to={`/admin/sellers/${sellerId}`}>{data.seller.sellerName}</Link> : data.seller.sellerName}</td></tr>
          <tr><th>마지막 처리</th><td>{at(data.updatedAt)} · {data.updatedBy}</td></tr>
        </tbody></table>
      </section>
      <section className="box">
        <h3>정산 상세 <small>{won(s.lines.length)}줄</small></h3>
        <div className="tb-scroll"><table className="tb ps-tb">
          <thead><tr><th>#</th><th>유형</th><th>브랜드</th><th>주문 · 상품</th><th className="r">상품 금액</th><th className="r">브랜드 부담</th><th>수수료율</th><th className="r">수수료</th><th className="r">부가세</th><th className="r">배송비</th><th className="r">조정</th><th className="r">정산 금액</th></tr></thead>
          <tbody>
            {s.lines.map((l) => (
              <tr key={l.no}>
                <td>{l.no}</td><td>{l.typeName}</td><td>{l.brandNameEn}</td>
                <td className="ad-l">{l.target}{l.productName && <><br /><small>{l.productName} × {l.quantity}</small></>}{l.reason && <><br /><small>{l.reason}</small></>}</td>
                <td className="r">{won(l.productAmount)}</td><td className="r">{minus(l.brandBurdenAmount)}</td>
                <td>{l.commissionRate == null ? '-' : l.commissionRate.toFixed(2) + '%'}</td>
                <td className="r">{minus(l.commissionAmount)}</td><td className="r">{minus(l.commissionVatAmount)}</td>
                <td className="r">{won(l.shippingFee)}</td><td className="r">{won(l.adjustAmount)}</td><td className="r"><b>{won(l.settleAmount)}</b></td>
              </tr>
            ))}
          </tbody>
        </table></div>
      </section>
    </>
  )
}
