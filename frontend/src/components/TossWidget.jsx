import { forwardRef, useEffect, useImperativeHandle, useRef, useState } from 'react'

// 토스페이먼츠 결제위젯(v2): 결제 수단 고르기 + 토스 약관 칸을 화면 안에 그리고, 결제하기를 누르면 결제창을 염.
// 키는 서버가 줌(테스트 모드 키). 한 페이지에 결제 UI는 하나만 그릴 수 있어서, 그리기·지우기를 차례로 한다
// (개발 모드 React StrictMode가 화면을 두 번 그렸다 지워도 겹치지 않게).
const SDK = 'https://js.tosspayments.com/v2/standard'
let loading = null
let chain = Promise.resolve()

function loadSdk() {
  if (window.TossPayments) return Promise.resolve(window.TossPayments)
  if (!loading) {
    loading = new Promise((resolve, reject) => {
      const s = document.createElement('script')
      s.src = SDK
      s.onload = () => resolve(window.TossPayments)
      s.onerror = () => { loading = null; reject(new Error('결제창을 불러오지 못했습니다. 인터넷 연결을 확인해 주세요.')) }
      document.head.appendChild(s)
    })
  }
  return loading
}

/** 위젯이 고른 결제 수단 → 서버에 보낼 값 (승인 결과로 서버가 다시 맞추므로 대략이면 됨) */
function pickOf(m) {
  const ko = { 카드: 'CARD', 계좌이체: 'TRANSFER', 가상계좌: 'VIRTUAL_ACCOUNT', 휴대폰: 'MOBILE_PHONE', 간편결제: 'CARD' }
  const raw = m?.code ?? m?.method ?? ''
  const easyPay = m?.easyPay?.provider ?? (typeof m?.easyPay === 'string' ? m.easyPay : null)
  return { method: ko[raw] ?? (String(raw).toUpperCase() || 'CARD'), easyPay }
}

/**
 * @param amount 결제 금액 (바뀌면 위젯에도 알림)
 * ref: pick() → 고른 결제 수단, pay(start[, {success, fail}]) → 결제창 (성공·실패 주소로 이동, 기본은 주문 결제 주소)
 */
const TossWidget = forwardRef(function TossWidget({ clientKey, customerKey, amount }, ref) {
  const widgetsRef = useRef(null)
  const [ready, setReady] = useState(false)
  const [error, setError] = useState(null)
  const methodBox = useRef(null)
  const agreeBox = useRef(null)

  useEffect(() => {
    let cancelled = false
    let ui = []
    const run = chain.then(async () => {
      if (cancelled) return
      const TossPayments = await loadSdk()
      if (cancelled) return
      const widgets = TossPayments(clientKey).widgets({ customerKey })
      await widgets.setAmount({ currency: 'KRW', value: amount })
      // 그릴 칸은 매번 새로 (지운 위젯이 남긴 칸을 다시 쓰지 않게)
      const m = document.createElement('div')
      const a = document.createElement('div')
      m.id = 'toss-method-' + Math.random().toString(36).slice(2)
      a.id = 'toss-agree-' + Math.random().toString(36).slice(2)
      methodBox.current?.appendChild(m)
      agreeBox.current?.appendChild(a)
      ui = await Promise.all([
        widgets.renderPaymentMethods({ selector: '#' + m.id, variantKey: 'DEFAULT' }),
        widgets.renderAgreement({ selector: '#' + a.id, variantKey: 'AGREEMENT' }),
      ])
      if (cancelled) {
        await Promise.all(ui.map((w) => w?.destroy?.()))
        m.remove()
        a.remove()
        return
      }
      widgetsRef.current = widgets
      setReady(true)
    })
    chain = run.catch((e) => { if (!cancelled) setError(e.message || '결제창을 불러오지 못했습니다.') })
    return () => {
      cancelled = true
      widgetsRef.current = null
      setReady(false)
      // 다 그린 뒤라면 지움 (그리는 중이면 위에서 지움)
      chain = chain.then(async () => {
        if (ui.length) {
          await Promise.all(ui.map((w) => w?.destroy?.())).catch(() => {})
          methodBox.current && (methodBox.current.innerHTML = '')
          agreeBox.current && (agreeBox.current.innerHTML = '')
          ui = []
        }
      })
    }
    // 금액은 아래에서 따로 알림
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [clientKey, customerKey])

  useEffect(() => {
    if (ready && widgetsRef.current) widgetsRef.current.setAmount({ currency: 'KRW', value: amount }).catch(() => {})
  }, [ready, amount])

  useImperativeHandle(ref, () => ({
    ready: () => ready,
    async pick() {
      try {
        return pickOf(await widgetsRef.current?.getSelectedPaymentMethod())
      } catch {
        return { method: 'CARD', easyPay: null }
      }
    },
    async pay(start, urls) {
      const w = widgetsRef.current
      if (!w) throw new Error('결제창을 아직 불러오는 중입니다. 잠시 후 다시 눌러 주세요.')
      await w.setAmount({ currency: 'KRW', value: start.amount })
      const origin = window.location.origin
      await w.requestPayment({
        orderId: start.orderId,
        orderName: start.orderName,
        successUrl: origin + (urls?.success ?? '/order/success'),
        failUrl: origin + (urls?.fail ?? '/order/fail?orderNo=' + start.orderNo),
        customerName: start.customerName || undefined,
        customerEmail: start.customerEmail || undefined,
        customerMobilePhone: start.customerMobilePhone || undefined,
      })
    },
  }), [ready])

  return (
    <div className="toss-widget">
      {error && <div className="msg err" role="alert">{error}</div>}
      {!ready && !error && <p className="sub">결제 수단을 불러오는 중…</p>}
      <div ref={methodBox} />
      <div ref={agreeBox} />
    </div>
  )
})

export default TossWidget
