import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'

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
        setCartCount(r.cartCount)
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
