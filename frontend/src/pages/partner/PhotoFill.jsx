import { useEffect, useRef, useState } from 'react'
import { api } from '../../api.js'
import Info from '../../components/Info.jsx'
import { calm, show } from '../../components/showField.js'
import { SPARK } from './PhotoBox.jsx'

const wait = (ms) => new Promise((r) => setTimeout(r, ms))
export const same = (a, b) => JSON.stringify(a) === JSON.stringify(b)

/**
 * 올린 사진을 AI가 보고 빈 칸을 하나씩 채움. 사람이 적은 칸은 그대로 두고, AI가 넣은 뒤 고치지 않은 칸만 다시 채움.
 * @param steps  AI의 답 → 채울 칸 [{ name, label, text, empty(상태), get(상태), put(상태) → 바뀐 상태, guess: 추정한 값이면 출처, quiet: 목록에 안 보임 }]
 * @param state  지금 폼 상태 (ref)   @param todo 아직 사람이 넣어야 할 칸 [{ name, label }]
 */
export default function PhotoFill({ urls, labels, productName, brandId, uploading, steps, state, setState, done, setDone, onStock, todo, busy, setBusy }) {
  const [stock, setStock] = useState('')
  const [kept, setKept] = useState([])
  const [checks, setChecks] = useState([])
  const [error, setError] = useState('')
  const [demo, setDemo] = useState(false)
  const alive = useRef(true)
  useEffect(() => { alive.current = true; return () => { alive.current = false } }, [])

  const run = async () => {
    setBusy('look')
    setError('')
    setChecks([])
    setKept([])
    try {
      const d = await api('/partner/ai/photos', { method: 'POST', body: { images: urls, labels, productName, brandId } })
      if (!alive.current) return
      setBusy('fill')
      setDemo(d.demo)
      const before = done
      const out = []
      const left = []
      for (const step of steps(d, urls)) {
        const now = step.get(state.current)
        const mine = before.find((x) => x.name === step.name && same(x.after, now))
        if (!step.empty(state.current) && !mine) {
          if (!step.quiet) left.push(step.label)
          continue
        }
        const next = step.put(state.current)
        const after = step.get(next)
        if (same(after, now)) { if (mine) out.push(mine); continue }
        state.current = next // 화면이 다시 그려지기 전에 다음 칸을 채워도 앞의 것이 남게
        setState(next)
        out.push({ name: step.name, label: step.label, text: step.text, quiet: step.quiet, guess: step.guess, step, before: mine ? mine.before : now, after })
        setDone([...out])
        if (step.quiet) continue
        requestAnimationFrame(() => show(step.name))
        if (!calm()) await wait(200)
        if (!alive.current) return
      }
      setDone([...out, ...before.filter((x) => !out.some((o) => o.name === x.name) && same(x.step.get(state.current), x.after))])
      setKept(left)
      setChecks(d.checks)
    } catch (e) {
      if (alive.current) setError(e.message)
    } finally {
      if (alive.current) setBusy('')
    }
  }
  // 채운 뒤 사람이 고친 칸은 되돌리지 않음
  const undo = () => {
    let next = state.current
    done.forEach((x) => { if (same(x.step.get(next), x.after)) next = x.step.back(next, x.before) })
    state.current = next
    setState(next)
    setDone([])
    setChecks([])
    setKept([])
  }
  return (
    <div className="ai-f">
      <div className="ai-f-h">
        <button type="button" className="btn blk" onClick={run} disabled={!urls.length || uploading > 0 || !!busy}>{SPARK}{busy === 'look' ? `사진 ${urls.length}장을 보는 중` : busy === 'fill' ? '자동 입력 중' : done.length ? '다시 자동 입력' : '사진으로 자동 입력'}</button>
        {done.length > 0 && !busy && <button type="button" className="btn" onClick={undo}>되돌리기</button>}
        <Info>AI가 사진을 분석하여 상품 정보를 자동 입력합니다. 가격, 사이즈, 실측값, 제조자 등 사진에서 확인할 수 없는 정보는 기존 유사 상품을 참고합니다. 추정값으로 표시된 항목은 반드시 확인해 주십시오. 라벨 사진을 등록하면 소재, 세탁 방법 및 제조국도 분석합니다. 기존 입력값은 유지됩니다. 사진은 외부 AI 서비스(Anthropic)에 전송됩니다.</Info>
      </div>
      {error && <p className="ai-err" role="alert">{error}</p>}
      {!busy && done.length > 0 && (
        <div className="ai-f-n" role="status">
          {demo && <p><b>연습용 예시이며 실제 사진 분석 결과가 아닙니다.</b></p>}
          {!demo && checks.map((c, i) => <p key={i}>{c}</p>)}
          {kept.length > 0 && <p>기존 입력값 유지 항목 {kept.join(', ')}</p>}
          {onStock && (
            <form className="ai-f-s" onSubmit={(e) => { e.preventDefault(); if (stock) { onStock(stock); show('stock') } }}>
              <label>옵션마다 재고 <input className="in xs" inputMode="numeric" maxLength={5} value={stock} onChange={(e) => setStock(e.target.value.replace(/[^0-9]/g, ''))} /> 개</label>
              <button type="submit" className="btn sm" disabled={!stock}>전체 적용</button>
            </form>
          )}
          {todo.length === 0 && <p><b>자동 입력이 완료되었습니다. 내용을 확인한 후 검수를 요청해 주십시오.</b></p>}
          {todo.length > 0 && <p className="ai-f-t"><span>직접 넣을 칸</span>{todo.map((t) => <button key={t.name} type="button" onClick={() => show(t.name, true)}>{t.label}</button>)}</p>}
        </div>
      )}
      {done.length > 0 && (
        <ul className="ai-f-l" aria-label="AI가 채운 칸">
          {done.filter((x) => !x.quiet).map((x) => <li key={x.name}><button type="button" onClick={() => show(x.name, true)}><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M3.500 8.500l3 3 6-7" /></svg><span>{x.label}</span><b>{x.text}</b>{x.guess && <em>{x.guess}</em>}</button></li>)}
        </ul>
      )}
    </div>
  )
}
