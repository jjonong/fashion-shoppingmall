import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import MyLayout from '../components/MyLayout.jsx'
import QuestionForm from '../components/QuestionForm.jsx'

/** 내 상품 문의 (/mypage/questions?page=): 답변 보기, 답변 전까지 고치기, 지우기 */
export default function MyQuestions() {
  const { member } = useApp()
  const [params] = useSearchParams()
  const page = Number(params.get('page')) || 1
  const navigate = useNavigate()
  const location = useLocation()
  const [v, setV] = useState(null)
  const [msg, setMsg] = useState(null)
  const [editing, setEditing] = useState(null) // 고치는 중인 문의 키
  const [busy, setBusy] = useState(false)
  useTitle('상품 문의')

  const load = useCallback(() => api('/my/questions?page=' + page).then((r) => setV(r.data)).catch((e) => setMsg({ err: true, text: e.message })), [page])
  useEffect(() => {
    if (member === undefined) return
    if (member === null) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search), { replace: true })
      return
    }
    load()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member, load])

  const keyOf = (q) => q.productCode + '-' + q.questionNo
  const post = (q, tail, body) => api(`/my/questions/${q.productCode}/${q.questionNo}${tail}`, { method: 'POST', body })
  const save = async (q, body) => {
    await post(q, '', body)
    setEditing(null)
    setMsg({ text: '문의를 고쳤습니다.' })
    await load()
  }
  const remove = async (q) => {
    if (busy || !window.confirm('문의를 삭제하시겠어요? 삭제하면 답변도 확인할 수 없습니다.')) return
    setBusy(true)
    try {
      await post(q, '/delete', {})
      setMsg({ text: '문의를 지웠습니다.' })
    } catch (e) {
      setMsg({ err: true, text: e.message })
    }
    await load()
    setBusy(false)
  }

  return (
    <MyLayout summary={v?.summary}>
      <h1 className="pt">상품 문의</h1>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {v && v.items.length === 0 && <div className="my-empty">아직 문의한 상품이 없습니다.<br />상품 상세의 상품 Q&amp;A에서 물어보실 수 있습니다.</div>}
      {v?.items.map((q) => (
        <div className="bgrp rv-mine" key={keyOf(q)}>
          <div className="row">
            <Link to={'/products/' + q.productCode} className="thumb"><div className="im"><img src={q.imageUrl} alt={q.productName} loading="lazy" /></div></Link>
            <div className="row-tx"><div className="c-brand">{q.brandNameEn}</div><Link to={`/products/${q.productCode}#qna`}>{q.productName}</Link>
              <div className="opt-tx">{q.typeLabel} · {q.createdAt.slice(0, 10)}{q.secret && ' · 비밀글'}</div>
            </div>
            <div className="row-st"><b className={q.status === 'HIDDEN' ? 'cl-warn' : undefined}>{q.status === 'HIDDEN' ? '숨김' : q.answer ? '답변 완료' : '답변 대기'}</b></div>
          </div>
          <div className="mr-body">
            {editing === keyOf(q)
              ? <QuestionForm types={v.types} value={q} submit={(body) => save(q, body)} close={() => setEditing(null)} />
              : <p className="mr-text">{q.content}</p>}
            {q.status === 'HIDDEN' && <p className="cl-warn">숨김 사유: {q.hideReason}</p>}
            {q.answer && <div className="reply"><b>{q.brandNameEn} 답변</b> <small className="sub">{q.answeredAt.slice(0, 10)}</small><p className="mr-text">{q.answer}</p></div>}
            {editing !== keyOf(q) && (
              <div className="mr-foot"><span />
                <span className="acts">
                  {q.editable && <button type="button" className="btn sm" onClick={() => setEditing(keyOf(q))}>수정</button>}
                  <button type="button" className="btn sm" disabled={busy} onClick={() => remove(q)}>삭제</button>
                </span>
              </div>
            )}
          </div>
        </div>
      ))}
      {v && v.totalPages > 1 && (
        <div className="pager">{Array.from({ length: v.totalPages }, (_, i) => i + 1).map((n) => <Link key={n} className={n === v.page ? 'on' : ''} to={'/mypage/questions?page=' + n}>{n}</Link>)}</div>
      )}
    </MyLayout>
  )
}
