import { Fragment, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { addRecent } from '../recent.js'
import { api, rating, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import { addGuestLines } from '../guestCart.js'
import ProductQuestions from '../components/ProductQuestions.jsx'
import ProductTabs from '../components/ProductTabs.jsx'
import RelatedProducts from '../components/RelatedProducts.jsx'
import ReviewSummary from '../components/ReviewSummary.jsx'
import QtyBox from '../components/QtyBox.jsx'
import NotFound from './NotFound.jsx'

/**
 * 상품 상세. 갤러리·컬러·사이즈 선택은 화면 안에서 바로 바뀌고(서버에 다시 묻지 않음),
 * 컬러를 고른 뒤 사이즈를 누를 때마다 고른 옵션 줄이 생겨 줄마다 수량을 정하고 한 번에 장바구니에 담음,
 * 리뷰 거르기(포토 리뷰·나와 비슷한 체형)는 주소 ?photo=Y&similar=Y로 서버가 SQL로 거름.
 */
/** 한 번에 담을 수 있는 최대 수량 (재고가 더 적으면 재고까지) */
const MAX_QTY = 10

/** 옵션이 하나뿐(FREE 등)이고 살 수 있으면 처음부터 그 줄을 골라 둠: 바로 담을 수 있게 */
function firstLines(data) {
  const onSale = data.cells.filter((c) => c.onSale)
  return data.cells.length === 1 && onSale.length === 1 ? [{ optionNo: onSale[0].optionNo, qty: 1 }] : []
}

export default function ProductDetail() {
  const { productCode } = useParams()
  const [params] = useSearchParams()
  const photo = params.get('photo') === 'Y'
  const similar = params.get('similar') === 'Y'
  const { member, setCredits, setCartCount } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [v, setV] = useState(null)
  const [pressing, setPressing] = useState(null) // 찜·도움돼요를 서버에 보내는 중인 버튼 (두 번 눌림 막기)
  const [notFound, setNotFound] = useState(false)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(true)
  // 고른 것: 갤러리 사진, 보고 있는 컬러, 고른 옵션 줄들 [{ optionNo, qty }]
  const [pick, setPick] = useState({ code: null, gallery: 0, colorNo: 0, lines: [] })
  const [cartMsg, setCartMsg] = useState(null) // 담기 결과 { ok, text }
  const [soldPick, setSoldPick] = useState(null) // 누른 품절 옵션 번호 (재입고 알림 신청)
  const [couponOpen, setCouponOpen] = useState(false)
  const [questionCount, setQuestionCount] = useState(null)
  useTitle(v?.product.productName)

  useEffect(() => {
    let alive = true
    setLoading(true)
    api(`/products/${productCode}?photo=${photo ? 'Y' : 'N'}&similar=${similar ? 'Y' : 'N'}`)
      .then((r) => {
        if (!alive) return
        setV(r.data)
        setCredits(r.photoCredits)
        setNotFound(false)
        // 다른 상품으로 왔을 때만 처음 고른 컬러·사이즈로 (리뷰만 거를 때는 고른 것을 그대로)
        setPick((old) => old.code === productCode ? old
          : { code: productCode, gallery: 0, colorNo: r.data.selectedColorNo, lines: firstLines(r.data) })
      })
      .catch((e) => alive && (e.status === 404 ? setNotFound(true) : setError(e.message)))
      .finally(() => alive && setLoading(false))
    return () => { alive = false }
  }, [productCode, photo, similar, setCredits])
  useEffect(() => setCartMsg(null), [productCode])
  // 다른 화면에서 #review 같은 주소로 들어오면 데이터를 받은 뒤 그 칸으로 (마이페이지 [리뷰 보기])
  const loaded = v?.product?.productCode
  useEffect(() => { if (loaded) addRecent(loaded) }, [loaded])
  useEffect(() => {
    if (loaded && location.hash) document.getElementById(location.hash.slice(1))?.scrollIntoView()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loaded])

  if (notFound) return <NotFound message="판매하지 않는 상품입니다." />
  if (error) return <div className="wrap"><div className="msg err home-msg">{error}</div></div>
  if (!v) return <div className="wrap" />

  const p = v.product
  const s = v.stat
  const rs = v.reviews
  const cellOf = (colorNo, sizeNo) => v.cells.find((c) => c.colorNo === colorNo && c.sizeNo === sizeNo)
  const color = v.colors.find((c) => c.colorNo === pick.colorNo)
  const cellByNo = (optionNo) => v.cells.find((c) => c.optionNo === optionNo)
  const colorName = (colorNo) => v.colors.find((c) => c.colorNo === colorNo)?.brandColorName
  const sizeLabel = (sizeNo) => v.sizes.find((z) => z.sizeNo === sizeNo)?.sizeLabel
  // 한 줄에 담을 수 있는 수량: 10개와 그 옵션 재고 중 작은 수. 서버도 담을 때·주문 때 재고를 다시 확인
  const maxQtyOf = (c) => Math.min(MAX_QTY, c.stockQty)
  const unitOf = (c) => p.salePrice + (c.extraPrice || 0)
  const set = (patch) => setPick({ ...pick, ...patch })
  // 사이즈를 누르면 (보고 있는 컬러 × 그 사이즈) 옵션 줄이 생김. 품절이면 아무것도, 이미 고른 옵션이면 안내만
  const addLine = (sizeNo) => {
    const c = cellOf(pick.colorNo, sizeNo)
    if (!c) return
    if (!c.onSale) return setSoldPick(soldPick === c.optionNo ? null : c.optionNo) // 품절: 재입고 알림 안내
    setSoldPick(null)
    setCartMsg(null)
    if (pick.lines.some((l) => l.optionNo === c.optionNo)) {
      setCartMsg({ ok: false, text: '이미 선택한 옵션입니다. 아래에서 수량을 변경해 주세요.' })
      return
    }
    set({ lines: [...pick.lines, { optionNo: c.optionNo, qty: 1 }] })
  }
  const setLineQty = (optionNo, qty) => set({ lines: pick.lines.map((l) => l.optionNo === optionNo ? { ...l, qty } : l) })
  const removeLine = (optionNo) => set({ lines: pick.lines.filter((l) => l.optionNo !== optionNo) })
  const total = pick.lines.reduce((sum, l) => sum + unitOf(cellByNo(l.optionNo)) * l.qty, 0)
  const totalQty = pick.lines.reduce((sum, l) => sum + l.qty, 0)

  // 장바구니 담기: 고른 줄을 한 번에 (하나라도 안 되면 하나도 안 담김). 로그인 전이면 이 브라우저의 비회원 장바구니에
  const addToCart = async () => {
    if (member === undefined) return
    if (pick.lines.length === 0) return setCartMsg({ ok: false, text: '컬러와 사이즈를 골라 주세요.' })
    if (pressing) return
    setPressing('cart')
    setCartMsg(null)
    try {
      if (!member) {
        addGuestLines(pick.lines.map((l) => {
          const c = cellByNo(l.optionNo)
          return { productCode: p.productCode, optionNo: l.optionNo, quantity: l.qty, max: maxQtyOf(c), label: `${colorName(c.colorNo)} / ${sizeLabel(c.sizeNo)}` }
        }))
        setCartMsg({ ok: true, text: '장바구니에 담았습니다.' })
        set({ lines: firstLines(v) })
        return
      }
      const r = await api('/cart', { method: 'POST', body: { lines: pick.lines.map((l) => ({ productCode: p.productCode, optionNo: l.optionNo, quantity: l.qty })) } })
      setCartCount(r.cartCount)
      setCartMsg({ ok: true, text: '장바구니에 담았습니다.' })
      set({ lines: firstLines(v) })
    } catch (e) {
      if (e.status === 401) toLogin()
      else setCartMsg({ ok: false, text: e.message })
    } finally {
      setPressing(null)
    }
  }
  // 바로 구매: 고른 줄로 주문서를 열고 주문서 화면으로 (장바구니에는 담지 않음, 로그인 전이면 비회원 주문서)
  const buyNow = async () => {
    if (member === undefined) return
    if (pick.lines.length === 0) return setCartMsg({ ok: false, text: '컬러와 사이즈를 골라 주세요.' })
    if (pressing) return
    setPressing('buy')
    setCartMsg(null)
    try {
      const r = await api('/order-sheets', { method: 'POST', body: { lines: pick.lines.map((l) => ({ productCode: p.productCode, optionNo: l.optionNo, quantity: l.qty })) } })
      navigate('/order/' + r.sheetKey)
    } catch (e) {
      if (e.status === 401) toLogin()
      else setCartMsg({ ok: false, text: e.message })
      setPressing(null)
    }
  }
  const fitTotal = s.sizeSmallCount + s.sizeTrueCount + s.sizeLargeCount
  const pct = (n) => Math.round((n * 100) / fitTotal)
  const reviewLink = (ph, sim) => `?photo=${ph ? 'Y' : 'N'}&similar=${sim ? 'Y' : 'N'}`
  // ---------------------------------------------------------------- 찜 · 도움돼요 (로그인 회원만)
  const toLogin = () => navigate(`/login?redirect=${encodeURIComponent(location.pathname + location.search)}`)
  const press = async (id, run) => {
    if (!member) return toLogin()
    if (pressing) return
    setPressing(id)
    try {
      await run()
    } catch (e) {
      if (e.status === 401) toLogin()
      else window.alert(e.message)
    } finally {
      setPressing(null)
    }
  }
  // 재입고 알림 신청·취소 (품절 옵션만, 재고가 생기면 한 번 알림)
  const setAlert = (optionNo, on) => press('alert', async () => {
    const r = await api(`/products/${p.productCode}/restock-alert`, { method: 'POST', body: { optionNo, on } })
    setV((old) => ({ ...old, alertedOptions: r.alerted ? [...old.alertedOptions.filter((n) => n !== optionNo), optionNo] : old.alertedOptions.filter((n) => n !== optionNo) }))
  })
  // 쿠폰 받기
  const download = (code) => press('cp-' + code, async () => {
    const r = await api(`/coupons/${code}/download`, { method: 'POST' })
    setV((old) => ({ ...old, coupons: old.coupons.map((c) => c.couponCode === code ? r : c) }))
  })
  // 누를 때마다 뒤집지 않고 원하는 상태(찜함/안 함)를 보냄: 서버가 이미 그 상태면 그대로 둠
  const toggleLike = () => press('like', async () => {
    const r = await api(`/products/${p.productCode}/like`, { method: 'POST', body: { liked: !v.liked } })
    setV((old) => ({ ...old, liked: r.liked, stat: { ...old.stat, likeCount: r.likeCount } }))
  })
  const toggleHelpful = (rv) => press(rv.reviewKey, async () => {
    const r = await api(`/products/${p.productCode}/reviews/${rv.reviewKey}/helpful`, { method: 'POST', body: { helpful: !rv.helpfulByMe } })
    setV((old) => ({ ...old, reviews: { ...old.reviews, reviews: old.reviews.reviews.map((x) => x.reviewKey !== rv.reviewKey ? x
      : { ...x, helpfulByMe: r.helpful, review: { ...x.review, helpfulCount: r.helpfulCount } }) } }))
  })

  const goReview = (to) => {
    navigate(to, { preventScrollReset: true })
  }

  return (
    <div className="wrap">
      <div className="crumb"><Link to="/">HOME</Link>{v.path.map((c) => <Fragment key={c.categoryCode}> › <Link to={'/products?category=' + c.categoryCode}>{c.categoryName}</Link></Fragment>)} › <b aria-current="page">{p.productName}</b></div>
      <div className="pd">
        <div className="pd-gal">
          <div className="thumbs">{v.galleryThumbs.map((u, i) => (
            <label key={i} className={pick.gallery === i ? 'on' : undefined} onClick={() => set({ gallery: i })}><div className="im" style={{ background: 'var(--surface)' }}><img src={u} alt={p.productName} /></div></label>
          ))}</div>
          <div className="pd-main">{v.galleryImages.map((u, i) => (
            <div key={i} className={'im' + (pick.gallery === i ? ' on' : '')} style={{ background: 'var(--surface)' }}><img src={u} alt={p.productName} /></div>
          ))}</div>
        </div>
        <div className="pd-info">
          <Link className="pd-brand" to={'/brands/' + v.brand.brandId}>{v.brand.brandNameEn} <small>{v.brand.brandNameKo} ›</small></Link>
          <h1>{p.productName}</h1>
          <div className="pd-rv">
            {s.reviewCount > 0 && <><i className="st-ic"></i> {rating(s.ratingAvg)} <a href="#review">리뷰 {s.reviewCount}</a> · </>}
            상품 코드 {p.productCode}{p.styleNo && <> · 품번 {p.styleNo}</>}
          </div>
          <div className="pd-price">
            {p.listPrice > p.salePrice && <s>{won(p.listPrice)}</s>}
            <div>{v.discountRate > 0 && <b className="rate">{v.discountRate}%</b>}<b className="big">{won(p.salePrice)}</b><span>원</span></div>
          </div>
          {p.isExclusive === 'Y' && <div className="tag-line"><span className="tag">단독</span> H MALL에서만 판매</div>}
          <dl className="pd-dl">
            <dt>적립</dt><dd>{v.pointAmount != null && <>{won(v.pointAmount)}P </>}<small>{v.pointNote}</small></dd>
            {v.shipping && <><dt>배송</dt><dd>{v.shippingRows[0].value}<br /><small>{v.shippingRows[1].value}</small></dd></>}
          </dl>
          {v.coupons.length > 0 && p.status !== 'ENDED' && (
            <div className="pd-cp">
              <button type="button" className="pd-cp-h" onClick={() => setCouponOpen(!couponOpen)} aria-expanded={couponOpen}>
                <span>이 상품에 사용 가능한 쿠폰 <b>{v.coupons.length}</b>장</span><span className="lnk">{couponOpen ? '닫기' : '쿠폰 받기'}</span></button>
              {couponOpen && <ul>{v.coupons.map((c) => (
                <li key={c.couponCode}>
                  <div><b>{c.discountText}</b> {c.couponName}
                    <small>{c.minOrderAmount > 0 ? `${won(c.minOrderAmount)}원 이상 · ` : ''}{c.couponType === 'CART' ? '장바구니' : c.couponType === 'SHIPPING' ? '배송비' : '상품'} 쿠폰{c.expiresAt && ` · 받으면 ${c.expiresAt.slice(0, 10)}까지`}</small></div>
                  {c.state === 'AVAILABLE' ? <button type="button" className="btn sm blk" disabled={pressing === 'cp-' + c.couponCode} onClick={() => download(c.couponCode)}>받기</button>
                    : <span className="cp-st">{c.state === 'DOWNLOADED' ? '받음 ✓' : c.state === 'SOLD_OUT' ? '소진' : `${c.gradeCode} 등급 전용`}</span>}
                </li>
              ))}</ul>}
            </div>
          )}
          {p.status === 'ENDED' ? <p className="soldout">판매가 끝난 상품입니다.</p> : <>
            <div className="opt"><div className="opt-h">컬러 <b>{color?.brandColorName}</b></div>
              <div className="sw big">{v.colors.map((c) => (
                <label key={c.colorNo} className={c.colorNo === pick.colorNo ? 'on' : undefined} onClick={() => { set({ colorNo: c.colorNo }); setSoldPick(null) }}><i style={{ background: v.colorHex[c.colorCode] }}></i>{c.brandColorName}</label>
              ))}</div>
            </div>
            <div className="opt"><div className="opt-h">사이즈 <a className="lnk" href="#size">사이즈 정보</a></div>
              <div className="sizes">{v.sizes.map((z) => {
                const soldOut = !cellOf(pick.colorNo, z.sizeNo)?.onSale // 보고 있는 컬러에서 품절이면 줄을 긋고 고를 수 없음
                const chosen = pick.lines.some((l) => l.optionNo === cellOf(pick.colorNo, z.sizeNo)?.optionNo)
                return <label key={z.sizeNo} className={[chosen && 'on', soldOut && 'x'].filter(Boolean).join(' ') || undefined} onClick={() => addLine(z.sizeNo)}>{z.sizeLabel}</label>
              })}</div>
              {/* 품절 사이즈를 누르면 재입고 알림 */}
              {soldPick && cellByNo(soldPick) && (() => {
                const c = cellByNo(soldPick)
                const alerted = v.alertedOptions.includes(soldPick)
                return (
                  <div className="restock" role="status">
                    <span><b>{colorName(c.colorNo)} / {sizeLabel(c.sizeNo)}</b> {c.stockQty > 0 ? '판매를 멈춘 옵션입니다.' : '품절입니다.'}
                      {alerted && <small> 재입고 알림 신청이 완료되었습니다. 해당 옵션이 입고되면 한 번 알려드려요.</small>}</span>
                    {c.stockQty === 0 && (alerted
                      ? <button type="button" className="btn sm" disabled={pressing === 'alert'} onClick={() => setAlert(soldPick, false)}>알림 취소</button>
                      : <button type="button" className="btn sm blk" disabled={pressing === 'alert'} onClick={() => setAlert(soldPick, true)}>재입고 알림 신청</button>)}
                  </div>
                )
              })()}
            </div>
            {/* 고른 옵션 줄: 줄마다 수량·삭제 */}
            {pick.lines.length > 0 && <div className="sels">{pick.lines.map((l) => {
              const c = cellByNo(l.optionNo)
              return (
                <div className="sel" key={l.optionNo}>
                  <span>{colorName(c.colorNo)} / {sizeLabel(c.sizeNo)}<small className="stk"> · 재고 {c.stockQty}개</small>
                    {c.extraPrice > 0 && <small className="stk"> · +{won(c.extraPrice)}원</small>}</span>
                  <QtyBox value={l.qty} max={maxQtyOf(c)} onChange={(n) => setLineQty(l.optionNo, n)} />
                  <b>{won(unitOf(c) * l.qty)}원</b>
                  {v.cells.length > 1 && <button type="button" className="x" onClick={() => removeLine(l.optionNo)} aria-label="선택한 옵션 삭제">×</button>}
                </div>
              )
            })}</div>}
            <div className="tot">총 상품 금액{totalQty > 0 && <small> ({totalQty}개)</small>} <b>{won(total)}</b>원</div>
            {/* 찜·장바구니·바로 구매: 로그인 전이면 로그인 화면으로 */}
            <div className="btns"><button type="button" className={'like btn-like' + (v.liked ? ' on' : '')} onClick={toggleLike} disabled={pressing === 'like'}
              aria-pressed={v.liked} title={member ? (v.liked ? '찜 해제' : '찜하기') : '로그인하고 찜하기'}><i></i><span>{s.likeCount}</span></button>
              <button type="button" className="btn" onClick={addToCart} disabled={pressing === 'cart'}>장바구니</button>
              <button type="button" className="btn blk" onClick={buyNow} disabled={pressing === 'buy'}>바로 구매</button>
            </div>
            {cartMsg && <div className={'cart-msg' + (cartMsg.ok ? ' ok' : ' err')} role="status">{cartMsg.text}
              {cartMsg.ok && <Link to="/cart">장바구니 보기 ›</Link>}</div>}
          </>}
        </div>
      </div>

      <ProductTabs key={'tabs-' + p.productCode} tabs={[
        { id: 'info', label: '상품 정보' },
        v.measureItems.length > 0 && { id: 'size', label: '사이즈' },
        { id: 'review', label: `리뷰 (${s.reviewCount})` },
        { id: 'qna', label: 'Q&A' + (questionCount === null ? '' : ` (${questionCount})`) },
        { id: 'seller', label: '판매자 · 배송 · 교환/반품' },
        { id: 'related', label: '추천 상품' },
      ].filter(Boolean)} />
      {/* 상세 본문은 서버가 허용한 태그만 남긴 HTML (ProductService.renderDetail) */}
      <section className="pd-sec" id="info"><h3>상품 정보</h3><div className="detail" dangerouslySetInnerHTML={{ __html: v.detailHtml }} /></section>

      {v.measureItems.length > 0 && (
        <section className="pd-sec" id="size"><h3>사이즈 정보 <small>단위 cm</small></h3>
          {/* 좁은 화면에서는 표만 옆으로 밀어 봄 (실측 항목이 많으면 칸이 화면보다 넓음) */}
          <div className="tb-scroll"><table className="tb size-tb"><tbody>
            <tr><th>사이즈</th>{v.measureItems.map((i) => <th key={i.measureItemCode}>{i.measureItemName}</th>)}</tr>
            {v.sizeRows.map((r) => <tr key={r.label}><th>{r.label}</th>{r.cells.map((c, k) => <td key={k}>{c}</td>)}</tr>)}
          </tbody></table></div>
          {/* 측정 방법: 표 아래 별첨처럼 제목 오른쪽에 항목을 이어서 (줄이 넘치면 항목 단위로 줄바꿈) */}
          {v.measureItems.some((i) => i.measureGuide) && (
            <div className="measure-note"><b>* 측정 방법</b>
              <p>{v.measureItems.filter((i) => i.measureGuide).map((i, k) => <span key={i.measureItemCode}>{k > 0 && <i> / </i>}{i.measureItemName}: {i.measureGuide}</span>)}</p>
            </div>
          )}
        </section>
      )}

      <section className="pd-sec two">
        <div><h3>소재</h3><table className="tb mat-tb"><tbody>{v.materials.map((r, k) => {
          // 같은 부위(겉감 울·캐시미어)는 부위 칸을 하나로
          const first = k === 0 || v.materials[k - 1].label !== r.label
          const span = v.materials.filter((x) => x.label === r.label).length
          return <tr key={k}>{first && <th rowSpan={span}>{r.label}</th>}<td>{r.value}</td><td className="r">{r.note || '-'}</td></tr>
        })}</tbody></table></div>
        {/* 세탁 기호가 있으면 세탁 방법, 없으면(가죽 신발·가방 등) 고시의 취급 시 주의사항을 관리 방법으로 */}
        {v.cares.length > 0
          ? <div><h3>세탁 방법</h3><ul className="care-list">{v.cares.map((r, k) => <li key={k}><i>{r.label.slice(0, 2)}</i><span>{r.label}</span>{r.value}</li>)}</ul></div>
          : v.careNote && <div><h3>관리 방법</h3><ul className="care-list"><li className="note">{v.careNote}</li></ul></div>}
      </section>

      {v.noticeRows.length > 0 && (
        <section className="pd-sec"><details className="acc big notice" open><summary>상품정보제공 고시 <small>{v.noticeTypeLabel}</small></summary>
          <table className="tb kv"><tbody>{v.noticeRows.map((r) => <tr key={r.label}><th>{r.label}</th><td>{r.value}</td></tr>)}</tbody></table></details></section>
      )}

      <section className={'pd-sec' + (loading ? ' loading' : '')} id="review"><h3>리뷰 <small>{rs.total}개</small></h3>
        <div className="rv-sum">
          <div><b><i className="st-ic"></i> {rating(s.ratingAvg)}</b><span>{s.reviewCount}개 리뷰</span></div>
          {fitTotal > 0 && <div className="fit">
            {[['작아요', s.sizeSmallCount], ['정사이즈', s.sizeTrueCount], ['커요', s.sizeLargeCount]].map(([label, n]) => (
              <div key={label}><span>{label}</span><i><em style={{ width: pct(n) + '%' }}></em></i><b>{pct(n)}%</b></div>
            ))}
          </div>}
          <div className="rv-flt">
            <a href={reviewLink(!rs.photo, rs.similar)} onClick={(e) => { e.preventDefault(); goReview(reviewLink(!rs.photo, rs.similar)) }} className={'chip' + (rs.photo ? ' on' : '')}>포토 리뷰 {rs.photoCount}</a>
            {rs.me
              ? <a href={reviewLink(rs.photo, !rs.similar)} onClick={(e) => { e.preventDefault(); goReview(reviewLink(rs.photo, !rs.similar)) }} className={'chip' + (rs.similar ? ' on' : '')}>나와 비슷한 체형 {rs.similarCount}</a>
              : member
                ? <Link to="/mypage" className="chip" title="회원 정보에 키와 몸무게를 등록하면 비슷한 체형의 리뷰를 볼 수 있어요">나와 비슷한 체형 · 체형 입력</Link>
                : <Link to={`/login?redirect=/products/${p.productCode}`} className="chip" title="로그인하면 비슷한 체형의 리뷰만 모아 볼 수 있어요">나와 비슷한 체형 · 로그인</Link>}
          </div>
        </div>
        <ReviewSummary productCode={p.productCode} reviewCount={s.reviewCount} />
        {rs.similar && <p className="rv-simnote on">내 체형(키 {rs.me.heightCm}cm · 몸무게 {rs.me.weightKg}kg, 회원 정보의 체형) 기준 키 ±{rs.range}cm · 몸무게 ±{rs.range}kg, 체형을 공개한 리뷰만</p>}
        <div className="rv-bar"><span>{rs.filterLabel} <b>{rs.shownCount}</b>개</span><span>최신순</span></div>
        {rs.reviews.length === 0 && <p className="rv-none on">{rs.total === 0 ? '아직 리뷰가 없습니다.' : '조건에 맞는 리뷰가 없습니다.'}</p>}
        {rs.reviews.map((rv, k) => {
          const r = rv.review
          return (
            <div className="rv" key={k + rv.writer + r.createdAt}>
              <div className="rv-h"><b>{'★'.repeat(r.rating)}</b> {rv.writer} · {r.createdAt.slice(0, 10)}{rv.optionLabel && <> · 구매 옵션 {rv.optionLabel}</>}</div>
              <div className="rv-body">
                {r.isBodyPublic === 'Y' && r.heightCm ? <>{r.heightCm}cm · {r.weightKg}kg{r.topSize && <> · 평소 상의 {r.topSize}</>}</> : '체형 비공개'}
                {rv.sizeFitLabel && <> · 사이즈 <b>{rv.sizeFitLabel}</b></>}
                {rv.widthFitLabel && <> · <b>{rv.widthFitLabel}</b></>}
                {rv.similar && <> · <span className="sim-tag">나와 비슷한 체형</span></>}
              </div>
              {rv.imageUrls.length > 0 && <div className="rv-ph">{rv.imageUrls.map((u, k) => <div key={k} className="im" style={{ background: 'var(--line)' }}><img src={u} alt="리뷰 사진" loading="lazy" /></div>)}</div>}
              <p>{r.content}</p>
              <div className="rv-f">
                {/* 내가 쓴 리뷰는 누를 수 없음(숫자만) */}
                {rv.mine
                  ? <span className="like helpful mine" title="내가 쓴 리뷰"><i></i><span>{r.helpfulCount}</span></span>
                  : <button type="button" className={'like helpful' + (rv.helpfulByMe ? ' on' : '')} onClick={() => toggleHelpful(rv)} disabled={pressing === rv.reviewKey}
                    aria-pressed={rv.helpfulByMe} title={member ? '' : '로그인하고 도움돼요 누르기'}><i></i><span>{r.helpfulCount}</span></button>}
              </div>
              {rv.reply && <div className="reply"><b>{v.brand.brandNameEn} 답글</b><p>{rv.reply.replyContent}</p></div>}
            </div>
          )
        })}
      </section>

      <ProductQuestions key={p.productCode} productCode={p.productCode} member={member} onCount={setQuestionCount} />

      <section className="pd-sec two" id="seller">
        <div><h3>판매자 정보</h3><table className="tb kv"><tbody>{v.sellerRows.map((r) => <tr key={r.label}><th>{r.label}</th><td>{r.value}</td></tr>)}</tbody></table></div>
        <div><h3>배송 · 교환/반품</h3><table className="tb kv"><tbody>{v.shippingRows.map((r) => <tr key={r.label}><th>{r.label}</th><td>{r.value}</td></tr>)}</tbody></table></div>
      </section>

      <RelatedProducts productCode={p.productCode} memberId={member?.memberId} />
    </div>
  )
}
