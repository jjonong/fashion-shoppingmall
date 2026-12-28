import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { useBrandQuery } from './PartnerApp.jsx'

const REPLY = [['', '전체'], ['N', '미답변'], ['Y', '답변함']]
const MAX = 1000

/** 상품 문의 관리: 맡은 브랜드 상품의 문의(비밀글 포함)와 답변(문의마다 1개, 상품 상세에 보임) */
export default function PartnerQuestions() {
  const query = useBrandQuery()
  const [params, setParams] = useSearchParams()
  const reply = params.get('reply') || ''
  const type = params.get('type') || ''
  const q = params.get('q') || ''
  const page = Number(params.get('page')) || 1
  const [search, setSearch] = useState(q)
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)

  const load = useCallback(() => api(query('/partner/questions', { reply, type, q, page })).then(setData).catch((e) => setMsg({ err: true, text: e.message })), [query, reply, type, q, page])
  useEffect(() => { load() }, [load])

  const go = (next) => { setMsg(null); setParams(Object.fromEntries(Object.entries({ reply, type, q, ...next }).filter(([, v]) => v))) }
  /** 성공하면 true (답변 칸을 닫음) */
  const act = async (path, body) => {
    setMsg(null)
    try {
      setMsg({ text: (await api(path, { method: 'POST', body })).message })
      await load()
      return true
    } catch (e) {
      setMsg({ err: true, text: e.message })
      return false
    }
  }

  return (
    <>
      <h1 className="pt">상품 문의</h1>
      <div className="flt">
        <div className="chips">
          {REPLY.map(([v, label]) => <button key={v} type="button" className={'chip' + (reply === v ? ' on' : '')} onClick={() => go({ reply: v })}>{label}{v === 'N' && data ? ` ${won(data.summary.unanswered)}` : ''}</button>)}
        </div>
        <select className="p-brand" value={type} onChange={(e) => go({ type: e.target.value })} aria-label="문의 유형 고르기">
          <option value="">유형 전체</option>
          {data?.types.map((t) => <option key={t.code} value={t.code}>{t.label}</option>)}
        </select>
        <form className="p-search" onSubmit={(e) => { e.preventDefault(); go({ q: search.trim() }) }}>
          <input className="in sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="상품 이름 · 코드 · 내용" maxLength={50} aria-label="문의 찾기" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
      </div>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {data && (
        <section className="box pr-list">
          <p className="sub p-count">{won(data.total)}개 · {reply ? '최신순' : '미답변 먼저'}</p>
          {data.questions.length === 0 && <p>{reply === 'N' && !type && !q ? '답변을 기다리는 문의가 없습니다.' : '조건에 맞는 문의가 없습니다.'}</p>}
          {data.questions.map((x) => <Question key={x.productCode + '-' + x.questionNo} x={x} act={act} />)}
        </section>
      )}
      {data && data.totalPages > 1 && (
        <div className="pager">
          {Array.from({ length: data.totalPages }, (_, i) => i + 1).map((n) => <button key={n} type="button" className={n === data.page ? 'on' : ''} onClick={() => go({ page: n > 1 ? String(n) : '' })}>{n}</button>)}
        </div>
      )}
    </>
  )
}

function Question({ x, act }) {
  const [editing, setEditing] = useState(false)
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const base = `/partner/questions/${x.productCode}/${x.questionNo}/answer`
  const open = () => { setText(x.answer?.content ?? ''); setEditing(true) }
  const run = async (path, body) => {
    setBusy(true)
    if (await act(path, body)) setEditing(false)
    setBusy(false)
  }
  return (
    <article className="rv">
      <div className="rv-h"><b className="qa-type">{x.typeLabel}</b> {x.brandNameEn} · <a className="lnk" href={`/products/${x.productCode}#qna`} target="_blank" rel="noreferrer">{x.productName}</a> · {x.writer} · {x.createdAt.slice(0, 10)}{x.secret && ' · 비밀글'}</div>
      <p className="pr-tx">{x.content}</p>
      {x.answer && !editing && (
        <div className="reply">
          <b>답변</b> <small className="sub">{x.answer.writer} · {x.answer.createdAt.slice(0, 10)}{x.answer.edited && ' · 고침'}</small>
          <p className="pr-tx">{x.answer.content}</p>
          <div className="p-acts">
            <button type="button" className="btn sm" onClick={open}>고치기</button>
            <button type="button" className="btn sm" disabled={busy} onClick={() => run(base + '/delete')}>지우기</button>
          </div>
        </div>
      )}
      {!x.answer && !editing && <div className="p-acts"><button type="button" className="btn sm blk" onClick={open}>답변 쓰기</button></div>}
      {editing && (
        <form onSubmit={(e) => { e.preventDefault(); run(base, { content: text }) }}>
          <textarea className="ta" rows={3} maxLength={MAX} value={text} onChange={(e) => setText(e.target.value)} placeholder={x.secret ? '문의한 고객에게만 보이는 답변' : '모든 고객에게 보이는 답변'} aria-label="답변" autoFocus />
          <div className="p-acts">
            <button type="submit" className="btn sm blk" disabled={busy || !text.trim()}>{x.answer ? '저장' : '등록'}</button>
            <button type="button" className="btn sm" onClick={() => setEditing(false)}>닫기</button>
            <small className="sub">{won(text.length)} / {won(MAX)}자</small>
          </div>
        </form>
      )}
    </article>
  )
}
