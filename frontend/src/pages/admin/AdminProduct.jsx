import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at } from './AdminApp.jsx'

const GENDER = { WOMEN: '여성', MEN: '남성', UNISEX: '남녀공용' }
const NOTICE = [['itemKind', '종류'], ['materialText', '소재'], ['colorText', '색상'], ['sizeText', '치수'], ['weightText', '중량'], ['manufacturerName', '제조자'],
  ['importerName', '수입자'], ['madeIn', '제조국'], ['careText', '취급 시 주의사항'], ['manufacturedYm', '제조연월'], ['specText', '주요 사양'],
  ['qualityWarranty', '품질보증기준'], ['asManagerName', 'A/S 책임자'], ['asPhone', 'A/S 전화번호']]

/** 상품 검수: 브랜드가 등록한 모든 값을 보고 승인·반려. 승인한 상품은 문제가 발견되면 승인 취소 */
export default function AdminProduct() {
  const { code } = useParams()
  const navigate = useNavigate()
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)

  const load = useCallback(() => api(`/admin/products/${code}`).then(setData).catch((e) => setError(e.message)), [code])
  useEffect(() => { setData(null); setError(null); load() }, [load])

  const decide = async (approve) => {
    setBusy(true)
    setError(null)
    try {
      await api(`/admin/products/${code}/inspect`, { method: 'POST', body: { approve, reason } })
      navigate('/admin/products', { state: { msg: `${code} ${data.row.productName}: ${approve ? '승인' : '반려'}했습니다.` } })
    } catch (e) {
      setError(e.message)
      setBusy(false)
      load()
    }
  }

  if (!data) return <><h1 className="pt">상품 검수</h1>{error && <div className="msg err">{error}</div>}</>
  const { row, product: p, names } = data
  const f = p.form
  const name = (kind, c) => names[kind + ':' + c] || c
  const items = [...new Set(f.measures.map((m) => m.item))]
  const st = row.inspectStatus
  return (
    <>
      <h1 className="pt">상품 검수 <small>{row.productCode}</small></h1>
      <div className="ad-prod">
        <div>
          <section className="box">
            <h3>사진 <small>{f.images.length}장</small></h3>
            <div className="ad-imgs">{p.imagePreviews.map((u, i) => <a key={i} href={u} target="_blank" rel="noreferrer"><img src={u} alt={`상품 사진 ${i + 1}`} loading="lazy" /></a>)}</div>
          </section>
          <section className="box">
            <h3>기본 정보</h3>
            <table className="tb kv"><tbody>
              <tr><th>상품 이름</th><td>{f.productName}</td></tr>
              <tr><th>브랜드</th><td>{row.brandNameEn} · {row.sellerName}{row.brandStatus !== 'ACTIVE' && <b className="pp-warn"> (운영 중이 아닌 브랜드)</b>}</td></tr>
              <tr><th>카테고리</th><td>{data.categoryPath} · {GENDER[f.gender]}</td></tr>
              <tr><th>가격</th><td>판매가 {won(f.salePrice)}원 / 정가 {won(f.listPrice)}원{f.listPrice > f.salePrice && ` (${Math.floor((1 - f.salePrice / f.listPrice) * 100)}% 할인)`}</td></tr>
              <tr><th>품번</th><td>{f.styleNo || '-'}</td></tr>
              <tr><th>판매 시작</th><td>{at(row.saleStartedAt)}</td></tr>
              <tr><th>소재</th><td>{f.materials.map((m) => `${name('PART', m.part)} ${name('MATERIAL', m.materialCode)}${m.ratio == null ? '' : ` ${m.ratio}%`}`).join(' · ') || '-'}</td></tr>
              <tr><th>세탁</th><td>{Object.values(f.cares).map((c) => name('CARE', c)).join(' · ') || '-'}</td></tr>
            </tbody></table>
          </section>
          <section className="box">
            <h3>옵션 <small>{f.options.length}개</small></h3>
            <div className="tb-scroll"><table className="tb">
              <thead><tr><th>컬러</th><th>사이즈</th><th>추가 금액</th><th>재고</th><th>판매</th></tr></thead>
              <tbody>{f.options.map((o, i) => <tr key={i}><td>{f.colors[o.color]?.name} <small>({name('COLOR', f.colors[o.color]?.colorCode)})</small></td><td>{f.sizes[o.size]?.label}</td><td>{won(o.extraPrice)}</td><td>{o.stock}</td><td>{o.active ? '판매중' : '중지'}</td></tr>)}</tbody>
            </table></div>
          </section>
          {items.length > 0 && (
            <section className="box">
              <h3>실측 <small>cm</small></h3>
              <div className="tb-scroll"><table className="tb">
                <thead><tr><th>사이즈</th>{items.map((c) => <th key={c}>{name('MEASURE', c)}</th>)}</tr></thead>
                <tbody>{f.sizes.map((s, i) => <tr key={i}><th>{s.label}</th>{items.map((c) => <td key={c}>{f.measures.find((m) => m.size === i && m.item === c)?.value ?? '-'}</td>)}</tr>)}</tbody>
              </table></div>
            </section>
          )}
          <section className="box">
            <h3>상품 정보 고시 <small>{f.notice ? name('NOTICE', f.notice.noticeType) : '없음'}</small></h3>
            {f.notice && <table className="tb kv"><tbody>{NOTICE.filter(([k]) => f.notice[k]).map(([k, l]) => <tr key={k}><th>{l}</th><td>{f.notice[k]}</td></tr>)}{f.notice.warrantyCard != null && <tr><th>보증서</th><td>{f.notice.warrantyCard ? '제공' : '제공 안 함'}</td></tr>}</tbody></table>}
          </section>
          <section className="box">
            <h3>상세 설명</h3>
            {/* 서버가 저장할 때 허용한 태그만 남긴 HTML */}
            <div className="de-pv ad-detail" dangerouslySetInnerHTML={{ __html: f.detailHtml }} />
          </section>
        </div>
        <aside className="ad-side">
          <section className="box">
            <h3>검수 <span className={'st st-' + st}>{p.inspectText}</span></h3>
            {error && <div className="msg err">{error}</div>}
            {st === 'REJECTED' ? <p className="sub">반려된 상품입니다.<br />브랜드에서 상품 정보를 수정해 저장하면 검수 대기 상태로 변경됩니다.</p> : (
              <>
                <p className="sub">{st === 'PENDING' ? '승인 시 판매 시작일시부터 쇼핑몰에 공개됩니다.' : '승인을 취소하면 상품이 즉시 비공개로 전환됩니다.\n브랜드에서 상품을 수정하면 재검수가 진행됩니다.'}</p>
                {st === 'PENDING' && <button type="button" className="btn blk full" disabled={busy} onClick={() => decide(true)}>승인</button>}
                <textarea className="in ta" rows="3" maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="반려 사유 (브랜드 화면에 보임)" aria-label="반려 사유" />
                <button type="button" className="btn full" disabled={busy || !reason.trim()} onClick={() => decide(false)}>{st === 'PENDING' ? '반려' : '승인 취소'}</button>
              </>
            )}
          </section>
          <section className="box">
            <h3>검수 이력</h3>
            <ol className="ih">{p.history.map((h, i) => <li key={i}>{at(h.at)} <b>{h.actionText}</b> {h.actorText}{h.reason && <> · {h.reason}</>}</li>)}</ol>
          </section>
          <Link className="btn full" to="/admin/products">목록</Link>
        </aside>
      </div>
    </>
  )
}
