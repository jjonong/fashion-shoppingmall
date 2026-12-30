import { Fragment, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import GuestLayout from '../components/GuestLayout.jsx'
import MyLayout from '../components/MyLayout.jsx'
import { orderPaths } from '../orderPaths.js'

// 결제 후 주문 취소 (/mypage/cancels/new?order=&items=1,2): 주문의 상품을 브랜드별로 보여 주고 줄마다 고르고 수량·사유를 정하면
// 서버가 예상 환불(쿠폰·포인트·배송비)을 다시 계산. items가 없으면 취소할 수 있는 상품 전체를 처음부터 고름.
// 브랜드마다 취소 신청 1건: 주문 접수 상품만인 브랜드는 바로 취소·환불, 상품 준비중이 섞인 브랜드는 취소 신청(브랜드 확인).
const day = (s) => (s ? s.slice(0, 10) : '')

/** @param guest 비회원 주문 (/guest/cancels/new) */
export default function CancelNew({ guest = false }) {
  const Wrap = guest ? GuestLayout : MyLayout
  const paths = orderPaths(guest)
  const { member, setCredits } = useApp()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  const orderNo = params.get('order')
  const items = params.get('items') ?? params.get('item') ?? ''
  const [v, setV] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const [picks, setPicks] = useState({}) // 주문 상세 번호 → 수량 (고른 줄만)
  const [reasonType, setReasonType] = useState('CHANGE_MIND')
  const [reason, setReason] = useState('')
  const [newAccount, setNewAccount] = useState(false)
  const [acc, setAcc] = useState({ bankCode: '', accountNo: '', holder: '' })
  const [est, setEst] = useState(null)
  const [estError, setEstError] = useState(null)
  useTitle('주문 취소')

  useEffect(() => {
    if (member === undefined) return
    if (!guest && member === null) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search), { replace: true })
      return
    }
    api(`/my/cancels/form?order=${encodeURIComponent(orderNo ?? '')}&items=${encodeURIComponent(items)}`)
      .then((r) => {
        setV(r.data)
        setCredits(r.photoCredits)
        setPicks(Object.fromEntries(r.data.lines.filter((l) => r.data.picked.includes(l.itemNo)).map((l) => [l.itemNo, l.cancellable])))
        setNewAccount(r.data.needsAccount && !r.data.refundAccount)
      })
      .catch((e) => (guest && e.status === 401 ? navigate('/login?tab=guest', { replace: true }) : setError(e.message)))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member, orderNo, items])

  const lines = Object.entries(picks).map(([no, q]) => ({ itemNo: Number(no), quantity: q }))
  const body = v && { orderNo: v.orderNo, lines, reasonType }

  // 고른 줄·사유가 바뀔 때마다 예상 환불을 다시 받음
  const key = JSON.stringify(body)
  useEffect(() => {
    if (!v) return
    if (lines.length === 0) {
      setEst(null)
      setEstError(null)
      return
    }
    let live = true
    api('/my/cancels/estimate', { method: 'POST', body })
      .then((r) => { if (live) { setEst(r); setEstError(null) } })
      .catch((e) => { if (live) { setEst(null); setEstError(e.message) } })
    return () => { live = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key])

  if (error) {
    return (
      <Wrap>
        <h1 className="pt">주문 취소</h1>
        <div className="msg err" role="alert">{error}</div>
        <div className="btns"><Link className="btn" to={orderNo ? paths.order(orderNo) : '/mypage/orders'}>주문 상세로</Link></div>
      </Wrap>
    )
  }
  if (!v) return <Wrap />

  const toggle = (l) => {
    const next = { ...picks }
    if (next[l.itemNo]) delete next[l.itemNo]
    else next[l.itemNo] = l.cancellable
    setPicks(next)
  }
  const pickable = v.lines.filter((l) => l.cancellable > 0)
  const allOf = (ls) => ls.length > 0 && ls.every((l) => picks[l.itemNo])
  const pickGroup = (ls) => {
    const next = { ...picks }
    if (allOf(ls)) ls.forEach((l) => delete next[l.itemNo])
    else ls.forEach((l) => { next[l.itemNo] = next[l.itemNo] ?? l.cancellable })
    setPicks(next)
  }
  const approval = est?.needsApproval
  const onlyApproval = approval && !est?.immediate
  const many = (est?.brands.length ?? 0) > 1

  const submit = async () => {
    if (busy) return
    setMsg(null)
    if (lines.length === 0) return setMsg('취소할 상품을 골라 주세요.')
    if (reasonType === 'ETC' && !reason.trim()) return setMsg('기타 사유를 적어 주세요.')
    const now = est.brands.filter((b) => !b.needsApproval).reduce((sum, b) => sum + b.refundAmount, 0)
    const ask = onlyApproval
      ? '취소를 신청할까요?\n상품 준비 중인 주문은 브랜드 확인 후 취소됩니다.'
      : `선택한 상품을 취소하시겠어요?\n${won(now)}원이 즉시 환불됩니다. 취소 후에는 주문을 복구할 수 없습니다.`
        + (approval ? '\n상품 준비 중인 경우 브랜드 확인 후 취소됩니다.' : '')
    if (!window.confirm(ask)) return
    setBusy(true)
    try {
      const r = await api('/my/cancels', {
        method: 'POST',
        body: { ...body, reason: reason.trim() || null, refundAccount: v.needsAccount && newAccount ? acc : null },
      })
      const doneNow = r.parts.filter((p) => p.completed)
      const refunded = doneNow.reduce((sum, p) => sum + p.refundAmount, 0)
      const points = doneNow.reduce((sum, p) => sum + p.pointRefund, 0)
      let text = doneNow.length > 0
        ? `주문을 취소했습니다. ${won(refunded)}원을 환불했습니다(${v.refundTo}).` + (points > 0 ? ` 포인트 ${won(points)}P를 돌려드렸습니다.` : '')
        : ''
      if (r.parts.some((p) => !p.completed)) text += (text ? ' ' : '') + '상품 준비 중인 상품은 취소 신청이 접수되었습니다. 브랜드 확인 후 환불됩니다.'
      if (r.failed) text += ' ' + r.failed + ' 주문 상세에서 다시 취소해 주세요.'
      navigate(paths.claims(v.orderNo), { replace: true, state: { message: text } })
    } catch (e) {
      setMsg(e.message)
      setBusy(false)
    }
  }

  return (
    <Wrap summary={v.summary}>
      <h1 className="pt">주문 취소 <small>{v.orderNo} · {day(v.orderedAt)} 주문</small></h1>
      {pickable.length > 1 && (
        <div className="od-cancel">
          <label className="cl-ck"><input type="checkbox" checked={allOf(pickable)} onChange={() => pickGroup(pickable)} /> 취소할 수 있는 상품 전체 선택</label>
          <span className="sub">취소는 브랜드별로 처리되며, 상품 준비 중인 경우 브랜드 확인 후 취소됩니다</span>
        </div>
      )}
      {v.brands.map((b) => {
        const ls = v.lines.filter((l) => l.brandId === b.brandId)
        const open = ls.filter((l) => l.cancellable > 0)
        return (
          <div className="bgrp" key={b.brandId}>
            <div className="bgrp-h">
              {open.length > 0 && <label className="cl-ck"><input type="checkbox" checked={allOf(open)} onChange={() => pickGroup(open)} aria-label={b.brandNameEn + ' 상품 전체 선택'} /></label>}
              <b>{b.brandNameEn}</b>
            </div>
            {ls.map((l) => (
              <div className={'row' + (l.cancellable > 0 ? '' : ' cl-off')} key={l.itemNo}>
                <label className="cl-ck">{l.cancellable > 0 && <input type="checkbox" checked={!!picks[l.itemNo]} onChange={() => toggle(l)} aria-label={l.productName + ' 선택'} />}</label>
                <Link to={'/products/' + l.productCode} className="thumb"><div className="im"><img src={l.imageUrl} alt={l.productName} loading="lazy" /></div></Link>
                <div className="row-tx"><div className="c-brand">{b.brandNameEn}</div><Link to={'/products/' + l.productCode}>{l.productName}</Link>
                  <div className="opt-tx">{l.option} · {l.quantity}개</div>
                </div>
                <div className="row-st">
                  <b>{l.statusText}</b>
                  {l.blockedText && <><br /><small>{l.blockedText}</small></>}
                  {picks[l.itemNo] && l.cancellable > 1 && (
                    <div className="cl-qty">
                      <select value={picks[l.itemNo]} onChange={(e) => setPicks({ ...picks, [l.itemNo]: Number(e.target.value) })} aria-label="취소 수량">
                        {Array.from({ length: l.cancellable }, (_, k) => k + 1).map((n) => <option key={n} value={n}>{n}개 취소</option>)}
                      </select>
                    </div>
                  )}
                </div>
                <div className="row-pr"><b>{won(l.unitPrice * l.quantity)}원</b></div>
              </div>
            ))}
          </div>
        )
      })}

      <div className="two-col">
        <div>
          <section className="box"><h3>취소 사유</h3>
            <div className="chips">
              {v.reasons.map((r) => (
                <button key={r.code} type="button" className={'chip' + (reasonType === r.code ? ' on' : '')} onClick={() => setReasonType(r.code)}>{r.name}</button>
              ))}
            </div>
            <textarea className="ta" rows="3" maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)}
              placeholder={reasonType === 'ETC' ? '사유를 적어 주세요 (필수)' : '자세한 사유 (선택, 200자까지)'} />
            <p className="fee">{reasonType === 'DELAY'
              ? '배송 지연 사유: 취소 후 남은 주문 금액이 무료 배송 기준에 미달해도 최초 배송비는 차감되지 않습니다.'
              : '단순 변심: 부분 취소 후 남은 주문 금액이 무료 배송 기준에 미달하면 최초 배송비가 환불액에서 차감됩니다.'}</p>
          </section>

          {v.needsAccount && (guest || !onlyApproval) && (
            <section className="box"><h3>환불 계좌 <small>{v.accountReason}</small></h3>
              {v.refundAccount && !newAccount ? (
                <table className="tb kv"><tbody><tr><th>환불 계좌</th><td>
                  {v.refundAccount.bankName} {v.refundAccount.accountNo} · {v.refundAccount.holder}
                  {v.refundAccount.verifiedOn && <small className="sub"> 예금주 확인 {v.refundAccount.verifiedOn}</small>}
                  <button type="button" className="btn sm cl-chg" onClick={() => setNewAccount(true)}>변경</button>
                </td></tr></tbody></table>
              ) : (
                <div className="cl-acc">
                  <select value={acc.bankCode} onChange={(e) => setAcc({ ...acc, bankCode: e.target.value })}>
                    <option value="">은행</option>
                    {v.banks.map((b) => <option key={b.code} value={b.code}>{b.name}</option>)}
                  </select>
                  <input className="in" value={acc.accountNo} inputMode="numeric" maxLength={20} onChange={(e) => setAcc({ ...acc, accountNo: e.target.value.replace(/[^\d-]/g, '') })} placeholder="계좌번호 (숫자만)" />
                  <input className="in" value={acc.holder} maxLength={50} onChange={(e) => setAcc({ ...acc, holder: e.target.value })} placeholder="예금주" />
                  <p className="sub">{guest ? '계좌번호는 환불 완료 시까지 암호화해 보관합니다.\n환불에 사용한 계좌 정보는 법정 보관 기간 동안 환불 내역에 보관됩니다.' : '계좌번호는 암호화하여 회원님의 환불 계좌로 저장합니다.'}<br />테스트 환경에서는 실제 예금주 조회나 이체 없이 처리가 완료됩니다.</p>
                  {v.refundAccount && <button type="button" className="lnk" onClick={() => setNewAccount(false)}>등록된 계좌 쓰기</button>}
                </div>
              )}
            </section>
          )}
        </div>

        <aside className="sum-box">
          <h3>{onlyApproval ? '예상 환불 금액' : '환불 금액'}</h3>
          {est ? (
            <>
              <dl>
                <dt>상품 금액</dt><dd>{won(est.productAmount)}원</dd>
                {est.discountAmount > 0 && <><dt>쿠폰 할인</dt><dd>−{won(est.discountAmount)}원</dd></>}
                {est.pointAmount > 0 && <><dt>포인트 사용분 <small>포인트로 돌려드림</small></dt><dd>−{won(est.pointAmount)}원</dd></>}
                {est.shippingRefund > 0 && <><dt>배송비 환불</dt><dd>+{won(est.shippingRefund)}원</dd></>}
                {est.shippingDeduct > 0 && <><dt>처음 배송비 <small>무료 배송 기준 미달</small></dt><dd>−{won(est.shippingDeduct)}원</dd></>}
                {est.couponDeduct > 0 && <><dt>쿠폰 할인 회수 <small>최소 주문 금액 미달</small></dt><dd>−{won(est.couponDeduct)}원</dd></>}
              </dl>
              <div className="sum-tot"><span>{onlyApproval ? '환불 예정' : '환불'}</span><b>{won(est.refundAmount)}원</b></div>
              {many && (
                <dl className="cl-parts">
                  {est.brands.map((b) => <Fragment key={b.brandId}><dt>{b.brandNameEn} {b.needsApproval && <small>브랜드 확인 후</small>}</dt><dd>{won(b.refundAmount)}원</dd></Fragment>)}
                </dl>
              )}
              {est.pointRefund > 0 && <p className="sub">포인트 {won(est.pointRefund)}P 환원</p>}
              <p className="sub">환불 방법: {v.refundTo}</p>
              {est.notes.map((n) => <p className="sub cl-note" key={n}>{n}</p>)}
            </>
          ) : (
            !estError && <p className="sub">{lines.length === 0 ? '취소할 상품을 골라 주세요.' : '계산하는 중…'}</p>
          )}
          {estError && est === null && lines.length > 0 && <div className="msg err" role="alert">{estError}</div>}
          {msg && <div className="msg err" role="alert">{msg}</div>}
          <button type="button" className="btn blk full" disabled={busy || !est} onClick={submit}>
            {busy ? '처리하는 중…' : onlyApproval ? '취소 신청하기' : approval ? '취소하기(일부는 신청)' : '주문 취소하기'}
          </button>
          <Link className="btn full cl-back" to={paths.order(v.orderNo)}>주문 상세로</Link>
        </aside>
      </div>
    </Wrap>
  )
}
