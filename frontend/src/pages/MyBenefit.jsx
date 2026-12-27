import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import MyLayout from '../components/MyLayout.jsx'
import ProductCard from '../components/ProductCard.jsx'

// 찜 · 재입고 알림 · 쿠폰 · 포인트 (/mypage/benefit?tab=like|brand|restock|coupon|point): 화면 시안 mypage-benefit.html 그대로
const TABS = [['like', '찜한 상품'], ['brand', '찜한 브랜드'], ['restock', '재입고 알림'], ['coupon', '쿠폰'], ['point', '포인트']]
const day = (s) => (s ? s.slice(0, 10) : '')
const time = (s) => (s ? s.slice(0, 16).replace('T', ' ') : '')
const COUPON_TYPE = { PRODUCT: '상품 쿠폰', CART: '장바구니 쿠폰', SHIPPING: '배송비 쿠폰' }
const COUPON_STATE = { USABLE: '사용 가능', USED: '사용 완료', EXPIRED: '기간 만료', REVOKED: '회수' }

export default function MyBenefit() {
  const { member, setCredits } = useApp()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  const [d, setD] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(null)
  const tab = TABS.some(([k]) => k === params.get('tab')) ? params.get('tab') : 'like'
  useTitle('찜 · 쿠폰 · 포인트')

  const load = () => api('/my/benefit').then((r) => { setD(r.data); setCredits(r.photoCredits) }).catch((e) => setError(e.message))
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
  if (!d) return <MyLayout />
  const go = (k) => { setMsg(null); setParams(k === 'like' ? {} : { tab: k }, { replace: true }) }
  const count = { like: d.likes.length, brand: d.brands.length, restock: d.alerts.filter((a) => !a.row.notifiedAt).length,
    coupon: d.coupons.filter((c) => c.state === 'USABLE').length, point: null }
  /** 고친 뒤 화면 전체를 다시 받음 (요약의 포인트·쿠폰 수도 같이) */
  const act = async (run, okText) => {
    setMsg(null)
    try {
      await run()
      if (okText) setMsg({ ok: true, text: okText })
      await load()
    } catch (e) {
      setMsg({ ok: false, text: e.message })
    }
  }
  const props = { d, setD, act }

  return (
    <MyLayout summary={d.summary}>
      <h1 className="pt">찜 · 재입고 알림 · 쿠폰 · 포인트</h1>
      <div className="auth-tabs l my-tabs" role="tablist">
        {TABS.map(([k, label]) => (
          <button key={k} type="button" role="tab" aria-selected={tab === k} className={'at' + (tab === k ? ' on' : '')} onClick={() => go(k)}>
            {label}{count[k] > 0 && <small> {count[k]}</small>}</button>
        ))}
      </div>
      {msg && <div className={'msg' + (msg.ok ? '' : ' err')} role={msg.ok ? 'status' : 'alert'}>{msg.text}</div>}
      {tab === 'like' && <LikeTab {...props} />}
      {tab === 'brand' && <BrandTab {...props} />}
      {tab === 'restock' && <RestockTab {...props} />}
      {tab === 'coupon' && <CouponTab {...props} />}
      {tab === 'point' && <PointTab {...props} />}
    </MyLayout>
  )
}

// ================================================================ 찜한 상품

function LikeTab({ d }) {
  if (d.likes.length === 0) return <div className="t-pane on"><p className="sub">찜한 상품이 없습니다. 상품 사진의 하트를 눌러 찜해 보세요.</p><Link className="btn" to="/products">상품 보러 가기</Link></div>
  return (
    <div className="t-pane on">
      <div className="grid g4 my-likes">{d.likes.map((p) => (
        <div key={p.productCode} className={'my-like' + (p.saleState !== 'ON_SALE' ? ' off' : '')}>
          {p.saleState === 'HIDDEN' ? <HiddenCard p={p} /> : <ProductCard p={p} />}
          <div className="c-meta lk-note">찜할 때 {won(p.likedPrice)}원 · {p.priceDrop > 0 ? <b className="drop">{won(p.priceDrop)}원 내림</b> : '가격 변동 없음'}
            {p.saleState === 'ENDED' && <b className="cl-warn"> · 판매 종료</b>}
            {p.saleState === 'HIDDEN' && <b className="cl-warn"> · 지금 판매하지 않음</b>}
            {p.saleState === 'ON_SALE' && p.soldOut && <b className="cl-warn"> · 품절</b>}</div>
        </div>
      ))}</div>
      <p className="sub">찜 당시 판매가를 저장해 두고 가격이 내리면 표시합니다. 하트를 다시 누르면 찜이 풀리고, 목록은 다음에 열 때 정리됩니다.</p>
    </div>
  )
}

