import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { useBrandQuery } from './PartnerApp.jsx'

const REPLY = [['', '전체'], ['N', '미답변'], ['Y', '답변함']]
const MAX = 1000

/** 리뷰 관리 (시안 partner-reviews.html): 맡은 브랜드 상품의 리뷰와 답글(리뷰마다 1개, 상품 상세에 보임) */
export default function PartnerReviews() {
  const q = useBrandQuery()
  const [params, setParams] = useSearchParams()
  const reply = params.get('reply') || ''
  const rating = params.get('rating') || ''
  const word = params.get('q') || ''
  const page = Number(params.get('page')) || 1
  const [search, setSearch] = useState(word)
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)

  const load = useCallback(() => api(q('/partner/reviews', { reply, rating, q: word, page })).then(setData).catch((e) => setError(e.message)), [q, reply, rating, word, page])
  useEffect(() => { load() }, [load])

  const go = (next) => {
    const p = new URLSearchParams()
    Object.entries({ reply, rating, q: word, ...next }).forEach(([k, v]) => { if (v) p.set(k, v) })
    setNotice(null)
    setError(null)
    setParams(p)
  }

  /** 성공하면 true (답글 칸을 닫음) */
  const act = async (path, body) => {
    setNotice(null)
    setError(null)
    try {
      setNotice((await api(path, { method: 'POST', body })).message)
      await load()
      return true
    } catch (e) {
      setError(e.message)
      return false
    }
  }

  return (
    <>
      <h1 className="pt">리뷰 관리</h1>
      <div className="flt">
        <div className="chips">
          {REPLY.map(([v, label]) => <button key={v} type="button" className={'chip' + (reply === v ? ' on' : '')} onClick={() => go({ reply: v })}>{label}{v === 'N' && data ? ` ${won(data.summary.unanswered)}` : ''}</button>)}
        </div>
        <select className="p-brand" value={rating} onChange={(e) => go({ rating: e.target.value })} aria-label="별점 고르기">
          <option value="">별점 전체</option>
          {[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{'★'.repeat(n)} {n}점</option>)}
        </select>
        <form className="p-search" onSubmit={(e) => { e.preventDefault(); go({ q: search.trim() }) }}>
          <input className="in sm" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="상품 이름 · 코드" maxLength={50} />
          <button type="submit" className="btn sm">찾기</button>
        </form>
        {data && <span className="sub">리뷰 {won(data.summary.count)}개 · 평균 별점 {data.summary.ratingAvg.toFixed(1)}</span>}
      </div>
      {notice && <div className="msg" role="status">{notice}</div>}
      {error && <div className="msg err" role="alert">{error}</div>}
      {data && (
        <section className="box pr-list">
          <p className="sub p-count">{won(data.total)}개 · 최신순</p>
          {data.reviews.length === 0 && <p>{reply === 'N' && !rating && !word ? '답글을 기다리는 리뷰가 없습니다.' : '조건에 맞는 리뷰가 없습니다.'}</p>}
          {data.reviews.map((r) => <ReviewItem key={r.orderNo + '-' + r.itemNo} r={r} act={act} />)}
        </section>
      )}
      {data && data.totalPages > 1 && (
        <div className="pager">
          {Array.from({ length: data.totalPages }, (_, i) => i + 1).map((n) => (
            <button key={n} type="button" className={n === data.page ? 'on' : ''} onClick={() => go({ page: n > 1 ? String(n) : '' })}>{n}</button>
          ))}
        </div>
      )}
    </>
  )
}

function ReviewItem({ r, act }) {
  const [editing, setEditing] = useState(false)
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const base = `/partner/reviews/${r.orderNo}/${r.itemNo}/reply`
  const open = () => { setText(r.reply?.content ?? ''); setEditing(true) }
  const run = async (path, body) => {
    setBusy(true)
    if (await act(path, body)) setEditing(false)
    setBusy(false)
  }
  return (
    <article className="rv">
      <div className="rv-h"><b aria-label={`별점 ${r.rating}점`}>{'★'.repeat(r.rating)}</b> {r.brandNameEn} · <a className="lnk" href={`/products/${r.productCode}#review`} target="_blank" rel="noreferrer">{r.productName}</a> ({r.option}) · {r.writer} · {r.createdAt.slice(0, 10)}</div>
      <div className="rv-body">{[r.body ?? '체형 비공개', r.sizeFitLabel && `사이즈 ${r.sizeFitLabel}`, r.widthFitLabel, r.helpfulCount > 0 && `도움돼요 ${r.helpfulCount}`].filter(Boolean).join(' · ')}</div>
      {r.imageUrls.length > 0 && <div className="rv-ph">{r.imageUrls.map((u, i) => <div key={i} className="im"><img src={u} alt="리뷰 사진" loading="lazy" /></div>)}</div>}
      <p className="pr-tx">{r.content}</p>
      {r.reply && !editing && (
        <div className="reply">
          <b>답글</b> <small className="sub">{r.reply.writer} · {r.reply.createdAt.slice(0, 10)}{r.reply.edited && ' · 고침'}</small>
          <p className="pr-tx">{r.reply.content}</p>
          <div className="p-acts">
            <button type="button" className="btn sm" onClick={open}>고치기</button>
            <button type="button" className="btn sm" disabled={busy} onClick={() => run(base + '/delete')}>지우기</button>
          </div>
        </div>
      )}
      {!r.reply && !editing && <div className="p-acts"><button type="button" className="btn sm blk" onClick={open}>답글 쓰기</button></div>}
      {editing && (
        <form onSubmit={(e) => { e.preventDefault(); run(base, { content: text }) }}>
          <textarea className="ta" rows={3} maxLength={MAX} value={text} onChange={(e) => setText(e.target.value)} placeholder="고객에게 보이는 답글" aria-label="답글" autoFocus />
          <div className="p-acts">
            <button type="submit" className="btn sm blk" disabled={busy || !text.trim()}>{r.reply ? '저장' : '등록'}</button>
            <button type="button" className="btn sm" onClick={() => setEditing(false)}>닫기</button>
            <small className="sub">{won(text.length)} / {won(MAX)}자</small>
          </div>
        </form>
      )}
    </article>
  )
}
