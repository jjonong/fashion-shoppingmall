import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import TossWidget from '../components/TossWidget.jsx'
import GuestOrdererForm from '../components/GuestOrdererForm.jsx'
import OrderSteps from '../components/OrderSteps.jsx'
import { passwordProblem } from '../rules.js'
import { findAddress } from '../postcode.js'

// 주문서: 주문자 · 배송지(저장된 배송지 또는 새로 입력) · 브랜드별 상품(줄마다 상품 쿠폰) · 장바구니/배송비 쿠폰 · 포인트 ·
// 결제 수단(토스 결제위젯) · 주문 약관 → 결제하기. 금액은 고를 때마다 서버가 다시 계산(제주·도서산간 추가 배송비 포함).
const REQUESTS = ['문 앞에 놓아 주세요', '경비실에 맡겨 주세요', '택배함에 넣어 주세요', '배송 전 연락 바랍니다']
const DIRECT = '직접 입력'
const strip = (html) => (html || '').replace(/<br\s*\/?>/gi, '\n').replace(/<\/p>/gi, '\n').replace(/<[^>]+>/g, '').trim()
const fee = (n) => (n > 0 ? won(n) + '원' : '무료')

export default function OrderSheet() {
  const { sheetKey } = useParams()
  const { member, setCredits } = useApp()
  const navigate = useNavigate()
  useTitle('주문서')

  const [v, setV] = useState(null)
  const [calc, setCalc] = useState(null)
  const [error, setError] = useState(null) // 주문서를 못 엶
  const [msg, setMsg] = useState(null) // 결제하기·계산 문장
  const [addr, setAddr] = useState(null) // 저장된 배송지 번호 또는 'new'
  const [na, setNa] = useState({ addressName: '', recipientName: '', phone: '', zipcode: '', address1: '', address2: '', save: true, makeDefault: false })
  const [req, setReq] = useState(REQUESTS[0])
  const [reqText, setReqText] = useState('')
  const [coupons, setCoupons] = useState({ product: {}, cart: null, shipping: null })
  const [pointText, setPointText] = useState('0')
  const [point, setPoint] = useState(0)
  const [agreed, setAgreed] = useState([])
  const [busy, setBusy] = useState(false)
  const [verified, setVerified] = useState(null) // 비회원: 휴대폰 인증을 마친 주문자
  const [guest, setGuest] = useState({ email: '', password: '', passwordConfirm: '' })
  const widget = useRef(null)

  useEffect(() => {
    if (member === undefined) return undefined
    let alive = true
    api('/order-sheets/' + sheetKey)
      .then((r) => {
        if (!alive) return
        const d = r.data
        setV(d)
        setCalc(d.calc)
        setCredits(r.photoCredits)
        const def = d.addresses.find((a) => a.isDefault ?? a.default) ?? d.addresses[0]
        if (def) {
          setAddr(def.addressNo)
          if (def.deliveryRequest) pickRequest(def.deliveryRequest)
        } else {
          setAddr('new')
        }
        setNa((n) => ({ ...n, recipientName: d.orderer ? d.orderer.name : n.recipientName, save: !d.guest }))
      })
      .catch((e) => alive && setError(e.message))
    return () => { alive = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member, sheetKey])

  const pickRequest = (text) => {
    if (REQUESTS.includes(text)) { setReq(text); setReqText('') } else { setReq(DIRECT); setReqText(text) }
  }

  // 배송지·쿠폰·포인트가 바뀌면 다시 계산 (포인트는 칸을 벗어나거나 Enter 때 반영)
  const saved = v && typeof addr === 'number' ? v.addresses.find((a) => a.addressNo === addr) : null
  const zipcode = saved ? saved.zipcode : na.zipcode
  const first = useRef(true)
  useEffect(() => {
    if (!v) return
    if (first.current) { first.current = false; return }
    let alive = true
    const t = setTimeout(() => {
      api(`/order-sheets/${sheetKey}/calc`, { method: 'POST', body: { zipcode: zipcode || null, coupons, point } })
        .then((c) => {
          if (!alive) return
          setCalc(c)
          setMsg(null)
          if (c.pointAmount !== point) { setPoint(c.pointAmount); setPointText(String(c.pointAmount)) }
        })
        .catch((e) => alive && setMsg(e.message))
    }, 150)
    return () => { alive = false; clearTimeout(t) }
  }, [v, sheetKey, zipcode, coupons, point])

  if (error) {
    return (
      <div className="wrap narrow order-gone">
        <h1 className="pt">주문서</h1>
        <div className="msg err" role="alert">{error}</div>
        <div className="btns c"><Link className="btn" to="/cart">장바구니로</Link><Link className="btn blk" to="/">쇼핑 계속하기</Link></div>
      </div>
    )
  }
  if (!v || !calc) return <div className="wrap" />

  const lineCalc = Object.fromEntries(calc.lines.map((l) => [l.key, l]))
  const brandCalc = Object.fromEntries(calc.brands.map((b) => [b.brandId, b]))
  const itemCount = v.groups.reduce((n, g) => n + g.lines.length, 0)
  const usedProduct = Object.values(coupons.product)
  const setProductCoupon = (key, no) => {
    const product = { ...coupons.product }
    if (no) product[key] = no
    else delete product[key]
    setCoupons({ ...coupons, product })
  }
  const applyPoint = (text) => {
    const n = Math.max(0, parseInt(String(text).replace(/\D/g, ''), 10) || 0)
    setPointText(String(n))
    setPoint(n)
  }
  const required = v.terms.filter((t) => t.required)
  const allAgreed = v.terms.every((t) => agreed.includes(t.termsType))
  const toggleTerm = (type) => setAgreed(agreed.includes(type) ? agreed.filter((x) => x !== type) : [...agreed, type])
  const setN = (k, val) => setNa({ ...na, [k]: val })

  const searchAddress = async () => {
    try {
      const r = await findAddress()
      if (r) setNa((n) => ({ ...n, ...r }))
    } catch (e) {
      setMsg(e.message)
    }
  }

  // 결제하기: 화면에서 빠진 칸을 먼저 알리고, 서버가 주문을 만들면 결제창을 엶
  const pay = async () => {
    if (busy) return
    setMsg(null)
    if (v.guest) {
      if (!verified) return setMsg('주문자 휴대폰 인증을 해 주세요.')
      if (!/^[^\s@]+@[^\s@]+\.[A-Za-z]{2,}$/.test(guest.email.trim())) return setMsg('주문자 이메일을 확인해 주세요.')
      const problem = passwordProblem(guest.password)
      if (problem) return setMsg('주문 ' + problem)
      if (guest.password !== guest.passwordConfirm) return setMsg('주문 비밀번호 확인이 다릅니다.')
    }
    if (addr === 'new') {
      if (!na.recipientName.trim()) return setMsg('받는 분 이름을 입력해 주세요.')
      if (!/^01\d{8,9}$/.test(na.phone.replace(/\D/g, ''))) return setMsg('받는 분 휴대폰 번호를 확인해 주세요.')
      if (!na.zipcode) return setMsg('주소 찾기로 주소를 입력해 주세요.')
    }
    const missing = required.find((t) => !agreed.includes(t.termsType))
    if (missing) return setMsg(`[필수] ${missing.termsName}에 동의해 주세요.`)
    setBusy(true)
    try {
      const payMethod = await widget.current.pick()
      const start = await api('/orders', {
        method: 'POST',
        body: {
          sheetKey,
          addressNo: addr === 'new' ? null : addr,
          newAddress: addr === 'new' ? na : null,
          deliveryRequest: req === DIRECT ? reqText : req,
          coupons,
          point,
          payMethod,
          agreedTerms: agreed,
          guest: v.guest ? guest : null,
        },
      })
      try {
        await widget.current.pay(start)
      } catch (e) {
        // 결제창을 닫았거나 열지 못함: 주문은 결제 대기로 남아 있어 다시 결제할 수 있음
        navigate('/order/complete/' + start.orderNo, { state: { message: e.message || '결제가 진행되지 않았습니다.' } })
      }
    } catch (e) {
      setMsg(e.message)
      setBusy(false)
    }
  }

  return (
    <div className="wrap order">
      <h1 className="pt">주문서</h1>
      <OrderSteps now={2} />
      <div className="two-col"><div>
        <section className="box"><h3>주문자 {v.guest && <small>비회원 주문</small>}</h3>
          {v.guest ? (
            <>
              <p className="gst-login"><span>로그인하면 쿠폰과 포인트를 사용할 수 있습니다.</span> <Link className="btn sm" to={'/login?redirect=' + encodeURIComponent('/order/' + sheetKey)}>로그인하고 주문하기</Link></p>
              <GuestOrdererForm verified={verified} guest={guest} setGuest={setGuest} onVerified={(o) => {
                setVerified(o)
                if (o) setNa((n) => ({ ...n, recipientName: n.recipientName || o.name, phone: n.phone || o.digits || '' }))
              }} />
            </>
          ) : <table className="tb kv"><tbody>
            <tr><th>이름</th><td>{v.orderer.name}</td></tr>
            <tr><th>휴대폰</th><td>{v.orderer.phone || '-'} <small className="sub">회원 정보의 번호로 주문합니다</small></td></tr>
            <tr><th>이메일</th><td>{v.orderer.email}</td></tr>
          </tbody></table>}
        </section>

        <section className="box"><h3>배송지</h3>
          {!v.guest && <div className="chips">
            {v.addresses.map((a) => (
              <button type="button" key={a.addressNo} className={'chip' + (addr === a.addressNo ? ' on' : '')}
                onClick={() => { setAddr(a.addressNo); if (a.deliveryRequest) pickRequest(a.deliveryRequest) }}>
                {a.addressName || a.recipientName}{(a.isDefault ?? a.default) ? ' (기본)' : ''}
              </button>
            ))}
            <button type="button" className={'chip' + (addr === 'new' ? ' on' : '')} onClick={() => setAddr('new')}>+ 새 배송지</button>
          </div>}
          <table className="tb kv adr-tb"><tbody>
            {saved ? (
              <>
                <tr><th>받는 분</th><td>{saved.recipientName} · {saved.phone}</td></tr>
                <tr><th>주소</th><td>({saved.zipcode}) {saved.address1} {saved.address2}</td></tr>
              </>
            ) : (
              <>
                <tr><th>받는 분</th><td><input className="in" value={na.recipientName} maxLength={50} onChange={(e) => setN('recipientName', e.target.value)} placeholder="이름" /></td></tr>
                <tr><th>휴대폰</th><td><input className="in" value={na.phone} inputMode="numeric" maxLength={13} onChange={(e) => setN('phone', e.target.value.replace(/[^\d-]/g, ''))} placeholder="01012345678" /></td></tr>
                <tr><th>주소</th><td>
                  <div className="adr-zip"><input className="in zip" value={na.zipcode} readOnly placeholder="우편번호" onClick={searchAddress} /><button type="button" className="btn sm" onClick={searchAddress}>주소 찾기</button></div>
                  <input className="in full" value={na.address1} readOnly placeholder="주소 찾기로 입력" onClick={searchAddress} />
                  <input className="in full" value={na.address2} maxLength={200} onChange={(e) => setN('address2', e.target.value)} placeholder="상세 주소 (동·호수)" />
                </td></tr>
                {!v.guest && <tr><th>저장</th><td className="adr-save">
                  <label><input type="checkbox" checked={na.save} onChange={(e) => setN('save', e.target.checked)} disabled={v.addresses.length >= v.maxAddresses} /> 배송지 목록에 저장</label>
                  {na.save && v.addresses.length > 0 && <label><input type="checkbox" checked={na.makeDefault} onChange={(e) => setN('makeDefault', e.target.checked)} /> 기본 배송지로</label>}
                  {na.save && <input className="in" value={na.addressName} maxLength={20} onChange={(e) => setN('addressName', e.target.value)} placeholder="배송지 이름 (집·회사)" />}
                  {v.addresses.length >= v.maxAddresses && <small className="sub">배송지는 {v.maxAddresses}개까지 저장할 수 있습니다</small>}
                </td></tr>}
              </>
            )}
            <tr><th>배송 요청사항</th><td>
              <select value={req} onChange={(e) => setReq(e.target.value)}>
                {REQUESTS.map((r) => <option key={r}>{r}</option>)}
                <option>{DIRECT}</option>
              </select>
              {req === DIRECT && <input className="in req" value={reqText} maxLength={100} onChange={(e) => setReqText(e.target.value)} placeholder="100자까지" />}
            </td></tr>
          </tbody></table>
          {calc.extraAreaName && <p className="sub">{calc.extraAreaName}: 브랜드마다 추가 배송비가 붙습니다</p>}
        </section>

        <section className="box"><h3>주문 상품 <small>{itemCount}개</small></h3>
          {v.groups.map((g) => {
            const b = brandCalc[g.brandId]
            return (
              <div className="bgrp" key={g.brandId}>
                <div className="bgrp-h"><Link to={'/brands/' + g.brandId}><b>{g.brandNameEn}</b> <span>{g.brandNameKo} ›</span></Link></div>
                {g.lines.map((l) => {
                  const lc = lineCalc[l.key]
                  const chosen = coupons.product[l.key] ?? ''
                  return (
                    <div className="row" key={l.key}>
                      <Link to={'/products/' + l.productCode} className="thumb"><div className="im"><img src={l.imageUrl} alt={l.productName} loading="lazy" /></div></Link>
                      <div className="row-tx"><div className="c-brand">{g.brandNameEn}</div><Link to={'/products/' + l.productCode}>{l.productName}</Link>
                        <div className="opt-tx">{l.brandColorName} / {l.sizeLabel} · {l.quantity}개</div>
                        {l.productCoupons.length > 0 && (
                          <select className="cp-sel" value={chosen} onChange={(e) => setProductCoupon(l.key, e.target.value ? Number(e.target.value) : null)}>
                            <option value="">상품 쿠폰 사용 안 함</option>
                            {l.productCoupons.map((c) => (
                              <option key={c.memberCouponNo} value={c.memberCouponNo} disabled={!!c.reason || (usedProduct.includes(c.memberCouponNo) && chosen !== c.memberCouponNo)}>
                                {c.couponName} (−{won(c.expectDiscount)}원){c.reason ? ' · ' + c.reason : ''}
                              </option>
                            ))}
                          </select>
                        )}
                      </div>
                      <div className="row-pr">
                        {l.listAmount > l.amount && <s>{won(l.listAmount)}</s>}
                        <b>{won(l.amount)}원</b>
                        {lc && lc.discount > 0 && <small className="row-dc">쿠폰 −{won(lc.discount)}원</small>}
                      </div>
                    </div>
                  )
                })}
                {b && (
                  <div className="bgrp-f">
                    배송비 {fee(b.shippingFee)}
                    {b.extraShippingFee > 0 && <small> (추가 배송비 {won(b.extraShippingFee)}원 포함)</small>}
                    {b.freeShippingLeft > 0 && <div className="free-left">{won(b.freeShippingLeft)}원 더 담으면 무료 배송</div>}
                  </div>
                )}
              </div>
            )
          })}
        </section>

        {!v.guest && <section className="box"><h3>쿠폰 · 포인트</h3>
          <table className="tb kv"><tbody>
            <tr><th>장바구니 쿠폰</th><td>
              <select className="wide" value={coupons.cart ?? ''} onChange={(e) => setCoupons({ ...coupons, cart: e.target.value ? Number(e.target.value) : null })}>
                <option value="">사용 안 함{v.cartCoupons.length === 0 ? ' (사용 가능한 쿠폰 없음)' : ''}</option>
                {v.cartCoupons.map((c) => (
                  <option key={c.memberCouponNo} value={c.memberCouponNo} disabled={!!c.reason}>{c.couponName} (−{won(c.expectDiscount)}원){c.reason ? ' · ' + c.reason : ''}</option>
                ))}
              </select>
              <br /><small className="sub">주문당 1장 사용 가능 · 할인액은 상품 금액에 비례해 적용됩니다</small>
            </td></tr>
            <tr><th>배송비 쿠폰</th><td>
              <select className="wide" value={coupons.shipping ?? ''} onChange={(e) => setCoupons({ ...coupons, shipping: e.target.value ? Number(e.target.value) : null })}>
                <option value="">사용 안 함{v.shippingCoupons.length === 0 ? ' (사용 가능한 쿠폰 없음)' : ''}</option>
                {v.shippingCoupons.map((c) => (
                  <option key={c.memberCouponNo} value={c.memberCouponNo} disabled={!!c.reason}>{c.couponName} (−{won(c.expectDiscount)}원){c.reason ? ' · ' + c.reason : ''}</option>
                ))}
              </select>
              <br /><small className="sub">배송비가 가장 큰 브랜드에 씁니다</small>
            </td></tr>
            <tr><th>포인트</th><td>
              <input className="num" inputMode="numeric" value={pointText} onChange={(e) => setPointText(e.target.value.replace(/\D/g, ''))}
                onBlur={(e) => applyPoint(e.target.value)} onKeyDown={(e) => { if (e.key === 'Enter') applyPoint(e.currentTarget.value) }} /> P{' '}
              <button type="button" className="btn sm" onClick={() => applyPoint(calc.pointMax)} disabled={calc.pointMax === 0}>전액 사용</button>
              <small className="sub"> 보유 {won(v.pointBalance)}P · 이 주문에 {won(calc.pointMax)}P까지 · 만료 빠른 적립분부터</small>
            </td></tr>
          </tbody></table>
        </section>}

        <section className="box"><h3>결제 수단</h3>
          <TossWidget ref={widget} clientKey={v.toss.clientKey} customerKey={v.toss.customerKey} amount={calc.payAmount} />
          <p className="sub">토스페이먼츠 테스트 결제입니다. 실제 결제 금액은 청구되지 않습니다.</p>
        </section>

        <section className="box"><h3>주문 약관</h3>
          <div className="agree-all">
            <input type="checkbox" className="tg ckb" id="tall" checked={allAgreed} onChange={() => setAgreed(allAgreed ? [] : v.terms.map((t) => t.termsType))} />
            <label htmlFor="tall" className="ck"></label> <label htmlFor="tall"><b>주문 내용을 확인했으며 아래 약관에 모두 동의합니다</b></label>
          </div>
          {v.terms.map((t) => (
            <div className="agree" key={t.termsType}>
              <input type="checkbox" className="tg ckb" id={'tm-' + t.termsType} checked={agreed.includes(t.termsType)} onChange={() => toggleTerm(t.termsType)} />
              <label htmlFor={'tm-' + t.termsType} className="ck"></label>
              <label htmlFor={'tm-' + t.termsType}>[{t.required ? '필수' : '선택'}] {t.termsName}</label>
              <details className="acc sm"><summary>보기</summary><p style={{ whiteSpace: 'pre-line' }}>{strip(t.content)}</p></details>
            </div>
          ))}
        </section>
      </div>

      <aside className="sum-box"><h3>최종 결제 금액</h3>
        <dl>
          <dt>상품 금액 (정가)</dt><dd>{won(calc.listAmount)}원</dd>
          <dt>상품 할인</dt><dd>{calc.listAmount > calc.productAmount ? '−' + won(calc.listAmount - calc.productAmount) + '원' : '0원'}</dd>
          {!v.guest && <><dt>쿠폰 할인</dt><dd>{calc.couponDiscount > 0 ? '−' + won(calc.couponDiscount) + '원' : '0원'}</dd>
          <dt>포인트 사용</dt><dd>{calc.pointAmount > 0 ? '−' + won(calc.pointAmount) + 'P' : '0P'}</dd></>}
          <dt>배송비</dt><dd>{fee(calc.shippingFee)}</dd>
        </dl>
        <div className="sum-tot"><span>결제 금액</span><b>{won(calc.payAmount)}원</b></div>
        {!v.guest && <p className="sub">적립 예정 {won(calc.earnPoint)}P ({v.gradeName} {Number(v.pointRate)}%, 구매 확정 때 지급)</p>}
        {msg && <div className="msg err" role="alert">{msg}</div>}
        <button type="button" className="btn blk full" onClick={pay} disabled={busy}>{won(calc.payAmount)}원 결제하기</button>
        <p className="sub">결제하기를 누르면 주문 번호를 발급하고 {v.guest ? '재고를' : '재고·쿠폰·포인트를'} 임시로 확보합니다.<br />30분 이내에 결제하지 않으면 주문이 자동 취소됩니다.</p>
      </aside></div>
    </div>
  )
}
