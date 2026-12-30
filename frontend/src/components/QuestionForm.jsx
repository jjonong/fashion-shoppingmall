import { useState } from 'react'
import { won } from '../api.js'

const MIN = 10
const MAX = 1000

/** 상품 문의 쓰기·고치기 칸 (상품 상세와 마이페이지가 같이 씀). submit이 실패하면 서버 문장을 보여 줌 */
export default function QuestionForm({ types, value, submit, close }) {
  const [type, setType] = useState(value?.type ?? '')
  const [content, setContent] = useState(value?.content ?? '')
  const [secret, setSecret] = useState(value?.secret ?? false)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const send = async (e) => {
    e.preventDefault()
    if (!type) return setError('문의 유형을 골라 주세요.')
    if (content.trim().length < MIN) return setError(`문의 내용을 ${MIN}자 이상 적어 주세요.`)
    setBusy(true)
    setError(null)
    try {
      await submit({ type, content, secret })
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }
  return (
    <form className="qa-form" onSubmit={send}>
      <div className="chips" role="group" aria-label="문의 유형">
        {types.map((t) => <button key={t.code} type="button" className={'chip' + (type === t.code ? ' on' : '')} aria-pressed={type === t.code} onClick={() => { setType(t.code); setError(null) }}>{t.label}</button>)}
      </div>
      <textarea className="ta" rows={4} maxLength={MAX} value={content} onChange={(e) => setContent(e.target.value)} aria-label="문의 내용"
        placeholder="상품에 대해 궁금한 내용을 남겨 주세요. 전화번호, 주소 등 개인정보는 입력하지 마세요." />
      <div className="qa-foot">
        <label className="qa-secret"><input type="checkbox" checked={secret} onChange={(e) => setSecret(e.target.checked)} /> 비밀글로 문의 (나와 브랜드만 볼 수 있음)</label>
        <small className="sub">{won(content.length)} / {won(MAX)}자</small>
        <span className="acts">
          <button type="button" className="btn sm" onClick={close}>취소</button>
          <button type="submit" className="btn sm blk" disabled={busy}>{value ? '저장' : '등록'}</button>
        </span>
      </div>
      {error && <p className="cl-warn" role="alert">{error}</p>}
    </form>
  )
}
