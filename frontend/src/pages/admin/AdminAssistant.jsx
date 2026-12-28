import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api.js'
import { useAdmin } from './AdminApp.jsx'

/** [질문, 필요한 권한] */
const EXAMPLES = [
  ['이번 달 많이 팔린 상품 다섯 개는?', 'ORDER_MANAGE'],
  ['최근 7일 매출을 지난주와 비교해 줘', 'ORDER_MANAGE'],
  ['반품이 많은 브랜드와 사유는?', 'ORDER_MANAGE'],
  ['품절인데 재입고를 기다리는 상품 알려 줘', 'PRODUCT_INSPECT'],
  ['별점 낮은 리뷰에서 자주 나오는 불만은?', 'REVIEW_HIDE'],
  ['고객이 찾았는데 결과가 없던 검색어는?', null],
  ['오늘 먼저 처리할 일이 뭐예요?', null],
]

/** 운영 비서: 질문에 맞는 집계를 AI가 조회해 답함(조회만). 답 아래의 표는 서버가 조회한 값 그대로 */
export default function AdminAssistant() {
  const { user } = useAdmin()
  const [data, setData] = useState(null) // { enabled, demo, maxLength, turns }
  const [text, setText] = useState('')
  const [waiting, setWaiting] = useState(null)
  const [error, setError] = useState('')
  const end = useRef(null)

  useEffect(() => { api('/admin/assistant').then(setData).catch((e) => setError(e.message)) }, [])
  useEffect(() => { if (waiting) end.current?.scrollIntoView({ block: 'end' }) }, [waiting])

  const ask = async (question) => {
    const q = question.trim()
    if (!q || waiting) return
    setWaiting(q)
    setText('')
    setError('')
    try {
      const turn = await api('/admin/assistant', { method: 'POST', body: { question: q } })
      setData((d) => ({ ...d, turns: [...d.turns, turn] }))
    } catch (e) {
      setError(e.message)
      setText(q)
    } finally {
      setWaiting(null)
    }
  }
  const clear = () => api('/admin/assistant/clear', { method: 'POST', body: {} }).then(() => { setData((d) => ({ ...d, turns: [] })); setError('') }).catch((e) => setError(e.message))

  if (!data) return <><h1 className="pt">운영 비서</h1>{error && <div className="msg err">{error}</div>}</>
  return (
    <>
      <h1 className="pt">운영 비서</h1>
      <p className="sub">판매·반품·재고·리뷰·검색어·정산을 물어보면 자료를 조회해 답합니다. 조회만 하고 처리는 하지 않습니다.{data.demo && ' (연습용 응답)'}</p>
      {!data.enabled ? <div className="msg">운영 비서가 꺼져 있습니다.</div> : (
        <section className="box as-box">
          <div className="as-log" aria-live="polite">
            {data.turns.length === 0 && !waiting && (
              <div className="as-ex">
                {EXAMPLES.filter(([, p]) => !p || user.permissions.includes(p)).map(([x]) => <button key={x} type="button" className="chip" onClick={() => ask(x)}>{x}</button>)}
              </div>
            )}
            {data.turns.map((t, i) => (
              <article key={i} className="as-turn">
                <p className="as-q">{t.question}</p>
                <p className="as-a">{t.answer}</p>
                {t.tables.map((b) => <Found key={b.title} b={b} />)}
              </article>
            ))}
            {waiting && <article className="as-turn"><p className="as-q">{waiting}</p><p className="as-a as-w">자료를 찾고 있습니다…</p></article>}
            {error && <p className="ai-err" role="alert">{error}</p>}
          </div>
          <form className="as-f" ref={end} onSubmit={(e) => { e.preventDefault(); ask(text) }}>
            <input className="in" value={text} onChange={(e) => setText(e.target.value)} maxLength={data.maxLength} placeholder="예: 이번 달 많이 팔린 상품 다섯 개" aria-label="질문" />
            <button type="submit" className="btn sm blk" disabled={!text.trim() || !!waiting}>물어보기</button>
            {data.turns.length > 0 && <button type="button" className="btn sm" onClick={clear} disabled={!!waiting}>대화 지우기</button>}
          </form>
          <p className="sub">AI의 풀이는 틀릴 수 있습니다. 숫자는 답 아래의 표로 확인하세요. 질문과 조회 결과는 외부 AI(Anthropic)로 보내지므로 고객 이름·연락처는 적지 마세요.</p>
        </section>
      )}
    </>
  )
}

const isNumber = (s) => /^[+-]?[\d,]+(\.\d+)?%?$/.test(s) || s === '-'

function Found({ b }) {
  const right = b.columns.map((c, i) => c !== '상품 코드' && b.rows.length > 0 && b.rows.every((r) => isNumber(r[i])))
  return (
    <details className="as-tb" open>
      <summary>{b.title}{b.link && <Link className="lnk" to={b.link}>화면에서 보기</Link>}</summary>
      {b.rows.length === 0 ? <p className="sub">조건에 맞는 자료가 없습니다.</p> : (
        <div className="tb-scroll">
          <table className="tb">
            <thead><tr>{b.columns.map((c, i) => <th key={c} className={right[i] ? 'as-n' : 'ad-l'}>{c}</th>)}</tr></thead>
            <tbody>{b.rows.map((r, k) => <tr key={k}>{r.map((v, i) => <td key={i} className={right[i] ? 'as-n' : 'ad-l'}>{v}</td>)}</tr>)}</tbody>
          </table>
        </div>
      )}
    </details>
  )
}
