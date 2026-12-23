import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { findAddress } from '../../postcode.js'
import { TempPassword } from './TempPassword.jsx'

const SELLER = { sellerId: '', sellerName: '', ceoName: '', bizRegNo: '', mailOrderNo: '', taxType: 'GENERAL', bizZipcode: '', bizAddress1: '', bizAddress2: '', csPhone: '', csEmail: '', contractStartDate: '' }
const BRAND = { brandId: '', brandNameKo: '', brandNameEn: '', brandType: 'DESIGNER', description: '', asManagerName: '', asPhone: '', qualityWarranty: '소비자분쟁해결기준(공정거래위원회 고시)에 따름', baseShippingFee: 3000, freeShippingMinAmount: 50000, jejuExtraFee: 3000, remoteExtraFee: 5000, returnShippingFee: 3000, exchangeShippingFee: 6000, returnZipcode: '', returnAddress1: '', returnAddress2: '' }
export const MASTER = { brandUserId: '', name: '', email: '', phone: '' }
const TYPES = { DESIGNER: '디자이너', IMPORT: '수입' }

/**
 * 입점사·브랜드 입력 화면. mode: register(신규 입점) · seller(입점사 정보) · brandNew(브랜드 추가) · brand(브랜드 정보)
 */
export default function AdminSellerForm({ mode }) {
  const { id, brandId } = useParams()
  const navigate = useNavigate()
  const [s, setS] = useState(SELLER)
  const [b, setB] = useState(BRAND)
  const [m, setM] = useState(MASTER)
  const [rate, setRate] = useState('')
  const [ready, setReady] = useState(mode === 'register' || mode === 'brandNew')
  const [msg, setMsg] = useState(null)
  const [issued, setIssued] = useState(null)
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
      if (mode === 'register') {
        setIssued(await api('/admin/sellers', { method: 'POST', body: { seller: { ...s, contractStartDate: s.contractStartDate || null }, commissionRate: rate || null, brand, master: m } }))
      } else {
        const body = mode === 'seller' ? { ...s, contractStartDate: null } : brand
        await api(mode === 'seller' ? base : mode === 'brandNew' ? base + '/brands' : `${base}/brands/${brandId}`, { method: 'POST', body })
        navigate(base)
      }
    } catch (err) {
      setMsg(err.message)
    } finally {
      window.scrollTo(0, 0)
      setBusy(false)
    }
  }

  const title = { register: '신규 입점 등록', seller: '입점사 정보 수정', brandNew: '브랜드 추가', brand: '브랜드 정보 수정' }[mode]
  if (issued) {
    return (
      <>
        <h1 className="pt">입점 등록 완료</h1>
        <TempPassword issued={issued} />
        <p className="sub">브랜드는 오픈 준비 상태라 아직 쇼핑몰에 보이지 않습니다. 대표 관리자가 상품을 등록하고 검수가 끝나면 입점사 화면에서 운영을 시작해 주세요. 정산 계좌도 입점사 화면에서 등록합니다.</p>
        <p><Link className="btn sm blk" to={`/admin/sellers/${s.sellerId.trim()}`}>입점사 보기</Link></p>
      </>
    )
  }
  const seller = mode === 'register' || mode === 'seller'
  const brand = !seller || mode === 'register'
  return (
    <>
      <h1 className="pt">{title}</h1>
      <p><Link className="lnk" to={mode === 'register' ? '/admin/sellers' : base}>{mode === 'register' ? '입점사 목록' : '입점사로 돌아가기'}</Link></p>
      {msg && <div className="msg err">{msg}</div>}
      {ready && (
        <form className="p-form ad-reg" onSubmit={submit}>
          {seller && (
            <Section title="입점사">
              {mode === 'register' ? <Text l="입점사 아이디" v={s} k="sellerId" set={setS} max={30} hint="영문 소문자·숫자·하이픈 4~30자, 등록한 뒤 바꿀 수 없음" must /> : <Row l="입점사 아이디">{s.sellerId}</Row>}
              <Text l="입점사 이름 (상호)" v={s} k="sellerName" set={setS} max={100} must />
              <Text l="대표자" v={s} k="ceoName" set={setS} max={50} must />
              {mode === 'register' ? <Text l="사업자등록번호" v={s} k="bizRegNo" set={setS} max={12} hint="숫자 10자리, 등록한 뒤 바꿀 수 없음" must /> : <Row l="사업자등록번호">{s.bizRegNo} <small className="sub">사업자가 바뀌면 새로 입점 등록합니다.</small></Row>}
              <Row l="과세 유형"><select value={s.taxType} onChange={(e) => setS({ ...s, taxType: e.target.value })} aria-label="과세 유형"><option value="GENERAL">일반 과세</option><option value="SIMPLE">간이 과세</option><option value="EXEMPT">면세</option></select></Row>
              <Text l="통신판매업 신고번호" v={s} k="mailOrderNo" set={setS} max={30} hint="신고 면제면 비움" />
              <Address l="사업장 주소" v={s} set={setS} keys={['bizZipcode', 'bizAddress1', 'bizAddress2']} onError={setMsg} />
              <Text l="고객센터 전화번호" v={s} k="csPhone" set={setS} max={20} hint="상품 상세의 판매자 정보에 보임" must />
              <Text l="고객센터 이메일" v={s} k="csEmail" set={setS} max={100} must />
              {mode === 'register' && (
                <>
                  <Row l="계약 시작일" must><input className="in" type="date" value={s.contractStartDate} onChange={(e) => setS({ ...s, contractStartDate: e.target.value })} aria-label="계약 시작일" /></Row>
                  <Row l="수수료율 (%)" must><input className="in" inputMode="decimal" value={rate} onChange={(e) => setRate(e.target.value.replace(/[^\d.]/g, ''))} aria-label="수수료율" /><small className="sub">계약 시작일부터 적용, 부가세 별도</small></Row>
                </>
              )}
            </Section>
          )}
          {brand && (
            <>
              <Section title={mode === 'register' ? '첫 브랜드' : '브랜드'}>
                {mode === 'brand' ? <Row l="브랜드 아이디">{b.brandId}</Row> : <Text l="브랜드 아이디" v={b} k="brandId" set={setB} max={30} hint="브랜드관 주소, 영문 소문자·숫자·하이픈 4~30자, 등록한 뒤 바꿀 수 없음" must />}
                <Text l="브랜드 영문명" v={b} k="brandNameEn" set={setB} max={100} hint="쇼핑몰에 크게 보이는 이름" must />
                <Text l="브랜드 한글명" v={b} k="brandNameKo" set={setB} max={100} must />
                {mode !== 'brand' && <Row l="브랜드 유형"><select value={b.brandType} onChange={(e) => setB({ ...b, brandType: e.target.value })} aria-label="브랜드 유형">{Object.entries(TYPES).map(([k, l]) => <option key={k} value={k}>{l}</option>)}</select></Row>}
                <Row l="소개"><textarea className="in pf-wide" rows="3" maxLength={1000} value={b.description} onChange={(e) => setB({ ...b, description: e.target.value })} aria-label="소개" /></Row>
                <Text l="A/S 책임자" v={b} k="asManagerName" set={setB} max={100} hint="상품을 등록할 때 정보 고시에 기본으로 들어감" must />
                <Text l="A/S 전화번호" v={b} k="asPhone" set={setB} max={20} must />
                <Text l="품질보증기준" v={b} k="qualityWarranty" set={setB} max={500} must />
              </Section>
              <Section title="배송 정책">
                <Money l="기본 배송비" v={b} k="baseShippingFee" set={setB} hint="0이면 늘 무료 배송" />
                <Money l="무료 배송 기준 금액" v={b} k="freeShippingMinAmount" set={setB} hint="비우면 기준 없음" />
                <Money l="제주 추가 배송비" v={b} k="jejuExtraFee" set={setB} hint="무료 배송이어도 받음" />
                <Money l="도서산간 추가 배송비" v={b} k="remoteExtraFee" set={setB} />
                <Money l="반품 배송비 (편도)" v={b} k="returnShippingFee" set={setB} />
                <Money l="교환 배송비 (왕복)" v={b} k="exchangeShippingFee" set={setB} />
                <Address l="반품 주소" v={b} set={setB} keys={['returnZipcode', 'returnAddress1', 'returnAddress2']} onError={setMsg} />
              </Section>
            </>
          )}
          {mode === 'register' && (
            <Section title="대표 관리자" note="브랜드 관리자 센터에 로그인할 계정입니다. 등록하면 임시 비밀번호를 한 번 보여 줍니다.">
              <Text l="아이디" v={m} k="brandUserId" set={setM} max={20} hint="영문 소문자로 시작, 영문 소문자·숫자·밑줄 4~20자" must />
              <Text l="이름" v={m} k="name" set={setM} max={50} must />
              <Text l="이메일" v={m} k="email" set={setM} max={100} must />
              <Text l="휴대폰 번호" v={m} k="phone" set={setM} max={13} hint="로그인할 때 인증번호를 받을 번호" must />
            </Section>
          )}
          <div className="p-acts">
            <button type="submit" className="btn blk" disabled={busy}>{mode === 'register' ? '입점 등록' : '저장'}</button>
          </div>
        </form>
      )}
    </>
  )
}

