import { useEffect, useRef, useState } from 'react'
import { api, won } from '../api.js'
import { Count } from './Motion.jsx'
import Info from './Info.jsx'

// 반원을 따라 놓은 사각 덩어리 (왼쪽 끝부터). 사이 간격은 안쪽과 바깥쪽이 같고, 모서리는 같은 색 선 두께(desk-motion.css)만큼 둥글어짐
const BLOCKS = Array.from({ length: 16 }, (_, i) => {
  const side = (r, k, dir) => {
    const a = Math.PI * (1 - k / 16) - dir * Math.asin(3.2 / r)
    return `${(110 + r * Math.cos(a)).toFixed(2)},${(110 - r * Math.sin(a)).toFixed(2)}`
  }
  return `M${side(78, i, 1)}L${side(103, i, 1)}L${side(103, i + 1, -1)}L${side(78, i + 1, -1)}Z`
})
const FILL = 1600 // 게이지가 차오르는 시간(ms). 가운데 숫자와 같은 속도
const monthName = (ym) => `${ym.slice(0, 4)}년 ${Number(ym.slice(5))}월`

/** 사각 덩어리를 이어 놓은 반원 게이지. 켜진 덩어리 = 달성률(100%면 모두, 화면에 보이면 왼쪽 0부터 차례로 차오름), 작은 금 = 이번 달이 지나간 정도 */
function Gauge({ rate, time }) {
  const box = useRef(null)
  const [seen, setSeen] = useState(false)
  useEffect(() => {
    const ob = new IntersectionObserver(([e]) => { if (e.isIntersecting) { setSeen(true); ob.disconnect() } })
    ob.observe(box.current)
    return () => ob.disconnect()
  }, [])
  const a = Math.PI * (1 - Math.min(100, time) / 100)
  const on = rate >= 100 ? BLOCKS.length : Math.min(BLOCKS.length - 1, Math.ceil((rate / 100) * BLOCKS.length))
  const at = (r) => `${110 + r * Math.cos(a)},${110 - r * Math.sin(a)}`
  return (
    <div className={'goal-g' + (seen ? ' go' : '')} ref={box}>
      <svg viewBox="0 0 220 122" aria-hidden="true">
        {BLOCKS.map((d, i) => <path key={i} d={d} className={i < on ? 'goal-on' : 'goal-off'} style={i < on ? { '--d': `${Math.round((1 - Math.sqrt(1 - i / on)) * FILL)}ms` } : undefined} />)}
        <path d={`M${at(71)}L${at(62)}`} className="goal-now" />
      </svg>
      <p><b><Count n={rate} ms={FILL} pow={2} /><small>%</small></b><span>{rate >= 100 ? '목표 달성' : '달성'}</span></p>
    </div>
  )
}

/** 목표를 정하는 칸: 달을 고르고 대상마다 금액 (미입력 시 목표를 없앰) */
function GoalForm({ form, path, close, done }) {
  const [month, setMonth] = useState(form.months[0])
  const saved = (m) => Object.fromEntries(form.targets.map((t) => [t.brandId ?? '', form.goals.find((g) => g.goalYm === m.replace('-', '') && (g.brandId ?? '') === (t.brandId ?? ''))?.goalAmount ?? '']))
  const [amounts, setAmounts] = useState(() => saved(form.months[0]))
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const mall = form.targets.length === 1 && !form.targets[0].brandId
  const pick = (m) => { setMonth(m); setAmounts(saved(m)); setError(null) }
  async function save(e) {
    e.preventDefault()
    setBusy(true)
    const n = (v) => (v === '' ? null : v)
    try {
      done(await api(path, { method: 'POST', body: mall ? { month, amount: n(amounts['']) } : { month, goals: form.targets.map((t) => ({ brandId: t.brandId, amount: n(amounts[t.brandId]) })) } }), month)
    } catch (x) { setError(x.message); setBusy(false) }
  }
  return (
    <form className="goal-f" onSubmit={save}>
      <label><span>목표 월</span><select value={month} onChange={(e) => pick(e.target.value)}>{form.months.map((m) => <option key={m} value={m}>{monthName(m)}</option>)}</select></label>
      {form.targets.map((t) => (
        <label key={t.brandId ?? ''}><span>{mall ? '목표 금액' : t.name}</span>
          <span className="goal-in"><input className="in" inputMode="numeric" placeholder="목표 없음" value={amounts[t.brandId ?? ''] === '' ? '' : won(amounts[t.brandId ?? ''])}
            onChange={(e) => { const d = e.target.value.replace(/\D/g, '').slice(0, 12); setAmounts({ ...amounts, [t.brandId ?? '']: d ? Number(d) : '' }) }} />원</span></label>
      ))}
      {error && <div className="msg err" role="alert">{error}</div>}
      <div className="goal-b"><button type="button" className="btn sm" onClick={close}>취소</button><button className="btn blk sm" disabled={busy}>저장</button></div>
    </form>
  )
}