/** 판매 중지·검수 전이 된 상품: 상세를 열 수 없어 링크 없이, 하트로 찜 해제만 */
function HiddenCard({ p }) {
  const [liked, setLiked] = useState(true)
  const toggle = async () => {
    try {
      const r = await api(`/products/${p.productCode}/like`, { method: 'POST', body: { liked: !liked } })
      setLiked(r.liked)
    } catch (e) {
      window.alert(e.message)
    }
  }
  return (
    <div className="card">
      <div className="im" style={{ background: p.bgColor }}><img src={p.imageUrl} alt={p.productName} loading="lazy" /></div>
      <button type="button" className={'like on-img' + (liked ? ' on' : '')} onClick={toggle} aria-pressed={liked} aria-label={liked ? '찜 해제' : '찜하기'}><i></i></button>
      <div className="c-brand">{p.brandNameEn}</div>
      <div className="c-name">{p.productName}</div>
      <div className="c-price"><b>{won(p.salePrice)}</b></div>
    </div>
  )
}

// ================================================================ 찜한 브랜드

function BrandTab({ d, setD }) {
  const [busy, setBusy] = useState(null)
  if (d.brands.length === 0) return <div className="t-pane on"><p className="sub">찜한 브랜드가 없습니다.</p></div>
  // 해제해도 목록에서 바로 빼지 않고 하트만 비움 (실수로 누른 것을 다시 누를 수 있게)
  const toggle = async (b) => {
    if (busy) return
    setBusy(b.brandId)
    try {
      const r = await api(`/brands/${b.brandId}/like`, { method: 'POST', body: { liked: !(b.liked ?? true) } })
      setD((old) => ({ ...old, brands: old.brands.map((x) => x.brandId === b.brandId ? { ...x, liked: r.liked, likeCount: r.likeCount } : x) }))
    } catch (e) {
      window.alert(e.message)
    } finally {
      setBusy(null)
    }
  }
  return (
    <div className="t-pane on">
      <div className="brands b3">{d.brands.map((b) => {
        const liked = b.liked ?? true
        return (
          <div key={b.brandId} className={'brand-tile' + (b.status !== 'ACTIVE' ? ' off' : '')}>
            <Link to={'/brands/' + b.brandId}><b>{b.brandNameEn}</b><span>{b.brandNameKo}{b.status === 'ACTIVE' ? ` · 상품 ${b.productCount}` : b.status === 'PAUSED' ? ' · 일시 중지' : ' · 퇴점'}</span></Link>
            <button type="button" className={'like' + (liked ? ' on' : '')} onClick={() => toggle(b)} disabled={busy === b.brandId}
              aria-pressed={liked} aria-label={liked ? '찜 해제' : '찜하기'}><i></i><span>{b.likeCount}</span></button>
          </div>
        )
      })}</div>
      <p className="sub">찜한 브랜드의 새 상품 소식을 받을 수 있습니다(찜 알림 설정).</p>
    </div>
  )
}

// ================================================================ 재입고 알림

