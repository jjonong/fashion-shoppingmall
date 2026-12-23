import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { usePartner } from './PartnerApp.jsx'

const month = (ym) => `${ym.slice(0, 4)}년 ${Number(ym.slice(4))}월`
const at = (s) => s.slice(0, 16).replace('T', ' ')
const minus = (n) => (n > 0 ? '−' + won(n) : won(Math.abs(n)))

/** 정산 (시안 partner-settlement.html): 달마다 정산서 한 장, 대표 관리자가 확정. 위쪽 브랜드 고르기는 상세 줄만 거름 */
export default function PartnerSettlement() {
  const { brand, user, demo } = usePartner()
  const [params, setParams] = useSearchParams()
  const ym = params.get('ym') || ''
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)

  const load = useCallback(() => api('/partner/settlements' + (ym ? `?ym=${ym}` : '')).then(setData).catch((e) => setError(e.message)), [ym])
  useEffect(() => { load() }, [load])

  const act = async (path) => {
    setNotice(null)
    setError(null)
    try {
      setNotice((await api(`/partner/settlements/${data.sheet.ym}${path}`, { method: 'POST' })).message)
    } catch (e) {
      setError(e.message)
    }
    await load()
  }

  const s = data?.sheet
  return (
    <>
      <h1 className="pt">정산</h1>
      {notice && <div className="msg" role="status">{notice}</div>}
      {error && <div className="msg err" role="alert">{error}</div>}
      {data && !data.settled && <section className="box"><p>자체 브랜드는 판매 대금이 처음부터 플랫폼 매출이라 정산하지 않습니다.</p></section>}
      {s && (
        <>
          <div className="auth-tabs l ps-tabs">
            {data.months.map((m) => (
              <button key={m.ym} type="button" className={'at' + (m.ym === s.ym ? ' on' : '')} aria-pressed={m.ym === s.ym} onClick={() => { setNotice(null); setParams({ ym: m.ym }) }}>{month(m.ym)} <small>{m.statusName}</small></button>
            ))}
          </div>
          <div className="kpis ps-kpis">
            <div className="kpi"><span>상품 금액</span><b>{won(s.productAmount)}</b></div>
            <div className="kpi"><span>브랜드 부담 할인</span><b>{minus(s.brandBurdenAmount)}</b></div>
            <div className="kpi"><span>수수료</span><b>{minus(s.commissionAmount)}</b></div>
            <div className="kpi"><span>수수료 부가세</span><b>{minus(s.commissionVatAmount)}</b></div>
            <div className="kpi"><span>배송비</span><b>{won(s.shippingFee)}</b></div>
            <div className="kpi"><span>조정</span><b>{won(s.adjustAmount)}</b></div>
            <div className="kpi tot"><span>{s.status === 'OPEN' ? '예상 정산 금액' : '정산 금액'}</span><b>{won(s.settleAmount)}원</b></div>
          </div>
          <section className="box">
            <table className="tb kv">
              <tbody>
                <tr><th>상태</th><td>
                  <span className={'st st-' + s.status}>{s.statusName}</span>
                  {s.confirmedAt && ` · 확정 ${at(s.confirmedAt)}`}{s.payoutAt && ` · 지급 ${at(s.payoutAt)}`}
                  {s.holdReason && <p className="p-warn">보류 사유: {s.holdReason}. 해결되면 운영자가 보류를 풉니다.</p>}
                  {s.status === 'OPEN' && <p className="sub">지금까지 구매 확정된 금액입니다. 다음 달 1일에 집계해 정산서를 만듭니다.</p>}
                  {s.status === 'CALCULATED' && <div className="p-acts"><button type="button" className="btn sm blk" onClick={() => act('/confirm')}>정산 확정</button><small className="sub">금액을 확인한 뒤 눌러 주세요. 확정하면 되돌릴 수 없습니다.</small></div>}
                  {s.settleAmount < 0 && <p className="p-warn">환불이 판매보다 많아 지급하지 않고 다음 정산에서 뺍니다.</p>}
                  {demo && s.status === 'CONFIRMED' && s.settleAmount > 0 && <div className="p-acts"><button type="button" className="btn sm" onClick={() => act('/demo-pay')}>지급 처리</button><small className="sub">연습용: 운영자의 정산금 이체 대신</small></div>}
                </td></tr>
                <tr><th>지급 예정일</th><td>{s.payDueDate}</td></tr>
                {s.payoutAccount && <tr><th>지급 계좌</th><td>{s.payoutAccount}</td></tr>}
                <tr><th>세금계산서</th><td>{s.taxInvoiceNo ?? '아직 발행하지 않음 (확정 후 수수료 + 부가세로 발행)'}</td></tr>
              </tbody>
            </table>
          </section>
          <Lines lines={brand ? s.lines.filter((l) => l.brandId === brand) : s.lines}
            brandName={brand && user.brands.find((b) => b.brandId === brand)?.brandNameEn} />
        </>
      )}
      {data && (
        <div className="two-col eq">
          {data.settled && (
            <section className="box">
              <h3>정산 계좌</h3>
              {data.account ? (
                <table className="tb kv"><tbody>
                  <tr><th>계좌</th><td>{data.account.bankName} {data.account.accountNo} · {data.account.holder}</td></tr>
                  <tr><th>예금주 확인</th><td>{data.account.verifiedAt ? data.account.verifiedAt.slice(0, 10) : <span className="p-warn">확인 전</span>}</td></tr>
                </tbody></table>
              ) : <p>등록된 정산 계좌가 없습니다.</p>}
              <p className="sub">예금주 확인 전이면 정산을 보류합니다. 계좌를 바꾸려면 운영자에게 요청해 주세요.</p>
            </section>
          )}
          <section className="box">
            <h3>수수료율</h3>
            <table className="tb">
              <thead><tr><th>적용 시작일</th><th>수수료율</th><th>사유</th></tr></thead>
              <tbody>{data.commissions.map((c) => <tr key={c.appliedFrom}><td>{c.appliedFrom}</td><td>{c.commissionRate.toFixed(2)}%</td><td className="ps-l">{c.reason}</td></tr>)}</tbody>
            </table>
            <p className="sub">주문한 날의 수수료율이 적용됩니다(부가세 별도).</p>
          </section>
        </div>
      )}
    </>
  )
}

