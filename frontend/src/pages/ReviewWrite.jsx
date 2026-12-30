import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import MyLayout from '../components/MyLayout.jsx'

// 리뷰 쓰기·고치기 (/mypage/reviews/write?order=&item=): 화면 시안 review-write.html 그대로.
// 사진은 올리기 전에 브라우저에서 회전을 맞추고 긴 변 1600px JPEG로 줄여 보냄(서버가 한 번 더 다시 저장해 위치 정보 등을 지움).
const day = (s) => (s ? s.slice(0, 10) : '')
const STAR_TEXT = ['', '별로예요', '그저 그래요', '괜찮아요', '좋아요', '최고예요']

/** 사진 파일 → 회전을 맞춘 긴 변 1600px JPEG Blob */
async function shrink(file) {
  const bmp = await createImageBitmap(file, { imageOrientation: 'from-image' })
  const scale = Math.min(1, 1600 / Math.max(bmp.width, bmp.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(bmp.width * scale)
  canvas.height = Math.round(bmp.height * scale)
  const g = canvas.getContext('2d')
  g.fillStyle = '#fff'
  g.fillRect(0, 0, canvas.width, canvas.height)
  g.drawImage(bmp, 0, 0, canvas.width, canvas.height)
  bmp.close?.()
  return new Promise((ok, fail) => canvas.toBlob((b) => (b ? ok(b) : fail(new Error('사진을 읽지 못했습니다.'))), 'image/jpeg', 0.9))
}

export default function ReviewWrite() {
  const { member, setCredits } = useApp()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  const orderNo = params.get('order')
  const itemNo = params.get('item')
  const [v, setV] = useState(null)
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const [rating, setRating] = useState(0)
  const [hover, setHover] = useState(0)
  const [sizeFit, setSizeFit] = useState(null)
  const [widthFit, setWidthFit] = useState(null)
  const [content, setContent] = useState('')
  const [keep, setKeep] = useState([]) // 고칠 때 남길 기존 사진 {imageNo, url}
  const [adds, setAdds] = useState([]) // 새 사진 {blob, url}
  const [bodyPublic, setBodyPublic] = useState(true)
  const fileRef = useRef(null)
  const editing = !!v?.current
  useTitle(editing ? '리뷰 수정' : '리뷰 쓰기')

  useEffect(() => {
    if (member === undefined) return
    if (member === null) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search), { replace: true })
      return
    }
    api(`/my/reviews/form?order=${encodeURIComponent(orderNo ?? '')}&item=${encodeURIComponent(itemNo ?? '')}`)
      .then((r) => {
        const f = r.data
        setV(f)
        setCredits(r.photoCredits)
        setBodyPublic(f.bodyPublic)
        if (f.current) {
          setRating(f.current.rating)
          setSizeFit(f.current.sizeFitType)
          setWidthFit(f.current.widthFitType)
          setContent(f.current.content)
          setKeep(f.current.images)
          setBodyPublic(f.current.bodyPublic)
        }
      })
      .catch((e) => setError(e.message))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [member, orderNo, itemNo])

  // 새 사진 미리보기 주소 정리
  useEffect(() => () => adds.forEach((a) => URL.revokeObjectURL(a.url)), [adds])

  if (error) {
    return (
      <MyLayout>
        <h1 className="pt">리뷰 쓰기</h1>
        <div className="msg err" role="alert">{error}</div>
        <div className="btns"><Link className="btn" to="/mypage/reviews">내 리뷰로</Link></div>
      </MyLayout>
    )
  }
  if (!v) return <MyLayout />
  const i = v.item
  const count = [...content.trim()].length
  const photoCount = keep.length + adds.length

  const pick = async (e) => {
    const files = [...e.target.files]
    e.target.value = ''
    setMsg(null)
    const room = v.maxImages - photoCount
    if (files.length > room) setMsg(`사진은 ${v.maxImages}장까지 올릴 수 있습니다.`)
    const next = []
    for (const f of files.slice(0, Math.max(room, 0))) {
      if (!f.type.startsWith('image/')) { setMsg('사진 파일만 올릴 수 있습니다.'); continue }
      try {
        const blob = await shrink(f)
        next.push({ blob, url: URL.createObjectURL(blob) })
      } catch {
        setMsg('이미지를 불러올 수 없습니다. JPG 또는 PNG 파일을 등록해 주세요.')
      }
    }
    setAdds((a) => [...a, ...next])
  }

  const submit = async () => {
    if (busy) return
    setMsg(null)
    if (!rating) return setMsg('별점을 골라 주세요.')
    if (v.sizeFits.length > 0 && !sizeFit) return setMsg('사이즈는 어땠는지 골라 주세요.')
    if (v.widthFits.length > 0 && !widthFit) return setMsg('발볼은 어땠는지 골라 주세요.')
    if (count < v.minContent) return setMsg(`리뷰 내용을 ${v.minContent}자 이상 써 주세요.`)
    setBusy(true)
    try {
      const data = {
        orderNo: i.orderNo, itemNo: i.itemNo, rating, content: content.trim(), sizeFitType: sizeFit, widthFitType: widthFit,
        bodyPublic, keepImages: keep.map((k) => k.imageNo),
      }
      const form = new FormData()
      form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }))
      adds.forEach((a, k) => form.append('photos', a.blob, `photo${k + 1}.jpg`))
      const res = await fetch(editing ? `/api/my/reviews/${i.orderNo}/${i.itemNo}` : '/api/my/reviews', {
        method: 'POST', headers: { 'X-Requested-With': 'fetch' }, body: form,
      })
      const text = await res.text()
      const r = text ? JSON.parse(text) : null
      if (!res.ok) throw new Error(r?.message || (res.status === 413 ? '사진 용량이 너무 큽니다.' : '저장하지 못했습니다. 잠시 후 다시 시도해 주세요.'))
      navigate('/mypage/reviews?tab=written', { replace: true, state: { message: editing ? '리뷰를 고쳤습니다.' : `리뷰를 등록했습니다. 고마워요!${r.earnedPoint > 0 ? ` ${won(r.earnedPoint)}P를 적립했습니다.` : ''}${r.issuedCoupons > 0 ? ' 첫 리뷰 쿠폰도 넣어 드렸습니다.' : ''}`, productCode: r.productCode } })
    } catch (e) {
      setMsg(e.message)
      setBusy(false)
    }
  }

  const shown = hover || rating
  return (
    <MyLayout summary={v.summary}>
      <h1 className="pt">{editing ? '리뷰 수정' : '리뷰 쓰기'} <small>{i.orderNo} · 배송 완료 후 90일까지{v.deadline && ` (${day(v.deadline)})`}</small></h1>
      <div className="bgrp">
        <div className="bgrp-h"><b>{i.brandNameEn}</b></div>
        <div className="row">
          <Link to={'/products/' + i.productCode} className="thumb"><div className="im"><img src={i.imageUrl} alt={i.productName} loading="lazy" /></div></Link>
          <div className="row-tx"><div className="c-brand">{i.brandNameEn}</div><Link to={'/products/' + i.productCode}>{i.productName}</Link>
            <div className="opt-tx">{i.option} · {i.quantity}개</div>
          </div>
          <div className="row-pr">{i.listAmount > i.amount && <s>{won(i.listAmount)}</s>}<b>{won(i.amount)}원</b></div>
        </div>
        <div className="bgrp-f">주문 상품별로 리뷰를 1회 작성할 수 있으며, 삭제 후에는 다시 작성할 수 없습니다</div>
      </div>

      <section className="box"><h3>별점</h3>
        <div className="rv-stars" role="radiogroup" aria-label="별점" onMouseLeave={() => setHover(0)}>
          {[1, 2, 3, 4, 5].map((n) => (
            <button key={n} type="button" role="radio" aria-checked={rating === n} aria-label={n + '점'} className={n <= shown ? 'on' : undefined}
              onMouseEnter={() => setHover(n)} onClick={() => setRating(n)}>★</button>
          ))}
          <span className="rv-star-tx">{shown ? `${shown}점 · ${STAR_TEXT[shown]}` : '별을 눌러 주세요'}</span>
        </div>
      </section>

      {v.sizeFits.length > 0 && (
        <section className="box"><h3>사이즈는 어땠나요?</h3>
          <div className="chips">
            {v.sizeFits.map((c) => <button key={c.code} type="button" className={'chip' + (sizeFit === c.code ? ' on' : '')} onClick={() => setSizeFit(c.code)}>{c.name}</button>)}
          </div>
          {v.widthFits.length > 0 && (
            <div className="chips rv-width">
              {v.widthFits.map((c) => <button key={c.code} type="button" className={'chip' + (widthFit === c.code ? ' on' : '')} onClick={() => setWidthFit(c.code)}>{c.name}</button>)}
            </div>
          )}
          <p className="sub">선택한 내용은 상품 상세 페이지의 사이즈 평가에 반영됩니다.</p>
        </section>
      )}

      <section className="box"><h3>내용</h3>
        <textarea className="ta" rows="6" maxLength={v.maxContent} value={content} onChange={(e) => setContent(e.target.value)}
          placeholder={`소재, 핏, 색감을 알려 주세요 (${v.minContent}자 이상)`} />
        <p className={'sub rv-count' + (count > 0 && count < v.minContent ? ' cl-warn' : '')}>{won(count)} / {won(v.maxContent)}자{count < v.minContent && ` · ${v.minContent - count}자 더 써 주세요`}</p>
      </section>

      <section className="box"><h3>사진 <small>최대 {v.maxImages}장 · 포토 리뷰</small></h3>
        <div className="ups">
          {keep.map((k) => (
            <div className="up" key={'k' + k.imageNo}><div className="im"><img src={k.url} alt="리뷰 사진" /></div>
              <button type="button" className="rv-del" aria-label="사진 빼기" onClick={() => setKeep(keep.filter((x) => x !== k))}>×</button></div>
          ))}
          {adds.map((a) => (
            <div className="up" key={a.url}><div className="im"><img src={a.url} alt="새 리뷰 사진" /></div>
              <button type="button" className="rv-del" aria-label="사진 빼기" onClick={() => { URL.revokeObjectURL(a.url); setAdds(adds.filter((x) => x !== a)) }}>×</button></div>
          ))}
          {photoCount < v.maxImages && (
            <label className="up add">+<input ref={fileRef} type="file" accept="image/jpeg,image/png" multiple hidden onChange={pick} /></label>
          )}
        </div>
        <p className="sub">JPG·PNG, 사진은 장당 최대 10MB까지 등록할 수 있습니다.<br />저장 시 이미지 크기를 줄이고 촬영 위치 등의 정보를 삭제합니다.</p>
      </section>

      <section className="box"><h3>체형 정보</h3>
        {v.body ? (
          <>
            <table className="tb kv"><tbody><tr><th>내 체형</th><td>{v.body}</td></tr></tbody></table>
            <label className="agree rv-agree"><input type="checkbox" checked={bodyPublic} onChange={(e) => setBodyPublic(e.target.checked)} />
              리뷰에 체형 공개 <small className="sub">(작성 시점의 체형이 저장되며, 공개하면 「나와 비슷한 체형」 리뷰에 표시됩니다)</small></label>
          </>
        ) : (
          <p className="sub">등록된 체형 정보가 없습니다.<br />회원 정보에서 키와 몸무게를 등록하면 다음 리뷰부터 반영됩니다.</p>
        )}
      </section>

      {!editing && v.photoPoint > 0 && <p className="sub">등록하면 {photoCount > 0 ? `포토 리뷰 ${won(v.photoPoint)}P` : `${won(v.textPoint)}P (사진을 함께 올리면 ${won(v.photoPoint)}P)`}를 적립해 드립니다.<br />리뷰 삭제 시 적립된 포인트는 회수됩니다.</p>}
      {msg && <div className="msg err" role="alert">{msg}</div>}
      <div className="btns">
        <Link className="btn" to="/mypage/reviews">취소</Link>
        <button type="button" className="btn blk" disabled={busy} onClick={submit}>{busy ? '저장하는 중…' : editing ? '수정' : '등록하기'}</button>
      </div>
    </MyLayout>
  )
}
