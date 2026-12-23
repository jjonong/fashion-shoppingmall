import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../../api.js'
import { Money, Row, Section, Text } from './AdminSellerForm.jsx'
import { AUTO_TYPE, COUPON_TYPE, discount, ISSUE_TYPE } from './AdminCoupons.jsx'

const pad = (n) => String(n).padStart(2, '0')
const today = () => { const d = new Date(); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}` }
const EMPTY = {
  couponName: '', brandId: '', couponType: 'CART', discountType: 'AMOUNT', discountValue: '', maxDiscountAmount: '', minOrderAmount: '', burdenType: 'PLATFORM', brandBurdenRate: '',
  issueType: 'DOWNLOAD', autoIssueType: 'JOIN', gradeCode: '', promoCode: '', issueLimitCount: '', perMemberLimit: 1, issueStartAt: '', issueEndAt: '', validDays: 30, validEndAt: '',
}

/** 쿠폰 만들기 · 고치기. 한 장이라도 발급한 쿠폰은 이름·수량·발급 종료일시만 */
export default function AdminCouponForm() {
  const { code } = useParams()
  const navigate = useNavigate()
  const [refs, setRefs] = useState(null)
  const [f, setF] = useState({ ...EMPTY, issueStartAt: today() + 'T00:00' })
  const [byDays, setByDays] = useState(true)
  const [targets, setTargets] = useState([])
  const [old, setOld] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const back = code ? `/admin/coupons/${code}` : '/admin/coupons'

  useEffect(() => {
    let alive = true
    Promise.all([api('/admin/coupons/form'), code ? api(`/admin/coupons/${code}`) : null]).then(([r, d]) => {
      if (!alive) return
      setRefs(r)
      if (!d) return
      const c = d.coupon
      setOld(d)
      setF(Object.fromEntries(Object.keys(EMPTY).map((k) => [k, k.endsWith('At') ? (c[k] ?? '').slice(0, 16) : c[k] ?? (k === 'autoIssueType' ? 'JOIN' : '')])))
      setByDays(c.validDays != null)
      setTargets(d.targets.map((t) => ({ kind: t.productCode ? 'product' : 'category', code: t.productCode ?? t.categoryCode, excluded: t.excluded })))
    }).catch((e) => alive && setMsg(e.message))
    return () => { alive = false }
  }, [code])

  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  /** 끝나는 시각은 그 분의 59초까지, 고치지 않은 값은 저장된 그대로 */
  const time = (k, sec) => (!f[k] ? null : old?.coupon[k]?.slice(0, 16) === f[k] ? old.coupon[k] : f[k] + sec)
  const num = (v) => (v === '' || v == null ? null : Number(v))
  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setMsg(null)
    const body = {
      ...f, discountValue: num(f.discountValue), maxDiscountAmount: num(f.maxDiscountAmount), minOrderAmount: num(f.minOrderAmount), brandBurdenRate: num(f.brandBurdenRate),
      issueLimitCount: num(f.issueLimitCount), perMemberLimit: num(f.perMemberLimit), issueStartAt: time('issueStartAt', ':00'), issueEndAt: time('issueEndAt', ':59'),
      validDays: byDays ? num(f.validDays) : null, validEndAt: byDays ? null : time('validEndAt', ':59'),
      targets: targets.map((t) => ({ [t.kind === 'product' ? 'productCode' : 'categoryCode']: t.code, excluded: t.excluded })),
    }
    try {
      const r = await api(code ? `/admin/coupons/${code}` : '/admin/coupons', { method: 'POST', body })
      navigate(code ? back : `/admin/coupons/${r.couponCode}`)
    } catch (err) {
      setMsg(err.message)
      window.scrollTo(0, 0)
      setBusy(false)
    }
  }

  const locked = !!old?.locked
  const pick = (l, k, map) => <Row l={l}><select value={f[k]} onChange={set(k)} aria-label={l}>{Object.entries(map).map(([v, n]) => <option key={v} value={v}>{n}</option>)}</select></Row>
  const when = (l, k, hint, must) => <Row l={l} must={must}><input className="in" type="datetime-local" value={f[k]} onChange={set(k)} aria-label={l} />{hint && <small className="sub">{hint}</small>}</Row>
  const setT = (i, n) => setTargets(targets.map((t, k) => (k === i ? { ...t, ...n } : t)))
  return (
    <>
      <h1 className="pt">{code ? '쿠폰 고치기' : '쿠폰 만들기'}</h1>
      <p><Link className="lnk" to={back}>{code ? '쿠폰으로 돌아가기' : '쿠폰 목록'}</Link></p>
      {msg && <div className="msg err" role="alert">{msg}</div>}
      {locked && <div className="msg">이미 발급한 쿠폰이라 이름, 수량, 발급 종료일시만 고칠 수 있습니다. 할인 조건을 바꾸려면 이 쿠폰을 끝내고 새로 만들어 주세요.</div>}
      {refs && (!code || old) && (
        <form className="p-form ad-reg" onSubmit={submit}>
          <Section title="할인">
            <Text l="쿠폰 이름" v={f} k="couponName" set={setF} max={100} hint="고객에게 보이는 이름" must />
            {locked ? <Row l="할인">{COUPON_TYPE[f.couponType]} 쿠폰 · {discount(old.coupon)}</Row> : (
              <>
                <Row l="쿠폰 유형"><select value={f.couponType} onChange={set('couponType')} aria-label="쿠폰 유형">{Object.entries(COUPON_TYPE).map(([v, n]) => <option key={v} value={v}>{n}</option>)}</select><small className="sub">{{ CART: '주문 전체에 1장', PRODUCT: '상품 한 줄에 1장', SHIPPING: '배송비가 가장 큰 브랜드 하나' }[f.couponType]}</small></Row>
                {pick('할인 방식', 'discountType', { AMOUNT: '금액 (원)', RATE: '비율 (%)' })}
                {f.discountType === 'RATE'
                  ? <><Row l="할인율 (%)" must><input className="in" inputMode="numeric" value={f.discountValue} onChange={(e) => setF({ ...f, discountValue: e.target.value.replace(/\D/g, '').slice(0, 3) })} aria-label="할인율" /></Row><Money l="최대 할인 금액" v={f} k="maxDiscountAmount" set={setF} hint="비우면 상한 없음" /></>
                  : <Money l="할인 금액" v={f} k="discountValue" set={setF} must />}
                <Money l="최소 주문 금액" v={f} k="minOrderAmount" set={setF} hint="비우면 조건 없음, 적용 대상 상품 금액 기준" />
              </>
            )}
          </Section>
          {!locked && (
            <Section title="적용 대상과 비용" note="적용 대상을 넣지 않으면 전체 상품(브랜드를 고르면 그 브랜드 전체)에 쓸 수 있습니다. 카테고리는 하위까지 포함하고, 제외가 먼저입니다.">
              {pick('브랜드', 'brandId', Object.fromEntries([['', '전체 브랜드'], ...refs.brands.map((b) => [b.code, b.name])]))}
              <Row l="적용 대상">
                {targets.map((t, i) => (
                  <div className="ad-tg" key={i}>
                    <select value={t.excluded ? 'Y' : 'N'} onChange={(e) => setT(i, { excluded: e.target.value === 'Y' })} aria-label={`대상 ${i + 1} 포함 여부`}><option value="N">포함</option><option value="Y">제외</option></select>
                    {t.kind === 'category'
                      ? <select value={t.code} onChange={(e) => setT(i, { code: e.target.value })} aria-label={`대상 ${i + 1} 카테고리`}><option value="">카테고리 고르기</option>{refs.categories.map((c) => <option key={c.code} value={c.code}>{c.name}</option>)}</select>
                      : <input className="in" value={t.code} maxLength={20} onChange={(e) => setT(i, { code: e.target.value.trim() })} placeholder="상품 코드" aria-label={`대상 ${i + 1} 상품 코드`} />}
                    <button type="button" className="btn sm" onClick={() => setTargets(targets.filter((_, k) => k !== i))} aria-label={`대상 ${i + 1} 빼기`}>빼기</button>
                  </div>
                ))}
                <button type="button" className="btn sm" onClick={() => setTargets([...targets, { kind: 'category', code: '', excluded: false }])}>+ 카테고리</button>{' '}
                <button type="button" className="btn sm" onClick={() => setTargets([...targets, { kind: 'product', code: '', excluded: false }])}>+ 상품</button>
              </Row>
              {pick('비용 부담', 'burdenType', { PLATFORM: '플랫폼', BRAND: '브랜드', SHARED: '나눠 부담' })}
              {f.burdenType !== 'PLATFORM' && <Row l=" "><small className="sub ad-note">브랜드 부담분은 그 브랜드의 정산 금액에서 뺍니다. 브랜드와 합의한 쿠폰만 만들어 주세요.</small></Row>}
              {f.burdenType === 'SHARED' && <Row l="브랜드 부담 비율 (%)" must><input className="in" inputMode="decimal" value={f.brandBurdenRate} onChange={(e) => setF({ ...f, brandBurdenRate: e.target.value.replace(/[^\d.]/g, '') })} aria-label="브랜드 부담 비율" /></Row>}
            </Section>
          )}
          <Section title="발급">
            {locked ? <Row l="발급 방식">{ISSUE_TYPE[f.issueType]}</Row> : (
              <>
                {pick('발급 방식', 'issueType', ISSUE_TYPE)}
                {f.issueType === 'AUTO' && pick('자동 발급 조건', 'autoIssueType', AUTO_TYPE)}
                {f.issueType === 'CODE' && <Row l="쿠폰 번호" must><input className="in" value={f.promoCode} maxLength={30} onChange={(e) => setF({ ...f, promoCode: e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, '') })} aria-label="쿠폰 번호" /><small className="sub">영문·숫자 4~30자, 고객이 입력하는 번호</small></Row>}
                {pick('회원 등급', 'gradeCode', Object.fromEntries([['', '제한 없음'], ...refs.grades.map((g) => [g.code, g.name + ' 회원만'])]))}
              </>
            )}
            <Row l="총 발급 수량"><input className="in" inputMode="numeric" value={f.issueLimitCount} onChange={(e) => setF({ ...f, issueLimitCount: e.target.value.replace(/\D/g, '').slice(0, 7) })} aria-label="총 발급 수량" /><small className="sub">선착순, 비우면 제한 없음{locked && ` · 지금까지 ${old.coupon.issuedCount}장 발급`}</small></Row>
            <Row l="회원당 발급 수" must><input className="in" inputMode="numeric" value={f.perMemberLimit} onChange={(e) => setF({ ...f, perMemberLimit: e.target.value.replace(/\D/g, '').slice(0, 2) })} aria-label="회원당 발급 수" />{f.issueType === 'AUTO' && ['GRADE', 'BIRTHDAY'].includes(f.autoIssueType) && <small className="sub">{f.autoIssueType === 'GRADE' ? '매달' : '해마다'} 이만큼</small>}</Row>
            {!locked && when('발급 시작일시', 'issueStartAt', null, true)}
            {when('발급 종료일시', 'issueEndAt', '비우면 계속 발급')}
            {!locked && (
              <Row l="사용 기한" must>
                <div className="chips ad-by">{[[true, '받은 날부터'], [false, '정한 날짜까지']].map(([v, l]) => <button key={l} type="button" className={'chip' + (byDays === v ? ' on' : '')} onClick={() => setByDays(v)}>{l}</button>)}</div>
                {byDays ? <><input className="in" inputMode="numeric" value={f.validDays} onChange={(e) => setF({ ...f, validDays: e.target.value.replace(/\D/g, '').slice(0, 3) })} aria-label="사용 가능 일수" /><small className="sub">일 동안</small></>
                  : <input className="in" type="datetime-local" value={f.validEndAt} onChange={set('validEndAt')} aria-label="사용 종료일시" />}
              </Row>
            )}
          </Section>
          <div className="p-acts"><button type="submit" className="btn blk" disabled={busy}>{code ? '저장' : '쿠폰 만들기'}</button></div>
        </form>
      )}
    </>
  )
}
