import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'

const STATUS = [['', '전체'], ['ACTIVE', '게시 중'], ['HIDDEN', '숨김']]
const REASONS = ['욕설·비방', '광고·도배', '개인정보 노출', '상품과 관계없는 내용']

/** 리뷰 관리: 숨기면 상품 상세와 별점 집계에서 바로 빠지고, 작성자는 내 리뷰에서 사유를 봄 */
export default function AdminReviews() {
  const [params, setParams] = useSearchParams()
  const f = { status: params.get('status') || '', rating: params.get('rating') || '', photo: params.get('photo') || '', q: params.get('q') || '' }
  const { status, rating, photo, q } = f
  const page = Number(params.get('page')) || 1
  const [search, setSearch] = useState(q)
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)

  const load = useCallback(() => api('/admin/reviews?' + new URLSearchParams(Object.entries({ status, rating, photo, q, page }).filter(([, v]) => v)))
    .then(setData).catch((e) => setMsg({ err: true, text: e.message })), [status, rating, photo, q, page])
  useEffect(() => { load() }, [load])

  const go = (n) => { setMsg(null); setParams(Object.fromEntries(Object.entries({ ...f, ...n }).filter(([, v]) => v))) }
  /** 성공하면 true (입력 칸을 닫음) */
  const act = async (r, kind, reason) => {
    setMsg(null)
    try {
      setMsg({ text: (await api(`/admin/reviews/${r.orderNo}/${r.itemNo}/${kind}`, { method: 'POST', body: { reason } })).message })
      await load()
      return true
    } catch (e) {
      setMsg({ err: true, text: e.message })
      return false
    }
  }

  return (
    <>
      <h1 className="pt">리뷰 관리</h1>
      <div className="flt">
        <div className="chips">
          {STATUS.map(([v, l]) => <button key={v} type="button" className={'chip' + (status === v ? ' on' : '')} onClick={() => go({ status: v })}>{l}</button>)}
          <button type="button" className={'chip' + (photo ? ' on' : '')} aria-pressed={!!photo} onClick={() => go({ photo: photo ? '' : 'true' })}>포토 리뷰만</button>
        </div>
        <select className="p-brand" value={rating} onChange={(e) => go({ rating: e.target.value })} aria-label="별점 고르기">
          <option value="">별점 전체</option>
          {[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{n}점</option>)}
        </select>
        <form className="p-search ad-find" onSubmit={(e) => { e.preventDefault(); go({ q: search.trim() }) }}>
          <input className="in sm" value={search} maxLength={100} onChange={(e) => setSearch(e.target.value)} placeholder="상품 이름·코드·브랜드·주문 번호·내용" aria-label="리뷰 찾기" />
          <button type="submit" className="btn sm">찾기</button>
        </form>
      </div>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {data && (
        <section className="box pr-list">
          <p className="sub p-count">{won(data.total)}개 · {status === 'HIDDEN' ? '최근에 숨긴 순' : '최신순'}</p>
          {data.reviews.length === 0 && <p>조건에 맞는 리뷰가 없습니다.</p>}
          {data.reviews.map((r) => <Review key={r.orderNo + '-' + r.itemNo + r.status} r={r} act={act} />)}
        </section>
      )}
      {data && <Pager page={data.page} pages={data.pages} go={(n) => go({ page: n > 1 ? String(n) : '' })} />}
    </>
  )
}

function Review({ r, act }) {
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const hidden = r.status === 'HIDDEN'
  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    if (!(await act(r, hidden ? 'show' : 'hide', reason))) setBusy(false)
  }
  return (
    <article className="rv">
      <div className="rv-h">{hidden && <b className="pp-warn">숨김 </b>}<b className="star" aria-label={`별점 ${r.rating}점`}>{'★'.repeat(r.rating)}</b> {r.brandNameEn} · <a className="lnk" href={`/products/${r.productCode}#review`} target="_blank" rel="noreferrer">{r.productName}</a> ({r.option})</div>
      <div className="rv-body">{r.memberId ? <Link className="lnk" to={`/admin/members/${r.memberId}`}>{r.writer}</Link> : r.writer} · {at(r.createdAt)} · 주문 {r.orderNo}{r.helpfulCount > 0 && ` · 도움돼요 ${won(r.helpfulCount)}`}</div>
      {r.imageUrls.length > 0 && <div className="rv-ph">{r.imageUrls.map((u, i) => <a key={i} className="im" href={u} target="_blank" rel="noreferrer"><img src={u} alt={`리뷰 사진 ${i + 1}`} loading="lazy" /></a>)}</div>}
      <p className="pr-tx">{r.content}</p>
      {r.reply && <div className="reply"><b>브랜드 답글</b><p className="pr-tx">{r.reply}</p></div>}
      {hidden && <p className="pp-warn">숨김 사유: {r.hideReason} <small className="sub">{at(r.hiddenAt)} · {r.hiddenBy}</small></p>}
      {!open && <div className="p-acts"><button type="button" className="btn sm" onClick={() => setOpen(true)}>{hidden ? '다시 게시' : '숨기기'}</button></div>}
      {open && (
        <form className="ad-why" onSubmit={submit}>
          {!hidden && <div className="chips">{REASONS.map((x) => <button key={x} type="button" className={'chip' + (reason === x ? ' on' : '')} onClick={() => setReason(x)}>{x}</button>)}</div>}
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