function Lines({ lines, brandName }) {
  return (
    <section className="box">
      <h3>정산 상세 <small>{won(lines.length)}줄{brandName && ` · ${brandName}만`}</small></h3>
      <div className="tb-scroll">
        <table className="tb ps-tb">
          <thead><tr><th>#</th><th>유형</th><th>브랜드</th><th>주문 · 상품</th><th className="r">상품 금액</th><th className="r">브랜드 부담</th><th>수수료율</th><th className="r">수수료</th><th className="r">부가세</th><th className="r">배송비</th><th className="r">정산 금액</th></tr></thead>
          <tbody>
            {lines.length === 0 && <tr><td colSpan={11}>정산할 내역이 없습니다.</td></tr>}
            {lines.map((l) => (
              <tr key={l.no}>
                <td>{l.no}</td><td>{l.typeName}</td><td>{l.brandNameEn}</td>
                <td className="ps-l">{l.target}{l.productName && <><br /><small>{l.productName} × {l.quantity}</small></>}{l.reason && <><br /><small>{l.reason}</small></>}</td>
                <td className="r">{won(l.productAmount)}</td><td className="r">{minus(l.brandBurdenAmount)}</td>
                <td>{l.commissionRate == null ? '-' : l.commissionRate.toFixed(2) + '%'}</td>
                <td className="r">{minus(l.commissionAmount)}</td><td className="r">{minus(l.commissionVatAmount)}</td>
                <td className="r">{won(l.shippingFee)}</td><td className="r"><b>{won(l.settleAmount)}</b></td>
              </tr>
            ))}
            {lines.length > 0 && <tr className="sum"><td colSpan={10}>합계</td><td className="r">{won(lines.reduce((a, l) => a + l.settleAmount, 0))}</td></tr>}
          </tbody>
        </table>
      </div>
    </section>
  )
}
