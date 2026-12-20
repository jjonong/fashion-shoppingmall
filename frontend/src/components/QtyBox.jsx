import { useEffect, useState } from 'react'

/**
 * 수량 칸: − / ＋ 버튼(늘 보임, 브라우저 기본 화살표는 칸을 눌러야 보여서) + 숫자 입력.
 * 버튼은 바로, 직접 친 숫자는 Enter·칸을 벗어날 때 1 ~ max로 맞춰 onChange (장바구니는 칠 때마다 서버에 보내지 않게).
 */
export default function QtyBox({ value, max, onChange, disabled = false, minusOnly = false }) {
  const [text, setText] = useState(String(value))
  useEffect(() => setText(String(value)), [value])
  const commit = () => {
    const n = Math.max(1, Math.min(Math.floor(Number(text)) || 1, max))
    setText(String(n))
    if (n !== value) onChange(n)
  }
  return (
    <div className="qty-box">
      <button type="button" onClick={() => onChange(value - 1)} disabled={disabled || value <= 1} aria-label="수량 줄이기">−</button>
      <input type="text" inputMode="numeric" value={text} disabled={disabled || minusOnly} aria-label="수량"
        onChange={(e) => setText(e.target.value.replace(/[^0-9]/g, ''))} onBlur={commit}
        onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()} />
      <button type="button" onClick={() => onChange(value + 1)} disabled={disabled || minusOnly || value >= max} aria-label="수량 늘리기">+</button>
    </div>
  )
}