export function Section({ title, note, children }) {
  return <section className="box"><h3>{title}</h3>{note && <p className="sub">{note}</p>}<table className="tb kv"><tbody>{children}</tbody></table></section>
}

export function Row({ l, must, children }) {
  return <tr><th>{l}{must && <b className="pp-warn"> *</b>}</th><td>{children}</td></tr>
}

export function Text({ l, v, k, set, max, hint, must }) {
  return <Row l={l} must={must}><input className="in" value={v[k]} maxLength={max} onChange={(e) => set({ ...v, [k]: e.target.value })} aria-label={l} />{hint && <small className="sub">{hint}</small>}</Row>
}

export function Money({ l, v, k, set, hint, must }) {
  return <Row l={l + ' (원)'} must={must}><input className="in" inputMode="numeric" value={v[k] === '' ? '' : won(v[k])} onChange={(e) => { const n = e.target.value.replace(/\D/g, '').slice(0, 9); set({ ...v, [k]: n === '' ? '' : Number(n) }) }} aria-label={l} />{hint && <small className="sub">{hint}</small>}</Row>
}

function Address({ l, v, set, keys: [zip, a1, a2], onError }) {
  const find = async () => {
    try {
      const a = await findAddress()
      if (a) set((x) => ({ ...x, [zip]: a.zipcode, [a1]: a.address1 }))
    } catch (e) {
      onError(e.message)
    }
  }
  return (
    <Row l={l} must>
      <p className="ad-adr">{v[zip] ? `(${v[zip]}) ${v[a1]}` : <span className="sub">주소를 찾아 주세요.</span>} <button type="button" className="btn sm" onClick={find}>주소 찾기</button></p>
      <input className="in" value={v[a2]} maxLength={200} onChange={(e) => set({ ...v, [a2]: e.target.value })} placeholder="상세 주소" aria-label={l + ' 상세'} />
    </Row>
  )
}
