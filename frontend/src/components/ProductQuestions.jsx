import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../api.js'
import QuestionForm from './QuestionForm.jsx'

/** 상품 상세의 상품 Q&A. 다른 사람의 비밀글은 서버가 내용을 보내지 않음(content가 null) */
export default function ProductQuestions({ productCode, member, onCount }) {
  const [type, setType] = useState('')
  const [page, setPage] = useState(1)
  const [data, setData] = useState(null)
  const [writing, setWriting] = useState(false)
  const [msg, setMsg] = useState(null)

  const load = useCallback((p = page, t = type) => api(`/products/${productCode}/questions?page=${p}${t && '&type=' + t}`)
    .then((d) => { setData(d); onCount(d.count) }).catch((e) => setMsg({ err: true, text: e.message })), [productCode, page, type, onCount])
  // 로그인하거나 로그아웃하면 내 비밀글이 보이고 가려지게 다시 받음
  useEffect(() => { load() }, [load, member?.memberId])

  const submit = async (body) => {
    await api(`/products/${productCode}/questions`, { method: 'POST', body })
    setWriting(false)
    setMsg({ text: '문의가 등록되었습니다. 답변은 마이페이지의 상품 문의에서도 확인할 수 있습니다.' })
    if (page === 1 && !type) load()
    else { setPage(1); setType('') }
  }

  return (
    <section className="pd-sec" id="qna"><h3>상품 Q&amp;A <small>{data ? won(data.count) : 0}개</small></h3>
      <div className="qa-bar">
        <div className="chips">
          {[{ code: '', label: '전체' }, ...(data?.types ?? [])].map((t) => (
            <button key={t.code} type="button" className={'chip' + (type === t.code ? ' on' : '')} aria-pressed={type === t.code} onClick={() => { setType(t.code); setPage(1) }}>{t.label}</button>
          ))}
        </div>
        {member
          ? <button type="button" className="btn sm blk" aria-expanded={writing} onClick={() => { setWriting(!writing); setMsg(null) }}>{writing ? '닫기' : '문의하기'}</button>
          : <Link className="btn sm blk" to={'/login?redirect=' + encodeURIComponent(`/products/${productCode}#qna`)}>로그인하고 문의하기</Link>}
      </div>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {writing && data && member && <QuestionForm types={data.types} submit={submit} close={() => setWriting(false)} />}
      {data && data.items.length === 0 && <p className="rv-none on">{data.count === 0 ? '아직 문의가 없습니다.' : '이 유형의 문의가 없습니다.'}</p>}
      {data?.items.map((q) => (
        <article className="qa" key={q.questionNo}>
          <div className="qa-h"><b className={q.answered ? 'qa-ok' : undefined}>{q.answered ? '답변 완료' : '답변 대기'}</b><span>{q.typeLabel}</span><span>{q.writer}{q.mine && ' (나)'}</span><span>{q.createdAt.slice(0, 10)}</span>{q.secret && q.content && <span>비밀글</span>}</div>
          {q.content ? <p className="qa-tx">{q.content}</p> : <p className="qa-tx lock">비밀글입니다.</p>}
          {q.answer && <div className="reply"><b>브랜드 답변</b> <small className="sub">{q.answeredAt.slice(0, 10)}</small><p>{q.answer}</p></div>}
        </article>
      ))}
      {data && data.totalPages > 1 && (
        <div className="pager">
          {Array.from({ length: data.totalPages }, (_, i) => i + 1).map((n) => <button key={n} type="button" className={n === data.page ? 'on' : ''} onClick={() => setPage(n)}>{n}</button>)}
        </div>
      )}
    </section>
  )
}
