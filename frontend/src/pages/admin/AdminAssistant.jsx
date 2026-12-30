import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api.js'
import { useAdmin } from './AdminApp.jsx'
import Info from '../../components/Info.jsx'

/** [질문, 필요한 권한] */
const EXAMPLES = [
  ['이번 달 판매량 상위 5개 상품', 'ORDER_MANAGE'],
  ['최근 7일 매출과 지난주 매출 비교', 'ORDER_MANAGE'],
  ['반품 건수 상위 브랜드와 주요 사유', 'ORDER_MANAGE'],
  ['재입고 알림 신청이 있는 품절 상품', 'PRODUCT_INSPECT'],
  ['평점이 낮은 리뷰의 주요 불만 사항', 'REVIEW_HIDE'],
  ['검색 결과가 없는 검색어', null],
  ['오늘 우선 처리할 업무', null],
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
      <h1 className="pt">운영 비서 {data.demo && <small>연습용 응답</small>} <Info>운영 비서는 자료 조회만 지원합니다. AI 답변에 오류가 있을 수 있으므로 하단 표에서 수치를 확인해 주십시오. 질문과 조회 결과는 외부 AI 서비스(Anthropic)에 전송됩니다. 고객의 이름과 연락처 등 개인정보를 입력하지 마십시오.</Info></h1>
      {!data.enabled ? <div className="msg">운영 비서 기능이 비활성화되어 있습니다.</div> : (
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
            {waiting && <article className="as-turn"><p className="as-q">{waiting}</p><p className="as-a as-w">자료를 조회하고 있습니다…</p></article>}
            {error && <p className="ai-err" role="alert">{error}</p>}
          </div>
          <form className="as-f" ref={end} onSubmit={(e) => { e.preventDefault(); ask(text) }}>
            <input className="in" value={text} onChange={(e) => setText(e.target.value)} maxLength={data.maxLength} placeholder="예: 이번 달 판매량 상위 5개 상품" aria-label="질문" />
            <button type="submit" className="btn sm blk" disabled={!text.trim() || !!waiting}>질문하기</button>
            {data.turns.length > 0 && <button type="button" className="btn sm" onClick={clear} disabled={!!waiting}>대화 삭제</button>}
          </form>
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
