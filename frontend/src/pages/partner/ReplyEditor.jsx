import { useState } from 'react'
import { api, won } from '../../api.js'
import Info from '../../components/Info.jsx'

const MAX = 1000
const TODO = /\[확인 필요[^\]]*\]/

/** 답변·답글 쓰는 칸 + AI 초안. 초안은 칸에 채워 주기만 하고 등록은 사람이 누름 */
export default function ReplyEditor({ initial, label, placeholder, draftPath, submitText, busy, onSubmit, onClose }) {
  const [text, setText] = useState(initial)
  const [before, setBefore] = useState(null) // 초안을 넣기 전에 쓰던 글 (되돌리기)
  const [checks, setChecks] = useState([])
  const [writing, setWriting] = useState(false)
  const [error, setError] = useState('')
  const todo = TODO.test(text)

  const draft = async () => {
    setWriting(true)
    setError('')
    try {
      const d = await api(draftPath, { method: 'POST', body: {} })
      setBefore(text)
      setText(d.text)
      setChecks(d.checks)
    } catch (e) {
      setError(e.message)
    } finally {
      setWriting(false)
    }
  }
  const undo = () => { setText(before); setBefore(null); setChecks([]) }

  return (
    <form onSubmit={(e) => { e.preventDefault(); onSubmit(text) }}>
      {draftPath && (
        <div className="ai-bar">
          <button type="button" className="btn sm" onClick={draft} disabled={writing || busy}>{writing ? '초안 작성 중…' : before === null ? 'AI 초안' : 'AI 초안 재작성'}</button>
          {before !== null && !writing && <button type="button" className="btn sm" onClick={undo}>되돌리기</button>}
          <Info>상품 정보를 바탕으로 답변 초안을 작성합니다. 본문은 전화번호와 이메일을 마스킹한 후 외부 AI 서비스(Anthropic)에 전송됩니다.</Info>
        </div>
      )}
      <textarea className="ta" rows={before === null ? 3 : 6} maxLength={MAX} value={text} onChange={(e) => setText(e.target.value)} placeholder={placeholder} aria-label={label} readOnly={writing} autoFocus />
      {error && <p className="ai-err" role="alert">{error}</p>}
      {(todo || checks.length > 0) && (
        <ul className="ai-chk" role="status">
          {todo && <li><b>[확인 필요]로 표시된 부분을 실제 내용으로 수정한 후 등록해 주십시오.</b></li>}
          {checks.map((c, i) => <li key={i}>{c}</li>)}
        </ul>
      )}
      <div className="p-acts">
        <button type="submit" className="btn sm blk" disabled={busy || writing || todo || !text.trim()}>{submitText}</button>
        <button type="button" className="btn sm" onClick={onClose}>닫기</button>
        <small className="sub">{won(text.length)} / {won(MAX)}자</small>
      </div>
    </form>
  )
}
