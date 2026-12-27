const STEPS = ['장바구니', '주문서', '주문 완료']

/** 주문 단계 표시: 번호 동그라미를 선으로 이음. 끝난 단계는 금색 ✓, 지금 단계는 검정 (now = 1~3) */
export default function OrderSteps({ now }) {
  return (
    <ol className="osteps" aria-label="주문 단계">
      {STEPS.map((name, i) => {
        const n = i + 1
        const done = n < now
        return (
          <li key={name} className={done ? 'past' : n === now ? 'now' : undefined} aria-current={n === now ? 'step' : undefined}>
            <i aria-hidden="true">{done ? '✓' : n}</i><span>{name}</span>
          </li>
        )
      })}
    </ol>
  )
}
