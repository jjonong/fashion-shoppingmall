import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at } from './AdminApp.jsx'
import InspectReport from './InspectReport.jsx'
import '../../styles/inspect.css'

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
  const [full, setFull] = useState(false) // 문장을 더 넣으면 200자를 넘음
  const side = useRef(null)

  const load = useCallback(() => api(`/admin/products/${code}`).then(setData).catch((e) => setError(e.message)), [code])
  useEffect(() => { setData(null); setError(null); load() }, [load])

  // 오른쪽이 화면보다 길면 아래 끝이 보일 때까지 함께 움직이고 거기서 멈춤
  useEffect(() => {
    const el = side.current
    if (!el) return
    const put = () => { el.style.top = Math.min(20, innerHeight - el.offsetHeight - 20) + 'px' }
    const ro = new ResizeObserver(put)
    ro.observe(el)
    addEventListener('resize', put)
    return () => { ro.disconnect(); removeEventListener('resize', put) }
  }, [data])

  // 확인 항목을 체크하면 반려 사유에 그 문장을 넣고, 풀면 뺌 (직접 적은 글은 그대로)
  const pick = (fix, on) => {
    const next = on ? (reason.trim() ? reason.trim() + ' ' : '') + fix : reason.replace(fix, '').replace(/ {2,}/g, ' ').trim()
    setFull(next.length > 200)
    if (next.length <= 200) setReason(next)
  }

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
  const madeOf = f.materials.map((m) => `${name('PART', m.part)} ${name('MATERIAL', m.materialCode)}${m.ratio == null ? '' : ` ${m.ratio}%`}`).join(' · ') || '-'
  const care = Object.values(f.cares).map((c) => name('CARE', c)).join(' · ') || '-'
  return (
    <>
      <h1 className="pt">상품 검수 <small>{row.productCode}</small></h1>
      <div className="ad-prod in-prod">
        <div>
          <section className="box" data-f="images">
            <h3>사진 <small>{f.images.length}장</small></h3>
            <div className="ad-imgs">{p.imagePreviews.map((u, i) => <a key={i} href={u} target="_blank" rel="noreferrer"><img src={u} alt={`상품 사진 ${i + 1}`} loading="lazy" /></a>)}</div>
          </section>
          <section className="box" data-f="labels">
            <h3>라벨 사진 <small>{f.labels.length ? `${f.labels.length}장` : '없음'}</small></h3>
            {f.labels.length === 0 ? <p className="sub">라벨 사진이 등록되지 않았습니다. 소재와 제조국은 브랜드가 입력한 정보만 확인할 수 있습니다.</p> : (
              <div className="in-lab">
                <div>{f.labels.map((u, i) => <a key={u} href={u} target="_blank" rel="noreferrer" title="크게 보기"><img src={u} alt={`라벨 사진 ${i + 1}`} loading="lazy" /></a>)}</div>
                <table className="tb kv"><tbody>
                  <tr><th>소재</th><td>{madeOf}</td></tr>
                  <tr><th>고시 소재</th><td>{f.notice?.materialText || '-'}</td></tr>
                  <tr><th>제조국</th><td>{f.notice?.madeIn || '-'}</td></tr>
                  <tr><th>제조자</th><td>{f.notice?.manufacturerName || '-'}</td></tr>
                  <tr><th>세탁</th><td>{care}</td></tr>
                </tbody></table>
              </div>
            )}
          </section>
          <section className="box">
            <h3>기본 정보</h3>
            <table className="tb kv"><tbody>
              <tr data-f="productName"><th>상품 이름</th><td>{f.productName}</td></tr>
              <tr><th>브랜드</th><td>{row.brandNameEn} · {row.sellerName}{row.brandStatus !== 'ACTIVE' && <b className="pp-warn"> (운영 중이 아닌 브랜드)</b>}</td></tr>
              <tr data-f="category"><th>카테고리</th><td>{data.categoryPath} · {GENDER[f.gender]}</td></tr>
              <tr data-f="price"><th>가격</th><td>판매가 {won(f.salePrice)}원 / 정가 {won(f.listPrice)}원{f.listPrice > f.salePrice && ` (${Math.floor((1 - f.salePrice / f.listPrice) * 100)}% 할인)`}</td></tr>
              <tr><th>품번</th><td>{f.styleNo || '-'}</td></tr>
              <tr><th>판매 시작</th><td>{at(row.saleStartedAt)}</td></tr>
              <tr data-f="materials"><th>소재</th><td>{madeOf}</td></tr>
              <tr data-f="cares"><th>세탁</th><td>{care}</td></tr>
            </tbody></table>
          </section>
          <section className="box" data-f="stock">
            <h3>옵션 <small>{f.options.length}개</small></h3>
            <div className="tb-scroll"><table className="tb">
              <thead><tr><th>컬러</th><th>사이즈</th><th>추가 금액</th><th>재고</th><th>판매</th></tr></thead>
              <tbody>{f.options.map((o, i) => <tr key={i}><td>{f.colors[o.color]?.name} <small>({name('COLOR', f.colors[o.color]?.colorCode)})</small></td><td>{f.sizes[o.size]?.label}</td><td>{won(o.extraPrice)}</td><td>{o.stock}</td><td>{o.active ? '판매중' : '중지'}</td></tr>)}</tbody>
            </table></div>
          </section>
          {items.length > 0 && (
            <section className="box" data-f="measures">
              <h3>실측 <small>cm</small></h3>
              <div className="tb-scroll"><table className="tb">
                <thead><tr><th>사이즈</th>{items.map((c) => <th key={c}>{name('MEASURE', c)}</th>)}</tr></thead>
                <tbody>{f.sizes.map((s, i) => <tr key={i}><th>{s.label}</th>{items.map((c) => <td key={c}>{f.measures.find((m) => m.size === i && m.item === c)?.value ?? '-'}</td>)}</tr>)}</tbody>
              </table></div>
            </section>
          )}
          <section className="box" data-f="notice">
            <h3>상품 정보 고시 <small>{f.notice ? name('NOTICE', f.notice.noticeType) : '없음'}</small></h3>
            {f.notice && <table className="tb kv"><tbody>{NOTICE.filter(([k]) => f.notice[k]).map(([k, l]) => <tr key={k} data-f={k === 'manufacturerName' ? 'manufacturer' : k}><th>{l}</th><td>{f.notice[k]}</td></tr>)}{f.notice.warrantyCard != null && <tr><th>보증서</th><td>{f.notice.warrantyCard ? '제공' : '제공 안 함'}</td></tr>}</tbody></table>}
          </section>
          <section className="box" data-f="detail">
            <h3>상세 설명</h3>
            {/* 서버가 저장할 때 허용한 태그만 남긴 HTML */}
            <div className="de-pv ad-detail" dangerouslySetInnerHTML={{ __html: f.detailHtml }} />
          </section>
        </div>
        <aside className="ad-side" ref={side}>
          <section className="box">
            <h3>검수 <span className={'st st-' + st}>{p.inspectText}</span></h3>
            {error && <div className="msg err">{error}</div>}
            <InspectReport key={code} code={code} checks={p.checks} ai={data.ai} waiting={st === 'PENDING'} reason={reason} onPick={st === 'REJECTED' ? null : pick} />
            {st === 'REJECTED' ? <p className="sub">반려된 상품입니다. 브랜드가 수정 사항을 저장하면 검수 대기 상태로 전환됩니다.</p> : (
              <>
                <p className="sub">{st === 'PENDING' ? '승인 시 판매 시작일시부터 고객에게 공개됩니다.' : '승인 취소 시 즉시 비공개로 전환되며 브랜드가 상품 정보를 수정하면 재검수합니다.'}</p>
                {st === 'PENDING' && <button type="button" className="btn blk full" disabled={busy} onClick={() => decide(true)}>승인</button>}
                <textarea className="in ta" rows="6" maxLength={200} value={reason} onChange={(e) => { setReason(e.target.value); setFull(false) }} placeholder="반려 사유 (브랜드 화면에 보임)" aria-label="반려 사유" />
                <p className="in-why"><span role="status">{full && '입력 한도 200자를 초과했습니다. 사유를 축약해 주십시오.'}</span><span>{reason.length}/200</span></p>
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
