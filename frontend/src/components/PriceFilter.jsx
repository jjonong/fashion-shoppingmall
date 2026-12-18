/**
 * 상품 목록 가격 거르기: 빠른 선택 버튼 + 양쪽 손잡이 슬라이더 + 최소·최대 입력 칸.
 * 값은 { min, max } 문자열(빈 문자열이면 그쪽 끝 없음). 실제 거르기는 [적용] 때 주소 price=최소-최대로 서버가 함.
 *
 * @param bounds  서버가 준 슬라이더 양 끝 { min, max } (가격을 뺀 지금 조건의 최저·최고가, 없으면 null)
 * @param presets 빠른 선택 [[코드 "최소-최대", 이름], ...]
 */
const STEP = 1000

const comma = (v) => (v === '' ? '' : Number(v).toLocaleString('ko-KR'))
const digits = (s) => s.replace(/[^0-9]/g, '').slice(0, 9)

export function parsePrice(code) {
  const m = /^(\d*)-(\d*)$/.exec(code ?? '')
  return m ? { min: m[1], max: m[2] } : { min: '', max: '' }
}

export function priceCode({ min, max }) {
  if (min === '' && max === '') return ''
  if (min !== '' && max !== '' && Number(min) > Number(max)) return `${max}-${min}`
  return `${min}-${max}`
}

export default function PriceFilter({ value, onChange, bounds, presets }) {
  const hasSlider = bounds?.min != null && bounds.max > bounds.min
  const lo = hasSlider ? bounds.min : 0
  const hi = hasSlider ? bounds.max : 0
  const clamp = (n) => Math.min(hi, Math.max(lo, n))
  // 슬라이더 손잡이 위치: 칸이 비었으면 양 끝
  const a = value.min === '' ? lo : clamp(Number(value.min))
  const b = value.max === '' ? hi : clamp(Number(value.max))
  const pct = (n) => (hi > lo ? ((n - lo) / (hi - lo)) * 100 : 0)
  const current = priceCode(value)

  // 손잡이가 끝에 있으면 그쪽은 제한 없음(빈 값)으로
  const slideMin = (n) => onChange({ ...value, min: n <= lo ? '' : String(Math.min(n, b)) })
  const slideMax = (n) => onChange({ ...value, max: n >= hi ? '' : String(Math.max(n, a)) })
  // 칸에서 나가면 최소 > 최대를 바로잡음
  const tidy = () => {
    const code = priceCode(value)
    if (code) onChange(parsePrice(code))
  }

  return (
    <div className="price-flt">
      <div className="price-quick">{presets.map(([code, label]) => (
        <button key={code} type="button" className={current === code ? 'on' : undefined}
          onClick={() => onChange(current === code ? { min: '', max: '' } : parsePrice(code))}>{label}</button>
      ))}</div>
      {hasSlider && (
        <div className="price-slider" style={{ '--a': pct(a) + '%', '--b': pct(b) + '%' }}>
          <input type="range" min={lo} max={hi} step={STEP} value={a} onChange={(e) => slideMin(Number(e.target.value))} aria-label="최소 가격" />
          <input type="range" min={lo} max={hi} step={STEP} value={b} onChange={(e) => slideMax(Number(e.target.value))} aria-label="최대 가격" />
        </div>
      )}
      <div className="price-inputs">
        <input type="text" inputMode="numeric" placeholder={hasSlider ? comma(lo) : '최소'} value={comma(value.min)}
          onChange={(e) => onChange({ ...value, min: digits(e.target.value) })} onBlur={tidy} aria-label="최소 가격 입력" />
        <span>~</span>
        <input type="text" inputMode="numeric" placeholder={hasSlider ? comma(hi) : '최대'} value={comma(value.max)}
          onChange={(e) => onChange({ ...value, max: digits(e.target.value) })} onBlur={tidy} aria-label="최대 가격 입력" />
        <span>원</span>
      </div>
    </div>
  )
}
