import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import { removeGuestLines } from '../guestCart.js'
import { orderPaths } from '../orderPaths.js'

// 결제창에서 돌아오는 주소. 성공(/order/success?paymentKey&orderId&amount) → 서버에 승인 요청 → 주문 완료.
// 실패(/order/fail?orderNo&code&message[&orderId]) → 실패를 알리고 → 주문 결과 화면에서 다시 결제·취소.
export function OrderSuccess() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const { setCartCount } = useApp()
  const [error, setError] = useState(null)
  const sent = useRef(false) // 개발 모드에서 두 번 그려도 한 번만 (서버도 같은 승인은 한 번만 처리)
  useTitle('결제 확인')

  useEffect(() => {
    if (sent.current) return
    sent.current = true
    const body = { orderId: params.get('orderId'), paymentKey: params.get('paymentKey'), amount: Number(params.get('amount')) }
    api('/payments/confirm', { method: 'POST', body })
      .then((r) => {
        if (r.guestCartKeys) removeGuestLines(r.guestCartKeys)
        else setCartCount(r.cartCount)
        navigate('/order/complete/' + r.orderNo, { replace: true })
      })
      .catch((e) => {
        if (e.data?.orderNo) navigate('/order/complete/' + e.data.orderNo, { replace: true, state: { message: e.message } })
        else setError(e.message)
      })
  }, [params, navigate, setCartCount])

  return (
    <div className="wrap narrow">
      <div className="done">
        {error ? (
          <>
            <h1>결제를 확인하지 못했습니다</h1>
            <div className="msg err" role="alert">{error}</div>
            <div className="btns c"><Link className="btn" to="/cart">장바구니로</Link><Link className="btn blk" to="/">쇼핑 계속하기</Link></div>
          </>
        ) : (
          <h1>결제를 확인하는 중입니다…</h1>
        )}
      </div>
    </div>
  )
}

export function OrderFail() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const sent = useRef(false)
  useTitle('결제 실패')

  useEffect(() => {
    if (sent.current) return
    sent.current = true
    const orderId = params.get('orderId')
    const orderNo = params.get('orderNo') || (orderId ? orderId.split('-')[0] : null)
    const message = params.get('code') === 'PAY_PROCESS_CANCELED' ? '결제를 취소했습니다.' : (params.get('message') || '결제하지 못했습니다.')
    const go = () => navigate(orderNo ? '/order/complete/' + orderNo : '/cart', { replace: true, state: { message } })
    if (orderId) {
      api('/payments/fail', { method: 'POST', body: { orderId, code: params.get('code'), message: params.get('message') } }).finally(go)
    } else {
      go()
    }
  }, [params, navigate])

  return <div className="wrap narrow"><div className="done"><h1>결제 결과를 확인하는 중입니다…</h1></div></div>
}

// 비회원이면 결제창 주소에 붙여 둔 주문 번호(guest)의 내역으로
const claimsPath = (params) => orderPaths(!!params.get('guest')).claims(params.get('guest'))

// 반품·교환 배송비 결제창에서 돌아오는 주소 (/claim/success · /claim/fail) → 취소·반품·교환 내역에 문장
export function ClaimPaySuccess() {
  const [params] = useSearchParams()
  const back = claimsPath(params)
  const navigate = useNavigate()
  const sent = useRef(false)
  useTitle('결제 확인')

  useEffect(() => {
    if (sent.current) return
    sent.current = true
    const body = { orderId: params.get('orderId'), paymentKey: params.get('paymentKey'), amount: Number(params.get('amount')) }
    api('/payments/confirm', { method: 'POST', body })
      .then(() => navigate(back, { replace: true, state: { message: '교환 배송비 결제와 교환 신청이 완료되었습니다. 브랜드에서 신청 내용을 확인한 후 상품을 수거합니다.' } }))
      .catch((e) => navigate(back, { replace: true, state: { message: e.message, error: true } }))
  }, [params, navigate, back])

  return <div className="wrap narrow"><div className="done"><h1>결제를 확인하는 중입니다…</h1></div></div>
}

export function ClaimPayFail() {
  const [params] = useSearchParams()
  const back = claimsPath(params)
  const navigate = useNavigate()
  const sent = useRef(false)
  useTitle('결제 실패')

  useEffect(() => {
    if (sent.current) return
    sent.current = true
    const orderId = params.get('orderId')
    const text = (params.get('code') === 'PAY_PROCESS_CANCELED' ? '배송비 결제를 취소했습니다.' : (params.get('message') || '배송비를 결제하지 못했습니다.'))
      + ' 30분 안에 [배송비 결제]를 누르지 않으면 신청이 자동으로 철회됩니다.'
    const go = () => navigate(back, { replace: true, state: { message: text, error: true } })
    if (orderId) api('/payments/fail', { method: 'POST', body: { orderId, code: params.get('code'), message: params.get('message') } }).finally(go)
    else go()
  }, [params, navigate, back])

  return <div className="wrap narrow"><div className="done"><h1>결제 결과를 확인하는 중입니다…</h1></div></div>
}
