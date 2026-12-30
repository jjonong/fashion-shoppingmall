import { createContext, useContext, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { findAddress } from '../../postcode.js'
import Info from '../../components/Info.jsx'
import LogoField from './LogoField.jsx'

export const SELLER = { sellerId: '', sellerName: '', ceoName: '', bizRegNo: '', mailOrderNo: '', taxType: 'GENERAL', bizZipcode: '', bizAddress1: '', bizAddress2: '', csPhone: '', csEmail: '', contractStartDate: '' }
export const BRAND = { brandId: '', brandNameKo: '', brandNameEn: '', logoUrl: '', brandType: 'DESIGNER', description: '', asManagerName: '', asPhone: '', qualityWarranty: '소비자분쟁해결기준(공정거래위원회 고시)에 따름', baseShippingFee: 3000, freeShippingMinAmount: 50000, jejuExtraFee: 3000, remoteExtraFee: 5000, returnShippingFee: 3000, exchangeShippingFee: 6000, returnZipcode: '', returnAddress1: '', returnAddress2: '' }
export const MASTER = { brandUserId: '', name: '', email: '', phone: '' }
const TYPES = { DESIGNER: '디자이너', IMPORT: '수입' }
/** 틀린 칸의 안내 { 칸 이름: 글 }: 등록 팝업(SellerWizard)이 채움 */
export const Bad = createContext({})

/**
 * 입점사·브랜드 입력 화면. mode: seller(입점사 정보) · brandNew(브랜드 추가) · brand(브랜드 정보). 신규 입점은 팝업 SellerWizard가 같은 칸을 씀
 */
export default function AdminSellerForm({ mode }) {
  const { id, brandId } = useParams()
  const navigate = useNavigate()
  const [s, setS] = useState(SELLER)
  const [b, setB] = useState(BRAND)
  const [ready, setReady] = useState(mode === 'brandNew')
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const base = `/admin/sellers/${id}`

  useEffect(() => {
    const blank = (o) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, v ?? '']))
    const fail = (e) => setMsg(e.message)
    if (mode === 'seller') api(base).then((d) => { setS(blank(d.seller)); setReady(true) }).catch(fail)
    if (mode === 'brand') api(`${base}/brands/${brandId}`).then((d) => { setB(blank(d)); setReady(true) }).catch(fail)
  }, [mode, base, brandId])

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setMsg(null)
    const brand = { ...b, freeShippingMinAmount: b.freeShippingMinAmount || null }
    try {
      const body = mode === 'seller' ? { ...s, contractStartDate: null } : brand
      await api(mode === 'seller' ? base : mode === 'brandNew' ? base + '/brands' : `${base}/brands/${brandId}`, { method: 'POST', body })
      navigate(base)
    } catch (err) {
      setMsg(err.message)
    } finally {
      window.scrollTo(0, 0)
      setBusy(false)
    }
  }

  const title = { seller: '입점사 정보 수정', brandNew: '브랜드 추가', brand: '브랜드 정보 수정' }[mode]
  return (
    <>
      <h1 className="pt">{title}</h1>
      <p><Link className="lnk" to={base}>입점사로 돌아가기</Link></p>
      {msg && <div className="msg err">{msg}</div>}
      {ready && (
        <form className="p-form ad-reg" onSubmit={submit}>
          {mode === 'seller' ? <Section title="입점사"><SellerFields s={s} setS={setS} onError={setMsg} /></Section> : (
            <>
              <Section title="브랜드"><BrandFields b={b} setB={setB} isNew={mode === 'brandNew'} /></Section>
              <Section title="배송 정책"><PolicyFields b={b} setB={setB} onError={setMsg} /></Section>
            </>
          )}
          <div className="p-acts">
            <button type="submit" className="btn blk" disabled={busy}>저장</button>
          </div>
        </form>
      )}
    </>
  )
}