function RestockTab({ d, act }) {
  if (d.alerts.length === 0) return <div className="t-pane on"><p className="sub">신청한 재입고 알림이 없습니다. 상품 상세에서 품절 사이즈를 누르면 신청할 수 있습니다.</p></div>
  const set = (r, on) => act(() => api(`/products/${r.productCode}/restock-alert`, { method: 'POST', body: { optionNo: r.optionNo, on } }),
    on ? '재입고 알림을 다시 신청했습니다.' : '재입고 알림을 취소했습니다.')
  return (
    <div className="t-pane on">
      {d.alerts.map(({ row: r, imageUrl }) => {
        const open = r.saleState !== 'HIDDEN'
        const thumb = <div className="im" style={{ background: 'var(--surface)' }}><img src={imageUrl} alt={r.productName} loading="lazy" /></div>
        return (
          <div className="row" key={r.productCode + '-' + r.optionNo}>
            {open ? <Link to={'/products/' + r.productCode} className="thumb">{thumb}</Link> : <div className="thumb">{thumb}</div>}
            <div className="row-tx"><div className="c-brand">{r.brandNameEn}</div>
              {open ? <Link to={'/products/' + r.productCode}>{r.productName}</Link> : <span>{r.productName}</span>}
              <div className="opt-tx">{r.brandColorName} / {r.sizeLabel} · 신청 {day(r.createdAt)}</div></div>
            <div className="row-st">
              {r.notifiedAt ? <>
                <b>알림 보냄</b><br /><small>{time(r.notifiedAt)} 재입고{r.stockQty > 0 ? ` · 지금 재고 ${r.stockQty}개` : ' · 다시 품절'}</small><br />
                {r.stockQty === 0 && r.saleState === 'ON_SALE' && r.optionStatus === 'ACTIVE' && <button type="button" className="btn sm" onClick={() => set(r, true)}>다시 신청</button>}
                {' '}<button type="button" className="lnk" onClick={() => set(r, false)}>지우기</button>
              </> : <>
                <b>대기 중</b><br /><small>{r.saleState === 'ENDED' ? '판매가 끝난 상품입니다' : r.saleState === 'HIDDEN' ? '지금 판매하지 않는 상품입니다' : '다시 들어오면 한 번 알려 드려요'}</small><br />
                <button type="button" className="btn sm" onClick={() => set(r, false)}>알림 취소</button>
              </>}
            </div>
          </div>
        )
      })}
      <p className="sub">품절 옵션에만 신청할 수 있고, 재고가 0에서 다시 생기면 한 번 알려 드립니다(연습용: 문자·푸시 대신 발송 시각만 기록). 보낸 알림은 90일 뒤 지워집니다.</p>
    </div>
  )
}

// ================================================================ 쿠폰

