import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import MyLayout from '../components/MyLayout.jsx'

// 내 리뷰 (/mypage/reviews?tab=written): 작성 가능한 리뷰(구매 확정 + 배송 완료 후 90일 안) / 내가 쓴 리뷰(고치기·지우기)
const day = (s) => (s ? s.slice(0, 10) : '')
const stars = (n) => '★'.repeat(n) + '☆'.repeat(5 - n)

function ItemRow({ i, children }) {
  return (
    <div className="row">
      <Link to={'/products/' + i.productCode} className="thumb"><div className="im"><img src={i.imageUrl} alt={i.productName} loading="lazy" /></div></Link>
      <div className="row-tx"><div className="c-brand">{i.brandNameEn}</div><Link to={'/products/' + i.productCode}>{i.productName}</Link>
        <div className="opt-tx">{i.option} · {i.quantity}개 · <Link className="lnk" to={'/mypage/orders/' + i.orderNo}>{i.orderNo}</Link></div>
      </div>
      {children}
    </div>
  )
}

export default function MyReviews() {
  const { member, setCredits } = useApp()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  const [v, setV] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(location.state?.message ? { ok: true, text: location.state.message, productCode: location.state.productCode } : null)
  const [busy, setBusy] = useState(false)
  const tab = params.get('tab') === 'written' ? 'written' : 'writable'
  useTitle('내 리뷰')

  const load = useCallback(() => api('/my/reviews').then((r) => { setV(r.data); setCredits(r.photoCredits) }).catch((e) => setError(e.message)), [setCredits])
  useEffect(() => {
    if (member === undefined) return
    if (member === null) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search), { replace: true })
      return
    }
    load()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member])

  if (error) return <MyLayout><div className="msg err" role="alert">{error}</div></MyLayout>
  if (!v) return <MyLayout />

  const remove = async (w) => {
    if (busy || !window.confirm('리뷰를 삭제하시겠어요?\n삭제한 리뷰는 다시 작성할 수 없으며, 리뷰 작성으로 적립된 포인트는 회수됩니다.')) return
    setBusy(true)
    try {
      await api(`/my/reviews/${w.item.orderNo}/${w.item.itemNo}/delete`, { method: 'POST', body: {} })
      setMsg({ ok: true, text: '리뷰를 지웠습니다.' })
      await load()
    } catch (e) {
      setMsg({ ok: false, text: e.message })
    } finally {
      setBusy(false)
    }
  }

  return (
    <MyLayout summary={v.summary}>
      <h1 className="pt">내 리뷰</h1>
      <div className="chips rv-tabs">
        <Link className={'chip' + (tab === 'writable' ? ' on' : '')} to="/mypage/reviews">작성 가능한 리뷰 {v.writable.length}</Link>
        <Link className={'chip' + (tab === 'written' ? ' on' : '')} to="/mypage/reviews?tab=written">내가 쓴 리뷰 {v.written.length}</Link>
      </div>
      {msg && (
        <div className={'msg' + (msg.ok ? '' : ' err')} role="status">{msg.text}
          {msg.productCode && <> <Link className="lnk" to={`/products/${msg.productCode}#review`}>상품 상세에서 보기</Link></>}
        </div>
      )}

      {tab === 'writable' ? (
        <>
          {v.writable.length === 0 && <div className="my-empty">작성 가능한 리뷰가 없습니다.<br />구매 확정한 상품은 배송 완료일로부터 90일 이내에 리뷰를 작성할 수 있습니다.</div>}
          {v.writable.length > 0 && (
            <div className="bgrp">
              {v.writable.map((w) => (
                <ItemRow key={w.item.orderNo + '-' + w.item.itemNo} i={w.item}>
                  <div className="row-st"><small>{day(w.deadline)}까지</small>
                    <div className="acts"><Link className="btn sm blk" to={`/mypage/reviews/write?order=${w.item.orderNo}&item=${w.item.itemNo}`}>리뷰 쓰기</Link></div>
                  </div>
                  <div className="row-pr"><b>{won(w.item.amount)}원</b></div>
                </ItemRow>
              ))}
            </div>
          )}
        </>
      ) : (
        <>
          {v.written.length === 0 && <div className="my-empty">아직 쓴 리뷰가 없습니다.</div>}
          {v.written.map((w) => (
            <div className="bgrp rv-mine" key={w.item.orderNo + '-' + w.item.itemNo}>
              <ItemRow i={w.item}>
                <div className="row-st"><b className={w.status === 'HIDDEN' ? 'cl-warn' : undefined}>{w.statusText}</b><br /><small>{day(w.createdAt)}{w.edited && ' · 고침'}</small></div>
                <div className="row-pr" />
              </ItemRow>
              <div className="mr-body">
                <div className="mr-head"><span className="star" aria-label={w.rating + '점'}>{stars(w.rating)}</span>
                  {w.sizeFitLabel && <span>{w.sizeFitLabel}</span>}{w.widthFitLabel && <span>{w.widthFitLabel}</span>}
                  {w.body && <span className="sub">{w.body}{!w.bodyPublic && ' (비공개)'}</span>}
                </div>
                <p className="mr-text">{w.content}</p>
                {w.imageUrls.length > 0 && <div className="ups">{w.imageUrls.map((u, k) => <div className="up" key={k}><div className="im"><img src={u} alt="리뷰 사진" loading="lazy" /></div></div>)}</div>}
                {w.status === 'HIDDEN' && w.hideReason && <p className="cl-warn">숨김 사유: {w.hideReason}</p>}
                <div className="mr-foot"><span className="sub">도움돼요 {won(w.helpfulCount)}</span>
                  <span className="acts">
                    {w.status === 'ACTIVE' && <Link className="btn sm" to={`/mypage/reviews/write?order=${w.item.orderNo}&item=${w.item.itemNo}`}>수정</Link>}
                    <button type="button" className="btn sm" disabled={busy} onClick={() => remove(w)}>삭제</button>
                  </span>
                </div>
              </div>
            </div>
          ))}
        </>
      )}
    </MyLayout>
  )
}