/** 입점사 칸. isNew = 신규 입점: 아이디·사업자등록번호·계약 시작일·수수료율도 */
export function SellerFields({ s, setS, onError, isNew, rate, setRate }) {
  return (
    <>
      {isNew ? <Text l="입점사 아이디" v={s} k="sellerId" set={setS} max={30} hint="영문 소문자·숫자·하이픈 4~30자, 등록 후 변경 불가" must /> : <Row l="입점사 아이디">{s.sellerId}</Row>}
      <Text l="입점사 이름 (상호)" v={s} k="sellerName" set={setS} max={100} must />
      <Text l="대표자" v={s} k="ceoName" set={setS} max={50} must />
      {isNew ? <Text l="사업자등록번호" v={s} k="bizRegNo" set={setS} max={12} hint="숫자 10자리, 등록 후 변경 불가" must /> : <Row l="사업자등록번호" hint="사업자 변경 시 신규 입점 등록이 필요합니다.">{s.bizRegNo}</Row>}
      <Row l="과세 유형"><select value={s.taxType} onChange={(e) => setS({ ...s, taxType: e.target.value })} aria-label="과세 유형"><option value="GENERAL">일반 과세</option><option value="SIMPLE">간이 과세</option><option value="EXEMPT">면세</option></select></Row>
      <Text l="통신판매업 신고번호" v={s} k="mailOrderNo" set={setS} max={30} hint="신고 면제 시 미입력" />
      <Address l="사업장 주소" v={s} set={setS} keys={['bizZipcode', 'bizAddress1', 'bizAddress2']} onError={onError} />
      <Text l="고객센터 전화번호" v={s} k="csPhone" set={setS} max={20} hint="상품 상세의 판매자 정보에 표시" must />
      <Text l="고객센터 이메일" v={s} k="csEmail" set={setS} max={100} must />
      {isNew && (
        <>
          <Row l="계약 시작일" must k="contractStartDate"><Input type="date" k="contractStartDate" value={s.contractStartDate} onChange={(e) => setS({ ...s, contractStartDate: e.target.value })} aria-label="계약 시작일" /></Row>
          <Row l="수수료율 (%)" must k="rate" hint="계약 시작일부터 적용하고 부가세는 별도입니다."><Input inputMode="decimal" k="rate" value={rate} onChange={(e) => setRate(e.target.value.replace(/[^\d.]/g, ''))} aria-label="수수료율" /></Row>
        </>
      )}
    </>
  )
}

export function BrandFields({ b, setB, isNew }) {
  return (
    <>
      {isNew ? <Text l="브랜드 아이디" v={b} k="brandId" set={setB} max={30} hint="브랜드관 주소, 영문 소문자·숫자·하이픈 4~30자, 등록 후 변경 불가" must /> : <Row l="브랜드 아이디">{b.brandId}</Row>}
      <Text l="브랜드 영문명" v={b} k="brandNameEn" set={setB} max={100} must />
      <Text l="브랜드 한글명" v={b} k="brandNameKo" set={setB} max={100} must />
      {isNew && <Row l="브랜드 유형"><select value={b.brandType} onChange={(e) => setB({ ...b, brandType: e.target.value })} aria-label="브랜드 유형">{Object.entries(TYPES).map(([k, l]) => <option key={k} value={k}>{l}</option>)}</select></Row>}
      <Row l="로고" hint="쇼핑몰 브랜드관과 입점사 목록에 표시됩니다. JPG, PNG, SVG 파일을 사용할 수 있으며 투명한 배경은 흰색으로 저장됩니다. 등록하지 않으면 영문명 첫 글자를 표시합니다."><LogoField name={b.brandNameEn} logo={b.logoUrl} onChange={(logoUrl) => setB((x) => ({ ...x, logoUrl }))} /></Row>
      <Row l="소개"><textarea className="in pf-wide" rows="3" maxLength={1000} value={b.description} onChange={(e) => setB({ ...b, description: e.target.value })} aria-label="소개" /></Row>
      <Text l="A/S 책임자" v={b} k="asManagerName" set={setB} max={100} hint="상품 등록 시 정보 고시 기본값으로 적용" must />
      <Text l="A/S 전화번호" v={b} k="asPhone" set={setB} max={20} must />
      <Text l="품질보증기준" v={b} k="qualityWarranty" set={setB} max={500} must />
    </>
  )
}