/**
 * 이번 달 매출 목표 달성률: 대시보드 첫 상자(Hello)의 오른쪽 (운영자 페이지·브랜드 관리자 센터 공용)
 * @param goal 대시보드가 받은 값  @param path 목표를 읽고 저장하는 주소  @param base 매출 기준 설명
 */
export default function SalesGoal({ goal, path, base }) {
  // 저장한 값·열어 둔 칸·안내는 그때 받은 goal에만: 브랜드를 바꿔 새 goal이 오면 모두 버림
  const [own, setOwn] = useState({ goal })
  const { now: g = goal, form, note } = own.goal === goal ? own : {}
  const put = (v) => setOwn((o) => ({ ...(o.goal === goal ? o : {}), goal, ...v }))
  const has = g.goalAmount !== null && g.goalAmount !== undefined
  // 99.6%를 100%로 올려 달성한 것처럼 보이지 않게 버림
  const rate = has ? Math.max(0, Math.floor((g.salesAmount / g.goalAmount) * 100)) : 0
  const left = has ? g.goalAmount - g.salesAmount : 0
  const open = () => { put({ note: null }); api(path).then((f) => put({ form: { ...f, path } })).catch((e) => put({ note: e.message })) }
  return (
    <section className="goal-box">
      <h3>{Number(g.ym.slice(5))}월 매출 목표 {form ? <Info>금액을 입력하지 않고 저장하면 해당 월의 목표가 삭제됩니다. 지난달 목표는 변경할 수 없습니다.</Info> : has && <Info>눈금은 이번 달의 경과율({g.timeRate}%)을 나타냅니다. {base}{g.noGoalBrands.length > 0 && ` 목표가 설정되지 않은 ${g.noGoalBrands.join(', ')}은(는) 합계에서 제외했습니다.`}</Info>}{g.brandCount > 1 && <small>브랜드 {g.brandCount}개 합계</small>}{g.editable && !form && has && <button type="button" className="lnk" onClick={open}>목표 변경</button>}</h3>
      {form ? <GoalForm form={form} path={form.path} close={() => put({ form: null })} done={(v, m) => put({ now: v, form: null, note: m === v.ym ? null : `${monthName(m)} 목표를 저장했습니다.` })} />
        : has ? (
          <>
            <Gauge rate={rate} time={g.timeRate} />
            <dl>
              <div><dt>이번 달 매출</dt><dd>{won(g.salesAmount)}원</dd></div>
              <div><dt>목표</dt><dd>{won(g.goalAmount)}원</dd></div>
              <div><dt>{left > 0 ? '남은 금액' : '넘은 금액'}</dt><dd>{won(Math.abs(left))}원</dd></div>
              <div><dt>월말 예상</dt><dd>{g.forecast ? <>{won(Math.round(g.forecast / 10000))}만원 <small>({Math.floor((g.forecast / g.goalAmount) * 100)}%)</small></> : <small>예측 대기</small>}</dd></div>
            </dl>
          </>
        ) : (
          <div className="goal-no"><p>이번 달 매출 <b>{won(g.salesAmount)}원</b></p>{!g.editable && <p className="sub">이번 달 매출 목표가 설정되지 않았습니다.</p>}{g.editable && <button type="button" className="btn blk sm" onClick={open}>목표 설정</button>}</div>
        )}
      {note && <p className="sub" role="status">{note}</p>}
    </section>
  )
}

