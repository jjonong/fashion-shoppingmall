import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import { MAX_QTY, changeGuestOption, guestLines, removeGuestLines, setGuestQuantity } from '../guestCart.js'
import QtyBox from '../components/QtyBox.jsx'
import OrderSteps from '../components/OrderSteps.jsx'

/**
 * 장바구니. 회원은 서버에, 비회원은 이 브라우저에 저장(guestCart.js)하고 서버는 계산만. 브랜드별 묶음, 가격·배송비는 서버가 늘 현재가로 계산.
 * 체크박스는 저장하지 않고 화면이 끈 줄 키 목록(off)을 서버에 보내 합계에서 뺌. 고치면 서버가 고친 뒤의 장바구니를 돌려줌.
 */
const STATUS_TEXT = { SOLD_OUT: '품절', ENDED: '판매 종료' }

export default function Cart() {
  const { member, setCartCount, setCredits, cartMerging } = useApp()
  const navigate = useNavigate()
  const [cart, setCart] = useState(null)
  const [off, setOff] = useState([]) // 체크를 끈 줄 키
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  useTitle('장바구니')

  const apply = useCallback((view) => {
    setCart(view)
    if (member) setCartCount(view.lineCount)
  }, [member, setCartCount])
  const load = useCallback(() => (member ? api('/cart?off=' + encodeURIComponent(off.join(',')))
    : api('/cart/guest', { method: 'POST', body: { lines: guestLines(), off } })), [member, off])

  // 처음·체크를 바꿀 때: 서버가 고른 줄로 다시 계산
  useEffect(() => {
    if (member === undefined || cartMerging) return undefined
    let alive = true
    load()
      .then((r) => { if (alive) { apply(r.data); setCredits(r.photoCredits) } })
      .catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [member, cartMerging, load, apply, setCredits])

  // 고치는 요청: 실패하면 서버 문장을 보여 주고 장바구니는 다시 받아 맞춤
  const change = async (path, body, guestChange) => {
    if (busy) return
    setBusy(true)
    setError(null)
    try {
      if (member) apply(await api(path, { method: 'POST', body: { ...body, off } }))
      else {
        guestChange()
        apply((await load()).data)
      }
    } catch (e) {
      setError(e.message)
      load().then((r) => apply(r.data)).catch(() => {})
    } finally {
      setBusy(false)
    }
  }

  if (!cart) return <div className="wrap">{error && <div className="msg err">{error}</div>}</div>

  const lines = cart.groups.flatMap((g) => g.lines)
  const orderable = lines.filter((l) => l.orderable)
  const allOn = orderable.length > 0 && orderable.every((l) => l.selected)
  const toggle = (key) => setOff(off.includes(key) ? off.filter((k) => k !== key) : [...off, key])
  const toggleAll = () => setOff(allOn ? orderable.map((l) => l.key) : [])
  const selectedKeys = lines.filter((l) => l.selected).map((l) => l.key)
  const unbuyableKeys = lines.filter((l) => l.status === 'SOLD_OUT' || l.status === 'ENDED').map((l) => l.key)
  // 주문서 열기: 고른 줄로 서버가 주문서를 만들고 키를 줌 (품절·재고 초과면 서버 문장)
  const order = async () => {
    if (busy) return
    setBusy(true)
    setError(null)
    try {
      const r = await api('/order-sheets', { method: 'POST', body: member ? { cartKeys: selectedKeys }
        : { guestCart: true, lines: lines.filter((l) => l.selected).map((l) => ({ productCode: l.productCode, optionNo: l.optionNo, quantity: l.quantity })) } })
      navigate('/order/' + r.sheetKey)
    } catch (e) {
      setError(e.message)
      setBusy(false)
    }
  }
  const remove = (keys, ask) => {
    if (keys.length === 0 || (ask && !window.confirm(ask))) return
    change('/cart/remove', { keys }, () => removeGuestLines(keys))
    setOff(off.filter((k) => !keys.includes(k)))
  }

  return (
    <div className="wrap cart">
      <h1 className="pt">장바구니 <small>{cart.lineCount}</small></h1>
      <OrderSteps now={1} />
      {cart.lineCount === 0 ? (
        <div className="cart-empty">
          <p>장바구니에 담긴 상품이 없습니다.</p>
          <Link className="btn blk" to="/products">쇼핑하러 가기</Link>
        </div>
      ) : (
        <div className="two-col"><div>
          {error && <div className="msg err" role="alert">{error}</div>}
          <div className="cart-bar">
            <input type="checkbox" className="tg ckb" id="ckall" checked={allOn} onChange={toggleAll} disabled={orderable.length === 0} />
            <label htmlFor="ckall" className="ck"></label>
            <label htmlFor="ckall">전체 선택 ({cart.selectedCount}/{orderable.length})</label>
            <span className="cart-acts">
              <button type="button" className="lnk-btn" onClick={() => remove(selectedKeys, `선택한 상품 ${selectedKeys.length}개를 삭제할까요?`)} disabled={selectedKeys.length === 0}>선택 삭제</button>
              {unbuyableKeys.length > 0 && <button type="button" className="lnk-btn" onClick={() => remove(unbuyableKeys, `품절·판매 종료 상품 ${unbuyableKeys.length}개를 삭제할까요?`)}>품절·판매 종료 삭제</button>}
            </span>
          </div>
          {cart.groups.map((g) => (
            <div className="bgrp" key={g.brandId}>
              <div className="bgrp-h"><Link to={'/brands/' + g.brandId}><b>{g.brandNameEn}</b> <span>{g.brandNameKo} ›</span></Link></div>
              {g.lines.map((l) => <CartRow key={l.key} l={l} busy={busy} toggle={toggle} change={change} remove={remove} />)}
              <div className="bgrp-f">
                상품 {won(g.productAmount)}원 + 배송비 {g.shippingFee > 0 ? won(g.shippingFee) + '원' : '무료'}
                {g.freeShippingMinAmount != null && <small> ({won(g.freeShippingMinAmount)}원 이상 무료)</small>} = <b>{won(g.productAmount + g.shippingFee)}원</b>
                {g.freeShippingLeft > 0 && <div className="free-left">{won(g.freeShippingLeft)}원 더 담으면 무료 배송</div>}
              </div>
            </div>
          ))}
          <p className="sub cart-note">상품 가격과 재고는 주문 시점에 따라 달라질 수 있습니다.<br />제주 및 도서산간 지역의 추가 배송비는 주문서에서 배송지를 선택하면 확인할 수 있습니다.</p>
        </div>
        <aside className="sum-box"><h3>결제 예정 금액</h3>
          <dl>
            <dt>상품 금액 (정가)</dt><dd>{won(cart.listAmount)}원</dd>
            <dt>상품 할인</dt><dd>{cart.listAmount > cart.productAmount ? '−' + won(cart.listAmount - cart.productAmount) + '원' : '0원'}</dd>
            <dt>배송비</dt><dd>{cart.shippingFee > 0 ? won(cart.shippingFee) + '원' : '무료'}</dd>
          </dl>
          <div className="sum-tot"><span>합계</span><b>{won(cart.payAmount)}원</b></div>
          <button type="button" className="btn blk full" disabled={cart.selectedCount === 0 || busy} onClick={order}>선택 상품 주문하기 ({cart.selectedCount})</button>
          <Link className="btn full" to="/products">쇼핑 계속하기</Link>
          {!member && <p className="sub">로그인하지 않아도 주문할 수 있습니다. <Link className="lnk" to="/login?redirect=%2Fcart">로그인</Link>하면 담아둔 상품이 회원 장바구니로 옮겨지며 쿠폰과 포인트를 사용할 수 있습니다.</p>}
        </aside></div>
      )}
    </div>
  )
}

/** 장바구니 한 줄: 체크·사진·이름·옵션(변경)·수량·금액·삭제 */
function CartRow({ l, busy, toggle, change, remove }) {
  const to = '/products/' + l.productCode
  const ended = l.status === 'ENDED'
  return (
    <div className={'row' + (l.orderable || l.status === 'OVER_STOCK' ? '' : ' off')}>
      <input type="checkbox" className="tg ckb" id={'ck-' + l.key} checked={l.selected} onChange={() => toggle(l.key)} disabled={!l.orderable} />
      <label htmlFor={'ck-' + l.key} className="ck" aria-label="주문할 상품으로 선택"></label>
      <Link to={to} className="thumb"><div className="im"><img src={l.imageUrl} alt={l.productName} loading="lazy" /></div></Link>
      <div className="row-tx">
        <div className="c-brand">{l.brandNameEn}</div>
        <Link to={to}>{l.productName}</Link>
        <div className="opt-tx">{l.brandColorName} / {l.sizeLabel}{l.extraPrice > 0 && <> (+{won(l.extraPrice)}원)</>}</div>
        {STATUS_TEXT[l.status] && <div className="row-st-tx">{STATUS_TEXT[l.status]}{l.status === 'SOLD_OUT' && ' · 다른 옵션으로 바꿀 수 있어요'}</div>}
        {l.status === 'OVER_STOCK' && <div className="row-st-tx">재고가 {l.stockQty}개 남았습니다. 수량을 줄여 주세요.</div>}
        {!ended && l.optionCount > 1 && <OptionChange l={l} busy={busy} change={change} />}
      </div>
      {ended ? <div className="qty-box ph" /> : (
        <QtyBox value={l.quantity} max={Math.max(l.maxQty, 1)} disabled={busy || l.status === 'SOLD_OUT'}
          onChange={(n) => change(`/cart/lines/${l.key}/quantity`, { quantity: n }, () => setGuestQuantity(l.key, n))} />
      )}
      <div className="row-pr">{l.listAmount > l.lineAmount && <s>{won(l.listAmount)}</s>}<b>{won(l.lineAmount)}원</b></div>
      <button type="button" className="x" title="삭제" aria-label="삭제" onClick={() => remove([l.key])}>×</button>
    </div>
  )
}

/** 옵션 변경: 열 때 상품의 컬러·사이즈·재고를 받아 같은 상품의 다른 옵션으로 (수량은 그대로, 이미 담긴 옵션이면 합침) */
function OptionChange({ l, busy, change }) {
  const [p, setP] = useState(null)
  const [colorNo, setColorNo] = useState(l.colorNo)
  const [sizeNo, setSizeNo] = useState(l.sizeNo)
  const [err, setErr] = useState(null)
  const open = (e) => {
    if (!e.currentTarget.open || p) return
    api('/products/' + l.productCode).then((r) => setP(r.data)).catch((x) => setErr(x.message))
  }
  const cell = p?.cells.find((c) => c.colorNo === colorNo && c.sizeNo === sizeNo)
  return (
    <details className="acc sm" onToggle={open}><summary>옵션 변경</summary>
      {err && <div className="msg err">{err}</div>}
      {p && <div className="optbox">
        <select value={colorNo} onChange={(e) => setColorNo(Number(e.target.value))} aria-label="컬러">
          {p.colors.map((c) => <option key={c.colorNo} value={c.colorNo}>{c.brandColorName}</option>)}
        </select>
        <select value={sizeNo} onChange={(e) => setSizeNo(Number(e.target.value))} aria-label="사이즈">
          {p.sizes.map((z) => {
            const c = p.cells.find((x) => x.colorNo === colorNo && x.sizeNo === z.sizeNo)
            return <option key={z.sizeNo} value={z.sizeNo} disabled={!c?.onSale}>{z.sizeLabel}{!c?.onSale && ' (품절)'}</option>
          })}
        </select>
        <button type="button" className="btn sm blk" disabled={busy || !cell?.onSale || cell.optionNo === l.optionNo}
          onClick={() => change(`/cart/lines/${l.key}/option`, { optionNo: cell.optionNo }, () => changeGuestOption(l.key, cell.optionNo, Math.min(MAX_QTY, cell.stockQty)))}>변경</button>
      </div>}
    </details>
  )
}