export function PolicyFields({ b, setB, onError }) {
  return (
    <>
      <Money l="기본 배송비" v={b} k="baseShippingFee" set={setB} hint="0원 설정 시 상시 무료 배송" />
      <Money l="무료 배송 기준 금액" v={b} k="freeShippingMinAmount" set={setB} hint="미입력 시 기준 없음" />
      <Money l="제주 추가 배송비" v={b} k="jejuExtraFee" set={setB} hint="무료 배송 시에도 부과" />
      <Money l="도서산간 추가 배송비" v={b} k="remoteExtraFee" set={setB} />
      <Money l="반품 배송비 (편도)" v={b} k="returnShippingFee" set={setB} />
      <Money l="교환 배송비 (왕복)" v={b} k="exchangeShippingFee" set={setB} />
      <Address l="반품 주소" v={b} set={setB} keys={['returnZipcode', 'returnAddress1', 'returnAddress2']} onError={onError} />
    </>
  )
}

export function Section({ title, note, children }) {
  return <section className="box"><h3>{title} {note && <Info>{note}</Info>}</h3><table className="tb kv"><tbody>{children}</tbody></table></section>
}

/** k = 칸 이름: 틀렸으면 그 아래에 안내 */
export function Row({ l, must, hint, k, children }) {
  const bad = useContext(Bad)[k]
  return <tr><th>{l}{must && <b className="pp-warn"> *</b>}{hint && <> <Info>{hint}</Info></>}</th><td>{children}{bad && <p className="ad-bad" id={'bad-' + k}>{bad}</p>}</td></tr>
}

/** 입력 칸: 틀린 칸이면 붉게 */
function Input({ k, ...rest }) {
  const bad = useContext(Bad)[k]
  return <input className={'in' + (bad ? ' bad' : '')} aria-invalid={bad ? true : undefined} aria-describedby={bad ? 'bad-' + k : undefined} {...rest} />
}

export function Text({ l, v, k, set, max, hint, must }) {
  return <Row l={l} must={must} hint={hint} k={k}><Input k={k} value={v[k]} maxLength={max} onChange={(e) => set({ ...v, [k]: e.target.value })} aria-label={l} /></Row>
}

export function Money({ l, v, k, set, hint, must }) {
  return <Row l={l + ' (원)'} must={must} hint={hint} k={k}><Input k={k} inputMode="numeric" value={v[k] === '' ? '' : won(v[k])} onChange={(e) => { const n = e.target.value.replace(/\D/g, '').slice(0, 9); set({ ...v, [k]: n === '' ? '' : Number(n) }) }} aria-label={l} /></Row>
}

function Address({ l, v, set, keys: [zip, a1, a2], onError }) {
  const bad = useContext(Bad)[zip]
  const find = async () => {
    try {
      const a = await findAddress()
      if (a) set((x) => ({ ...x, [zip]: a.zipcode, [a1]: a.address1 }))
    } catch (e) {
      onError(e.message)
    }
  }
  return (
    <Row l={l} must k={zip}>
      <p className="ad-adr">{v[zip] ? `(${v[zip]}) ${v[a1]}` : <span className="sub">주소를 검색해 주십시오.</span>} <button type="button" className="btn sm" onClick={find} aria-invalid={bad ? true : undefined} aria-describedby={bad ? 'bad-' + zip : undefined}>주소 찾기</button></p>
      <input className="in" value={v[a2]} maxLength={200} onChange={(e) => set({ ...v, [a2]: e.target.value })} placeholder="상세 주소" aria-label={l + ' 상세'} />
    </Row>
  )
}