function CouponTab({ d, act }) {
  const [code, setCode] = useState('')
  const [view, setView] = useState('mine') // mine | ended
  const usable = d.coupons.filter((c) => c.state === 'USABLE')
  const ended = d.coupons.filter((c) => c.state !== 'USABLE')
  const register = async (e) => {
    e.preventDefault()
    await act(() => api('/my/coupons/register', { method: 'POST', body: { promoCode: code } }).then((r) => { setCode(''); return r }), '쿠폰을 등록했습니다.')
  }
  const list = view === 'mine' ? usable : ended
  return (
    <div className="t-pane on">
      <form className="cp-in my-promo" onSubmit={register}>
        <input className="in" placeholder="쿠폰 번호 입력" maxLength={30} value={code} onChange={(e) => setCode(e.target.value)} aria-label="쿠폰 번호" />
        <button type="submit" className="btn" disabled={!code.trim()}>등록</button>
      </form>

      {d.offers.length > 0 && (
        <section className="my-sec">
          <h3>받을 수 있는 쿠폰 <small>받은 날부터 쓸 수 있고, 주문서에서 고릅니다</small></h3>
          <div className="cps">{d.offers.map((o) => (
            <div key={o.couponCode} className={'cpn' + (o.state === 'AVAILABLE' ? '' : ' off')}>
              <b>{o.discountText}</b><span>{o.couponName}{o.brandNameEn && <small> · {o.brandNameEn}</small>}</span>
              <small>{COUPON_TYPE[o.couponType]}{o.minOrderAmount > 0 && ` · ${won(o.minOrderAmount)}원 이상`}{o.issueEndAt && ` · ${day(o.issueEndAt)}까지 받기`}{o.expiresAt && ` · 받으면 ${day(o.expiresAt)}까지 사용`}</small>
              {o.state === 'AVAILABLE'
                ? <button type="button" className="btn sm blk cp-get" onClick={() => act(() => api(`/coupons/${o.couponCode}/download`, { method: 'POST' }), `${o.couponName} 쿠폰을 받았습니다.`)}>받기</button>
                : <em>{o.state === 'DOWNLOADED' ? '받음' : o.state === 'SOLD_OUT' ? '소진' : `${o.gradeCode} 등급 전용`}</em>}
            </div>
          ))}</div>
        </section>
      )}

      <section className="my-sec">
        <div className="chips my-cp-tabs">
          <button type="button" className={'chip' + (view === 'mine' ? ' on' : '')} onClick={() => setView('mine')}>쓸 수 있는 쿠폰 {usable.length}</button>
          <button type="button" className={'chip' + (view === 'ended' ? ' on' : '')} onClick={() => setView('ended')}>지난 쿠폰 {ended.length}</button>
        </div>
        {list.length === 0 ? <p className="sub">{view === 'mine' ? '쓸 수 있는 쿠폰이 없습니다.' : '지난 쿠폰이 없습니다.'}</p> : (
          <div className="cps">{list.map((c) => (
            <div key={c.memberCouponNo} className={'cpn' + (c.state === 'USABLE' ? '' : ' off')}>
              <b>{c.discountText}</b><span>{c.couponName}{c.brandNameEn && <small> · {c.brandNameEn}</small>}</span>
              <small>{COUPON_TYPE[c.couponType]}{c.minOrderAmount > 0 && ` · ${won(c.minOrderAmount)}원 이상`} · ~{day(c.expiresAt)}</small>
              {c.state === 'USED' && <small>{day(c.usedAt)} 사용{c.orderNo && <> · <Link to={'/mypage/orders/' + c.orderNo}>주문 {c.orderNo}</Link></>}</small>}
              <em>{COUPON_STATE[c.state]}</em>
            </div>
          ))}</div>
        )}
      </section>
    </div>
  )
}

// ================================================================ 포인트

function PointTab({ d, setD }) {
  const pt = d.points
  const page = async (n) => {
    try {
      const r = await api('/my/benefit/points?page=' + n)
      setD((old) => ({ ...old, points: r }))
    } catch (e) {
      window.alert(e.message)
    }
  }
  return (
    <div className="t-pane on">
      <div className="pt-bal"><span>사용 가능 포인트</span><b>{won(pt.balance)}P</b><small>{pt.expiringDays}일 안에 소멸 예정 {won(pt.expiringSoon)}P</small></div>
      {pt.rows.length === 0 ? <p className="sub">포인트 내역이 없습니다.</p> : (
        <div className="tb-scroll"><table className="tb my-pt">
          <thead><tr><th>일시</th><th>내용</th><th className="r">변경</th><th className="r">잔액</th><th>남은 포인트 · 만료</th></tr></thead>
          <tbody>{pt.rows.map((r) => (
            <tr key={r.historyNo}>
              <td>{time(r.createdAt)}</td>
              <td>{r.changeName}{r.reason && ` · ${r.reason}`}{r.orderNo && <><br /><small><Link to={'/mypage/orders/' + r.orderNo}>{r.orderNo}</Link></small></>}</td>
              <td className={'r' + (r.changePoint < 0 ? ' minus' : '')}>{r.changePoint > 0 ? '+' : ''}{won(r.changePoint)}</td>
              <td className="r">{won(r.afterBalance)}</td>
              <td>{r.expiresAt ? `${won(r.remainingPoint)}P · ${day(r.expiresAt)}` : '-'}</td>
            </tr>
          ))}</tbody>
        </table></div>
      )}
      {pt.totalPages > 1 && (
        <div className="pager">
          {Array.from({ length: pt.totalPages }, (_, i) => i + 1).map((n) => (
            <button key={n} type="button" className={n === pt.page ? 'on' : undefined} onClick={() => page(n)}>{n}</button>
          ))}
        </div>
      )}
      <p className="sub">적립 후 1년이 지나면 소멸하고, 만료가 빠른 적립분부터 씁니다. 주문서에서 100원 이상 남기고 쓸 수 있습니다.</p>
    </div>
  )
}
