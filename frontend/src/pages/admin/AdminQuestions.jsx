import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'

const STATUS = [['', '전체'], ['ACTIVE', '게시 중'], ['HIDDEN', '숨김']]
const REASONS = ['욕설·비방', '광고·도배', '개인정보 노출', '상품과 관계없는 내용']

/** 상품 문의 관리: 숨기면 상품 상세와 브랜드의 문의 목록에서 빠지고, 작성자는 내 문의에서 사유를 봄 */
export default function AdminQuestions() {
  const [params, setParams] = useSearchParams()
  const f = { status: params.get('status') || '', type: params.get('type') || '', q: params.get('q') || '' }
  const { status, type, q } = f
  const page = Number(params.get('page')) || 1
  const [search, setSearch] = useState(q)
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)

  const load = useCallback(() => api('/admin/questions?' + new URLSearchParams(Object.entries({ status, type, q, page }).filter(([, v]) => v)))
    .then(setData).catch((e) => setMsg({ err: true, text: e.message })), [status, type, q, page])
  useEffect(() => { load() }, [load])

  const go = (n) => { setMsg(null); setParams(Object.fromEntries(Object.entries({ ...f, ...n }).filter(([, v]) => v))) }
  /** 성공하면 true (입력 칸을 닫음) */
  const act = async (x, kind, reason) => {
    setMsg(null)
    try {
      setMsg({ text: (await api(`/admin/questions/${x.productCode}/${x.questionNo}/${kind}`, { method: 'POST', body: { reason } })).message })
      await load()
      return true
    } catch (e) {
      setMsg({ err: true, text: e.message })
      return false
    }
  }

  return (
    <>
      <h1 className="pt">상품 문의 관리</h1>
      <div className="flt">
        <div className="chips">
          {STATUS.map(([v, l]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v })}>{l}</button>)}
        </div>
        <select className="p-brand" value={type} onChange={(e) => go({ type: e.target.value })} aria-label="문의 유형 고르기">
          <option value="">유형 전체</option>
          {data?.types.map((t) => <option key={t.code} value={t.code}>{t.label}</option>)}
        </select>
        <form className="p-search ad-find" onSubmit={(e) => { e.preventDefault(); go({ q: search.trim() }) }}>
          <input className="in sm" value={search} maxLength={100} onChange={(e) => setSearch(e.target.value)} placeholder="상품 이름·코드·브랜드·내용" aria-label="문의 찾기" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
      </div>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {data && (
        <section className="box pr-list">
          <p className="sub p-count">{won(data.total)}개 · {status === 'HIDDEN' ? '최근에 숨긴 순' : '최신순'}</p>
          {data.questions.length === 0 && <p>조건에 맞는 문의가 없습니다.</p>}
          {data.questions.map((x) => <Question key={x.productCode + '-' + x.questionNo + x.status} x={x} act={act} />)}
        </section>
      )}
      {data && <Pager page={data.page} pages={data.pages} go={(n) => go({ page: n > 1 ? String(n) : '' })} />}
    </>
  )
}

function Question({ x, act }) {
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const hidden = x.status === 'HIDDEN'
  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    if (!(await act(x, hidden ? 'show' : 'hide', reason))) setBusy(false)
  }
  return (
    <article className="rv">
      <div className="rv-h">{hidden && <b className="pp-warn">숨김 </b>}<b className="qa-type">{x.typeLabel}</b> {x.brandNameEn} · <a className="lnk" href={`/products/${x.productCode}#qna`} target="_blank" rel="noreferrer">{x.productName}</a></div>
      <div className="rv-body">{x.memberId ? <Link className="lnk" to={`/admin/members/${x.memberId}`}>{x.writer}</Link> : x.writer} · {at(x.createdAt)}{x.secret && ' · 비밀글'}</div>
      <p className="pr-tx">{x.content}</p>
      {x.answer && <div className="reply"><b>브랜드 답변</b><p className="pr-tx">{x.answer}</p></div>}
      {hidden && <p className="pp-warn">숨김 사유: {x.hideReason} <small className="sub">{at(x.hiddenAt)} · {x.hiddenBy}</small></p>}
      {!open && <div className="p-acts"><button type="button" className="btn sm" onClick={() => setOpen(true)}>{hidden ? '다시 게시' : '숨기기'}</button></div>}
      {open && (
        <form className="ad-why" onSubmit={submit}>
          {!hidden && <div className="chips">{REASONS.map((r) => <button key={r} type="button" className={'chip' + (reason === r ? ' on' : '')} onClick={() => setReason(r)}>{r}</button>)}</div>}
          <input className="in" value={reason} maxLength={200} onChange={(e) => setReason(e.target.value)} placeholder={hidden ? '다시 게시하는 사유 (접속 기록에 남음)' : '숨김 사유 (작성자에게 보임)'} aria-label="사유" autoFocus />
          <div className="p-acts">
            <button type="submit" className="btn sm blk" disabled={busy || !reason.trim()}>{hidden ? '다시 게시' : '숨기기'}</button>
            <button type="button" className="btn sm" onClick={() => setOpen(false)}>닫기</button>
          </div>
        </form>
      )}
    </article>
  )
}
