import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../../api.js'
import { dt, usePartner } from './PartnerApp.jsx'

// 상품 등록·수정 (시안 partner-product-new.html · partner-product-edit.html): 같은 폼.
// 컬러·사이즈는 화면 안에서 key로 구분하고, 저장할 때 배열 위치로 바꿔 보냄(옵션·이미지·실측이 위치로 가리킴).
// 등록된 컬러·사이즈·옵션은 지우지 않음(옵션은 판매 중지), 재고는 화면을 열 때 값과의 차이만큼 서버가 더하고 뺌.

let seq = 0
const uid = (p) => `${p}n${++seq}`
const digits = (s) => String(s ?? '').replace(/[^0-9]/g, '')
const NOTICE_ROWS = {
  itemKind: ['BAG', 'FASHION_ACC'],
  colorText: ['CLOTHING', 'SHOES', 'BAG'],
  weightText: ['JEWELRY_WATCH'],
  manufacturedYm: ['CLOTHING'],
  specText: ['JEWELRY_WATCH'],
}
const has = (field, type) => !NOTICE_ROWS[field] || NOTICE_ROWS[field].includes(type)
const EMPTY_NOTICE = { noticeType: '', itemKind: '', materialText: '', colorText: '', sizeText: '', weightText: '', manufacturerName: '', importerName: '', madeIn: '', careText: '', manufacturedYm: '', specText: '', warrantyCard: false, qualityWarranty: '', asManagerName: '', asPhone: '' }

/** 사진 파일 → 회전을 맞춘 JPEG Blob (폭 1600px, 높이 12000px 이하) */
async function shrink(file) {
  const bmp = await createImageBitmap(file, { imageOrientation: 'from-image' })
  const scale = Math.min(1, 1600 / bmp.width, 12000 / bmp.height)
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

async function upload(file) {
  const form = new FormData()
  form.append('file', await shrink(file), 'photo.jpg')
  const res = await fetch('/api/partner/images', { method: 'POST', headers: { 'X-Requested-With': 'fetch' }, body: form })
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || '사진을 올리지 못했습니다.')
  return data.url
}

/** 서버(DetailHtml)와 같은 규칙으로 상세 본문 정리: 편집기에 넣기·미리 보기 전에 */
export function cleanDetail(html) {
  const doc = new DOMParser().parseFromString(`<body>${html || ''}</body>`, 'text/html')
  const out = document.createElement('div')
  const MAP = { P: 'p', DIV: 'p', H1: 'h3', H2: 'h3', H3: 'h3', H4: 'h3', H5: 'h3', H6: 'h3', B: 'b', STRONG: 'strong' }
  const DROP = ['SCRIPT', 'STYLE', 'IFRAME', 'OBJECT', 'EMBED', 'TEMPLATE', 'NOSCRIPT', 'SVG', 'MATH']
  const walk = (from, to) => {
    from.childNodes.forEach((n) => {
      if (n.nodeType === 3) { to.appendChild(document.createTextNode(n.textContent)); return }
      if (n.nodeType !== 1) return
      const tag = n.tagName.toUpperCase()
      if (DROP.includes(tag)) return
      if (tag === 'BR' || tag === 'HR') { to.appendChild(document.createElement(tag.toLowerCase())); return }
      if (tag === 'IMG') {
        const src = n.getAttribute('src') || ''
        if (src.startsWith('/api/files/products/') || src.startsWith('https://images.unsplash.com/')) {
          const img = document.createElement('img')
          img.setAttribute('src', src)
          to.appendChild(img)
        }
        return
      }
      if (MAP[tag]) { const el = document.createElement(MAP[tag]); walk(n, el); to.appendChild(el); return }
      walk(n, to)
    })
  }
  walk(doc.body, out)
  return out.innerHTML
}

export default function PartnerProductForm() {
  const { code } = useParams()
  const editing = Boolean(code)
  const { user } = usePartner()
  const navigate = useNavigate()
  const [refs, setRefs] = useState(null)
  const [meta, setMeta] = useState(null) // 수정: 검수 상태 등
  const [f, setF] = useState(null)
  const [html, setHtml] = useState('')
  const [tab, setTab] = useState('ed')
  const [error, setError] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const [uploading, setUploading] = useState(0)
  const editorRef = useRef(null)
  const rangeRef = useRef(null)
  const [newColor, setNewColor] = useState({ name: '', colorCode: '' })
  const [newSize, setNewSize] = useState('')
  const [ai, setAi] = useState({ points: '', busy: false, error: '', checks: [], before: null }) // 상세 설명 AI 초안

  useEffect(() => {
    let alive = true
    setError(null)
    Promise.all([api('/partner/products/form'), editing ? api(`/partner/products/${code}`) : Promise.resolve(null)]).then(([r, e]) => {
      if (!alive) return
      setRefs(r)
      if (e) {
        setMeta(e)
        setF(fromServer(e))
        setHtml(cleanDetail(e.form.detailHtml))
      } else {
        const b = r.brands[0]
        setF({
          brandId: b?.brandId || '', categoryCode: '', productName: '', styleNo: '', gender: 'WOMEN', listPrice: '', salePrice: '', saleStartedAt: '',
          exclusive: false, status: 'ACTIVE', images: [], listImageUrl: null, listPreview: null, colors: [], sizes: [], options: {}, excluded: {},
          materials: [{ key: uid('m'), part: 'OUTER', materialCode: '', ratio: '' }], cares: {}, measures: {},
          notice: { ...EMPTY_NOTICE, asManagerName: b?.asManagerName || '', asPhone: b?.asPhone || '', qualityWarranty: b?.qualityWarranty || '' },
          stockReason: '',
        })
        setHtml('')
      }
    }).catch((e) => alive && setError(e.message))
    return () => { alive = false }
  }, [code, editing])

  useEffect(() => { document.title = (editing ? `상품 수정 ${code}` : '상품 등록') + ' · 브랜드 관리자 센터' }, [editing, code])

  // 편집 탭으로 돌아오면 본문을 편집기에 넣음
  useEffect(() => {
    if (tab === 'ed' && editorRef.current && editorRef.current.innerHTML !== html) editorRef.current.innerHTML = html
  }, [tab, html, f === null])

  const category = useMemo(() => refs?.categories.find((c) => c.code === f?.categoryCode) || null, [refs, f?.categoryCode])
  const groups = useMemo(() => {
    const m = new Map()
    refs?.categories.forEach((c) => {
      const [top, ...rest] = c.path.split(' > ')
      if (!m.has(top)) m.set(top, [])
      m.get(top).push({ ...c, label: rest.join(' > ') })
    })
    return [...m.entries()]
  }, [refs])

  if (error && !f) return <><h1 className="pt">{editing ? '상품 수정' : '상품 등록'}</h1><div className="msg err">{error}</div></>
  if (!refs || !f) return <h1 className="pt">{editing ? '상품 수정' : '상품 등록'}</h1>

  const set = (patch) => setF((v) => ({ ...v, ...patch }))
  const setNotice = (patch) => setF((v) => ({ ...v, notice: { ...v.notice, ...patch } }))
  const optKey = (c, s) => `${c.key}|${s.key}`
  const combos = f.colors.flatMap((c) => f.sizes.map((s) => ({ c, s, key: optKey(c, s) })))
  const opt = (k) => f.options[k] || { optionNo: null, extraPrice: '0', stock: '0', baseStock: null, active: true }
  const setOpt = (k, patch) => setF((v) => ({ ...v, options: { ...v.options, [k]: { ...opt(k), ...(v.options[k] || {}), ...patch } } }))
  const stockChanged = combos.some(({ key }) => { const o = f.options[key]; return o?.optionNo && Number(digits(o.stock)) !== o.baseStock })
  const rate = f.listPrice && f.salePrice && Number(f.listPrice) > Number(f.salePrice) ? Math.floor((1 - Number(f.salePrice) / Number(f.listPrice)) * 100) : 0
  const brand = refs.brands.find((b) => b.brandId === f.brandId)
  const careName = (g, c) => refs.cares.find((x) => x.group === g)?.codes.find((x) => x.code === c)?.name

  const pickCategory = (codeValue) => {
    const c = refs.categories.find((x) => x.code === codeValue)
    set({ categoryCode: codeValue })
    if (c) setNotice({ noticeType: c.defaultNoticeType })
  }

  // ----- 사진 -----
  const addImages = async (files) => {
    setError(null)
    const list = [...files].slice(0, 10 - f.images.length)
    setUploading((n) => n + list.length)
    for (const file of list) {
      try {
        const url = await upload(file)
        setF((v) => ({ ...v, images: [...v.images, { url, preview: url, colorKey: null }] }))
      } catch (e) {
        setError(e.message)
      } finally {
        setUploading((n) => n - 1)
      }
    }
  }
  const moveImage = (i, d) => setF((v) => {
    const imgs = [...v.images]
    const j = i + d
    if (j < 0 || j >= imgs.length) return v
    ;[imgs[i], imgs[j]] = [imgs[j], imgs[i]]
    return { ...v, images: imgs }
  })
  const setListImage = async (file) => {
    setError(null)
    setUploading((n) => n + 1)
    try {
      const url = await upload(file)
      set({ listImageUrl: url, listPreview: url })
    } catch (e) {
      setError(e.message)
    } finally {
      setUploading((n) => n - 1)
    }
  }

  // ----- 상세 설명 편집기 -----
  const syncFromEditor = () => { if (editorRef.current) setHtml(editorRef.current.innerHTML) }
  const switchTab = (t) => {
    if (tab === 'ed') syncFromEditor()
    if (tab === 'src') setHtml((h) => cleanDetail(h))
    setTab(t)
  }
  const saveRange = () => {
    const sel = window.getSelection()
    if (sel.rangeCount && editorRef.current?.contains(sel.anchorNode)) rangeRef.current = sel.getRangeAt(0)
  }
  const cmd = (name, value) => {
    editorRef.current?.focus()
    if (rangeRef.current) { const sel = window.getSelection(); sel.removeAllRanges(); sel.addRange(rangeRef.current) }
    document.execCommand(name, false, value)
    syncFromEditor()
  }
  const insertDetailImages = async (files) => {
    setError(null)
    setUploading((n) => n + files.length)
    for (const file of [...files]) {
      try {
        const url = await upload(file)
        if (tab === 'ed') cmd('insertImage', url)
        else setHtml((h) => h + `<img src="${url}">`)
      } catch (e) {
        setError(e.message)
      } finally {
        setUploading((n) => n - 1)
      }
    }
  }

  // AI 초안은 지금 본문 위에 넣음 (넣은 이미지와 글은 그대로)
  const draftDetail = async () => {
    if (tab === 'ed') syncFromEditor()
    setAi((a) => ({ ...a, busy: true, error: '' }))
    try {
      const d = await api('/partner/ai/description', { method: 'POST', body: { form: toBody(), points: ai.points } })
      setHtml((h) => {
        setAi((a) => ({ ...a, busy: false, checks: d.checks, before: h }))
        return d.text + h
      })
    } catch (e) {
      setAi((a) => ({ ...a, busy: false, error: e.message }))
    }
  }
  const undoDraft = () => { setHtml(ai.before); setAi((a) => ({ ...a, before: null, checks: [] })) }

  // ----- 컬러·사이즈 -----
  const addColor = () => {
    const name = newColor.name.trim()
    if (!name || !newColor.colorCode) { setError('컬러 이름과 표준 색상을 넣어 주세요.'); return }
    if (f.colors.some((c) => c.name.trim().toLowerCase() === name.toLowerCase())) { setError('같은 컬러가 이미 있습니다.'); return }
    setError(null)
    set({ colors: [...f.colors, { key: uid('c'), colorNo: null, name, colorCode: newColor.colorCode }] })
    setNewColor({ name: '', colorCode: '' })
  }
  const addSizes = (labels) => {
    const now = new Set(f.sizes.map((s) => s.label.trim().toLowerCase()))
    const add = labels.map((l) => l.trim()).filter((l) => l && !now.has(l.toLowerCase()))
    if (add.length) set({ sizes: [...f.sizes, ...add.map((label) => ({ key: uid('s'), sizeNo: null, label }))] })
    setNewSize('')
  }
  const removeColor = (key) => set({ colors: f.colors.filter((c) => c.key !== key), images: f.images.map((i) => (i.colorKey === key ? { ...i, colorKey: null } : i)) })
  const removeSize = (key) => set({ sizes: f.sizes.filter((s) => s.key !== key) })
  const moveIn = (field, i, d) => setF((v) => {
    const list = [...v[field]]
    const j = i + d
    if (j < 0 || j >= list.length) return v
    ;[list[i], list[j]] = [list[j], list[i]]
    return { ...v, [field]: list }
  })

  // ----- 소재 -----
  const setMaterial = (key, patch) => set({ materials: f.materials.map((m) => (m.key === key ? { ...m, ...patch } : m)) })
  const partSum = (part) => f.materials.filter((m) => m.part === part && m.materialCode && m.ratio !== '').reduce((a, m) => a + Number(m.ratio), 0)
  const partsUsed = [...new Set(f.materials.filter((m) => m.materialCode).map((m) => m.part))]

  // ----- 고시 채우기 -----
  const fillNotice = () => {
    const matName = (c) => refs.materials.find((m) => m.code === c)?.name || c
    const partName = (p) => refs.parts.find((x) => x.code === p)?.name || p
    const material = partsUsed.map((p) => `${partName(p)}: ` + f.materials.filter((m) => m.part === p && m.materialCode)
      .map((m) => matName(m.materialCode) + (m.ratio !== '' ? ` ${m.ratio}%` : '')).join(', ')).join(' / ')
    const careText = Object.entries(f.cares).filter(([, c]) => c).map(([g, c]) => careName(g, c)).join(', ')
    setNotice({
      materialText: material || f.notice.materialText,
      colorText: f.colors.map((c) => c.name).join(', ') || f.notice.colorText,
      sizeText: f.sizes.length ? f.sizes.map((s) => s.label).join(', ') + (category?.measureItems.length ? ' (상세 사이즈 표 참고)' : '') : f.notice.sizeText,
      careText: careText || f.notice.careText,
    })
  }
  const copyBrand = () => brand && setNotice({ asManagerName: brand.asManagerName || '', asPhone: brand.asPhone || '', qualityWarranty: brand.qualityWarranty || '' })

  // ----- 저장 -----
  const toBody = () => {
    const ci = (key) => f.colors.findIndex((c) => c.key === key)
    const detail = tab === 'ed' && editorRef.current ? editorRef.current.innerHTML : html
    const options = combos.filter(({ key }) => !f.excluded[key] || f.options[key]?.optionNo).map(({ c, s, key }) => {
      const o = opt(key)
      return { optionNo: o.optionNo, color: f.colors.indexOf(c), size: f.sizes.indexOf(s), extraPrice: Number(digits(o.extraPrice) || 0), stock: Number(digits(o.stock) || 0), baseStock: o.baseStock, active: o.active }
    })
    const measures = []
    f.sizes.forEach((s, si) => category?.measureItems.forEach((it) => {
      const v = f.measures[`${s.key}|${it.code}`]
      if (v !== undefined && String(v).trim() !== '') measures.push({ size: si, item: it.code, value: Number(v) })
    }))
    const n = f.notice
    const blank = (s) => (s === '' ? null : s)
    return {
      brandId: f.brandId, categoryCode: f.categoryCode, productName: f.productName, styleNo: blank(f.styleNo), gender: f.gender,
      listPrice: f.listPrice === '' ? null : Number(f.listPrice), salePrice: f.salePrice === '' ? null : Number(f.salePrice),
      saleStartedAt: blank(f.saleStartedAt), exclusive: f.exclusive, status: editing ? f.status : null,
      images: f.images.map((i) => ({ url: i.url, color: i.colorKey ? ci(i.colorKey) : null })), listImageUrl: f.listImageUrl, detailHtml: detail,
      colors: f.colors.map((c) => ({ colorNo: c.colorNo, name: c.name, colorCode: c.colorCode })),
      sizes: f.sizes.map((s) => ({ sizeNo: s.sizeNo, label: s.label })), options,
      materials: f.materials.filter((m) => m.materialCode).map((m) => ({ part: m.part, materialCode: m.materialCode, ratio: m.ratio === '' ? null : Number(m.ratio) })),
      cares: f.cares, measures,
      notice: { ...Object.fromEntries(Object.entries(n).map(([k, v]) => [k, typeof v === 'string' ? blank(v.trim()) : v])), noticeType: n.noticeType || null },
      stockReason: blank(f.stockReason.trim()),
    }
  }
  const save = async () => {
    setError(null)
    setMsg(null)
    if (uploading > 0) { setError('사진을 올리는 중입니다. 잠시 뒤 다시 눌러 주세요.'); return }
    setBusy(true)
    try {
      const r = await api(editing ? `/partner/products/${code}` : '/partner/products', { method: 'POST', body: toBody() })
      if (editing) {
        const e = await api(`/partner/products/${code}`)
        setMeta(e)
        setF(fromServer(e))
        setHtml(cleanDetail(e.form.detailHtml))
        setMsg(r.message)
        window.scrollTo({ top: 0 })
      } else {
        navigate('/partner/products?inspect=PENDING', { state: { msg: r.message } })
      }
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  const started = editing && meta.saleStarted
  return (
    <>
      <h1 className="pt">{editing ? `상품 수정 · ${code}` : '상품 등록'}</h1>
      {editing && (
        <div className="p-ed-h">
          <div>
            <b>{code}</b> · <span className={'st st-' + meta.inspectStatus}>{meta.inspectText}</span>
            {meta.inspectApprovedAt && <> {dt(meta.inspectApprovedAt)}</>} · 판매 시작 {f.saleStartedAt.slice(0, 10)} · ♡ {meta.likeCount} · 리뷰 {meta.reviewCount}
            {' '}· 마지막 수정 {meta.updatedBy} {dt(meta.updatedAt)}
            <ol className="ih">{meta.history.map((h, i) => <li key={i}>{dt(h.at)} <b>{h.actionText}</b> {h.actorText}{h.reason && <> · {h.reason}</>}</li>)}</ol>
          </div>
          {meta.visible && <a className="btn sm" href={`/products/${code}`} target="_blank" rel="noreferrer">상품 상세 보기 ↗</a>}
        </div>
      )}
      {editing && (
        <p className="p-ed-n">
          {meta.inspectStatus === 'APPROVED' && '검수 승인된 상품이라 저장하면 바로 고객 화면에 반영돼요(다시 검수하지 않음, 운영자가 사후 점검). 검수는 처음 등록할 때만.'}
          {meta.inspectStatus === 'PENDING' && '검수 대기 중입니다. 운영자가 승인하기 전에는 고객에게 보이지 않아요.'}
          {meta.inspectStatus === 'REJECTED' && '반려된 상품입니다. 반려 사유를 고쳐 저장하면 다시 검수를 요청해요.'}
        </p>
      )}
      {msg && <div className="msg">{msg}</div>}
      <div className="p-form">
        <section className="box">
          <h3>기본 정보</h3>
          <table className="tb kv">
            <tbody>
              <tr><th>상품 코드</th><td>{editing ? <><b>{code}</b> <small>변경 불가 · 상품 주소에 쓰임</small></> : <small>저장할 때 발급(숫자, 변경 불가)</small>}</td></tr>
              <tr><th>브랜드</th><td>
                {editing ? <><b>{brand?.brandNameEn || f.brandId}</b> <small>등록 뒤 변경 불가(주문·정산이 브랜드 단위)</small></> : (
                  <select className="p-brand" value={f.brandId} onChange={(e) => { const b = refs.brands.find((x) => x.brandId === e.target.value); set({ brandId: e.target.value }); if (b) setNotice({ asManagerName: b.asManagerName || '', asPhone: b.asPhone || '', qualityWarranty: b.qualityWarranty || '' }) }}>
                    {refs.brands.map((b) => <option key={b.brandId} value={b.brandId}>{b.brandNameEn}</option>)}
                  </select>
                )}
              </td></tr>
              <tr><th>카테고리</th><td>
                <select className="p-brand" value={f.categoryCode} onChange={(e) => pickCategory(e.target.value)}>
                  <option value="">고르기</option>
                  {groups.map(([top, list]) => <optgroup key={top} label={top}>{list.map((c) => <option key={c.code} value={c.code}>{top} &gt; {c.label}</option>)}</optgroup>)}
                </select> <small>말단 카테고리 1개 · 고시 유형 기본값과 실측 항목이 따라옴</small>
              </td></tr>
              <tr><th>상품 이름</th><td><input className="in pf-wide" maxLength={200} value={f.productName} onChange={(e) => set({ productName: e.target.value })} /></td></tr>
              <tr><th>브랜드 품번</th><td><input className="in" maxLength={50} value={f.styleNo} onChange={(e) => set({ styleNo: e.target.value })} /> <small>선택 · 브랜드 안에서 중복 불가</small></td></tr>
              <tr><th>성별</th><td>{['WOMEN', 'MEN', 'UNISEX'].map((g) => <button key={g} type="button" className={'chip' + (f.gender === g ? ' on' : '')} onClick={() => set({ gender: g })}>{g}</button>)}</td></tr>
              <tr><th>가격</th><td className="pf-price">
                정가 <input className="in" inputMode="numeric" value={f.listPrice} onChange={(e) => set({ listPrice: digits(e.target.value) })} />
                판매가 <input className="in" inputMode="numeric" value={f.salePrice} onChange={(e) => set({ salePrice: digits(e.target.value) })} />
                <small>판매가 ≤ 정가{rate > 0 && <> · 할인율 {rate}%는 계산</>}{editing && ' · 판매가를 내리면 찜 당시 가격보다 내린 금액이 찜 목록에 보임'}</small>
              </td></tr>
              <tr><th>판매 시작일시</th><td>
                {started ? <small>{f.saleStartedAt.replace('T', ' ')} · 이미 판매를 시작한 상품</small> : <>
                  <input className="in" type="datetime-local" value={f.saleStartedAt} onChange={(e) => set({ saleStartedAt: e.target.value })} />
                  <small>비우면 지금 · 검수 승인 후 이 시각부터 노출(예약 오픈)</small>
                </>}
              </td></tr>
              <tr><th>단독</th><td><button type="button" className={'chip' + (f.exclusive ? ' on' : '')} onClick={() => set({ exclusive: !f.exclusive })}>H MALL 단독</button></td></tr>
              {editing && <tr><th>판매 상태</th><td>
                {[['ACTIVE', '판매중'], ['PAUSED', '판매 중지'], ['ENDED', '판매 종료']].map(([v, l]) => <button key={v} type="button" className={'chip' + (f.status === v ? ' on' : '')} onClick={() => set({ status: v })}>{l}</button>)}
                <small> 품절은 상태가 아니라 옵션 재고 0</small>
              </td></tr>}
            </tbody>
          </table>
        </section>

        <section className="box">
          <h3>이미지 <small>상세페이지 맨 위 갤러리 · 첫 장이 대표 · 컬러를 지정하면 그 컬러를 고를 때 보임 · 최대 10장</small></h3>
          <div className="ups pf-ups">
            {f.images.map((img, i) => (
              <div className="pf-up" key={img.url}>
                <div className="up"><div className="im" style={{ background: 'var(--surface)' }}><img src={img.preview} alt="" /></div>
                  <span className="up-t">{i === 0 ? '대표' : '추가'} · {img.colorKey ? f.colors.find((c) => c.key === img.colorKey)?.name : '공통'}</span>
                </div>
                <div className="pf-up-c">
                  <select value={img.colorKey || ''} onChange={(e) => set({ images: f.images.map((x, j) => (j === i ? { ...x, colorKey: e.target.value || null } : x)) })} aria-label="이미지 컬러">
                    <option value="">공통</option>
                    {f.colors.map((c) => <option key={c.key} value={c.key}>{c.name}</option>)}
                  </select>
                  <button type="button" onClick={() => moveImage(i, -1)} disabled={i === 0} aria-label="앞으로">◀</button>
                  <button type="button" onClick={() => moveImage(i, 1)} disabled={i === f.images.length - 1} aria-label="뒤로">▶</button>
                  <button type="button" onClick={() => set({ images: f.images.filter((_, j) => j !== i) })} aria-label="빼기">×</button>
                </div>
              </div>
            ))}
            {f.images.length < 10 && <label className="up add">+<input type="file" accept="image/*" multiple hidden onChange={(e) => { addImages(e.target.files); e.target.value = '' }} /></label>}
          </div>
          <p className="sub pf-list">
            {f.listImageUrl ? <>목록 이미지: <span className="thumb sm"><span className="im"><img src={f.listPreview || f.listImageUrl} alt="" /></span></span> <button type="button" className="btn sm" onClick={() => set({ listImageUrl: null, listPreview: null })}>지정 안 함</button></>
              : <>목록 이미지: 지정 안 함 → 대표 이미지를 상품 목록에 씀</>}
            {' '}<label className="btn sm">목록 이미지 따로 올리기<input type="file" accept="image/*" hidden onChange={(e) => { if (e.target.files[0]) setListImage(e.target.files[0]); e.target.value = '' }} /></label>
            {uploading > 0 && <span> · 올리는 중 {uploading}장</span>}
          </p>
        </section>

        <section className="box">
          <h3>상세 설명 <small>상세페이지 '상품 정보' 영역 · 브랜드가 만든 긴 상세 이미지와 글</small></h3>
          <div className="ai-bar">
            <input className="in" value={ai.points} onChange={(e) => setAi({ ...ai, points: e.target.value })} maxLength={300} placeholder="강조할 점 (선택) 예: 출근과 주말에 모두 입는 코트" aria-label="AI 초안에 강조할 점" />
            <button type="button" className="btn sm" onClick={draftDetail} disabled={ai.busy}>{ai.busy ? '초안을 쓰는 중…' : 'AI 설명 초안'}</button>
            {ai.before !== null && !ai.busy && <button type="button" className="btn sm" onClick={undoDraft}>되돌리기</button>}
            <small className="sub">이름·카테고리·컬러·소재·세탁·실측을 넣고 누르면 본문 맨 위에 초안을 넣습니다. 입력한 값은 외부 AI(Anthropic)로 보내집니다.</small>
          </div>
          {ai.error && <p className="ai-err" role="alert">{ai.error}</p>}
          {ai.checks.length > 0 && <ul className="ai-chk" role="status">{ai.checks.map((c, i) => <li key={i}>{c}</li>)}</ul>}
          <div className="de-tabs">
            {[['ed', '편집'], ['src', 'HTML'], ['pv', '미리보기']].map(([t, l]) => <button key={t} type="button" className={'de-tab' + (tab === t ? ' on' : '')} onClick={() => switchTab(t)}>{l}</button>)}
          </div>
          {tab === 'ed' && (
            <div className="de-pane on">
              <div className="de-bar">
                <label className="btn sm" onMouseDown={saveRange}>이미지 넣기<input type="file" accept="image/*" multiple hidden onChange={(e) => { insertDetailImages(e.target.files); e.target.value = '' }} /></label>
                <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => cmd('formatBlock', 'h3')}>제목</button>
                <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => cmd('formatBlock', 'p')}>본문</button>
                <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => cmd('bold')}><b>B</b></button>
                <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => cmd('insertHorizontalRule')}>구분선</button>
                <span className="sub">글은 이 칸에서 바로 고칠 수 있어요</span>
              </div>
              <div ref={editorRef} className="de-ed detail" contentEditable suppressContentEditableWarning onInput={syncFromEditor} onBlur={() => { saveRange(); syncFromEditor() }} onKeyUp={saveRange} onMouseUp={saveRange} />
            </div>
          )}
          {tab === 'src' && <div className="de-pane on"><textarea className="de-src" spellCheck={false} value={html} onChange={(e) => setHtml(e.target.value)} /></div>}
          {tab === 'pv' && <div className="de-pane on"><div className="de-pv detail" dangerouslySetInnerHTML={{ __html: cleanDetail(html) }} /></div>}
          <p className="sub">저장하면 상품 상세의 상세 본문에 저장. 넣은 이미지는 서버에 올려 본문의 &lt;img&gt;로 들어감(갤러리와 별개). 모델 키·착용 사이즈도 본문에. 서버가 허용한 태그(제목·본문·굵게·줄바꿈·구분선·이미지)만 남기고 script·iframe·on으로 시작하는 속성은 지움.</p>
        </section>

        <section className="box">
          <h3>컬러 · 사이즈 · 옵션 재고 <small>옵션 = 컬러 × 사이즈 · 등록된 컬러·사이즈·옵션은 지울 수 없어요(판매 중지로)</small></h3>
          <table className="tb kv">
            <tbody>
              <tr><th>컬러</th><td>
                <div className="pf-chips">
                  {f.colors.map((c, i) => (
                    <span className="pf-chip" key={c.key}>
                      <input className="in sm" maxLength={50} value={c.name} onChange={(e) => set({ colors: f.colors.map((x) => (x.key === c.key ? { ...x, name: e.target.value } : x)) })} aria-label="컬러 이름" />
                      <select value={c.colorCode} onChange={(e) => set({ colors: f.colors.map((x) => (x.key === c.key ? { ...x, colorCode: e.target.value } : x)) })} aria-label="표준 색상">
                        {refs.colors.map((s) => <option key={s.code} value={s.code}>표준: {s.name}</option>)}
                      </select>
                      <button type="button" onClick={() => moveIn('colors', i, -1)} disabled={i === 0} aria-label="앞으로">◀</button>
                      {c.colorNo == null && <button type="button" onClick={() => removeColor(c.key)} aria-label="빼기">×</button>}
                    </span>
                  ))}
                </div>
                <div className="pf-add">
                  <input className="in sm" maxLength={50} placeholder="컬러 이름 (예: 크림 베이지)" value={newColor.name} onChange={(e) => setNewColor({ ...newColor, name: e.target.value })} onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); addColor() } }} />
                  <select value={newColor.colorCode} onChange={(e) => setNewColor({ ...newColor, colorCode: e.target.value })} aria-label="표준 색상">
                    <option value="">표준 색상</option>
                    {refs.colors.map((s) => <option key={s.code} value={s.code}>{s.name}</option>)}
                  </select>
                  <button type="button" className="btn sm" onClick={addColor}>+ 컬러</button>
                </div>
              </td></tr>
              <tr><th>사이즈</th><td>
                <div className="pf-chips">
                  {f.sizes.map((s, i) => (
                    <span className="pf-chip" key={s.key}>
                      <input className="in xs" maxLength={20} value={s.label} onChange={(e) => set({ sizes: f.sizes.map((x) => (x.key === s.key ? { ...x, label: e.target.value } : x)) })} aria-label="사이즈" />
                      <button type="button" onClick={() => moveIn('sizes', i, -1)} disabled={i === 0} aria-label="앞으로">◀</button>
                      {s.sizeNo == null && <button type="button" onClick={() => removeSize(s.key)} aria-label="빼기">×</button>}
                    </span>
                  ))}
                </div>
                <div className="pf-add">
                  <input className="in sm" maxLength={20} placeholder="사이즈 (예: M, 240)" value={newSize} onChange={(e) => setNewSize(e.target.value)} onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); addSizes([newSize]) } }} />
                  <button type="button" className="btn sm" onClick={() => addSizes([newSize])}>+ 사이즈</button>
                  <button type="button" className="btn sm" onClick={() => addSizes(['S', 'M', 'L'])}>S·M·L</button>
                  <button type="button" className="btn sm" onClick={() => addSizes(['FREE'])}>FREE</button>
                  <button type="button" className="btn sm" onClick={() => addSizes(['230', '240', '250', '260', '270'])}>230~270</button>
                </div>
              </td></tr>
            </tbody>
          </table>
          {combos.length > 0 ? (
            <div className="tb-scroll">
              <table className="tb mini pf-opts">
                <thead><tr><th>옵션</th><th>추가 금액</th><th>재고</th><th>판매</th><th></th></tr></thead>
                <tbody>
                  {combos.map(({ c, s, key }) => {
                    const o = opt(key)
                    const out = f.excluded[key] && !o.optionNo
                    return (
                      <tr key={key} className={out ? 'pp-off' : ''}>
                        <td>{c.name} / {s.label}{o.optionNo ? <small className="sub"> #{o.optionNo}</small> : <small className="pp-on"> 새 옵션</small>}</td>
                        <td><input className="in xs" inputMode="numeric" disabled={out} value={o.extraPrice} onChange={(e) => setOpt(key, { extraPrice: digits(e.target.value) })} /></td>
                        <td><input className="in xs" inputMode="numeric" disabled={out} value={o.stock} onChange={(e) => setOpt(key, { stock: digits(e.target.value) })} />
                          {o.optionNo && Number(digits(o.stock)) !== o.baseStock && <small className="pp-on"> {o.baseStock} → {digits(o.stock) || 0}</small>}</td>
                        <td><label className="pf-sw"><input type="checkbox" className="tg" disabled={out} checked={o.active} onChange={(e) => setOpt(key, { active: e.target.checked })} /><span className="sw-t" /></label></td>
                        <td>{!o.optionNo && <button type="button" className="lnk" onClick={() => set({ excluded: { ...f.excluded, [key]: !f.excluded[key] } })}>{out ? '되살리기' : '만들지 않음'}</button>}</td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          ) : <p className="sub">컬러와 사이즈를 넣으면 옵션 표가 생겨요.</p>}
          {stockChanged && (
            <p className="pf-reason">재고 조정 사유 <input className="in pf-wide" maxLength={200} value={f.stockReason} onChange={(e) => set({ stockReason: e.target.value })} placeholder="예: 실사 결과 2개 부족, 추가 입고" />
              <small> 바뀐 만큼만 더하고 빼요(그 사이 주문으로 줄어든 재고는 그대로) · 재고 이력에 남음</small></p>
          )}
        </section>

        <section className="box">
          <h3>소재 · 세탁 방법</h3>
          <table className="tb kv">
            <tbody>
              <tr><th>소재</th><td>
                {f.materials.map((m) => (
                  <div className="pf-row" key={m.key}>
                    <select value={m.part} onChange={(e) => setMaterial(m.key, { part: e.target.value })} aria-label="부위">{refs.parts.map((p) => <option key={p.code} value={p.code}>{p.name}</option>)}</select>
                    <select value={m.materialCode} onChange={(e) => setMaterial(m.key, { materialCode: e.target.value })} aria-label="소재"><option value="">소재</option>{refs.materials.map((x) => <option key={x.code} value={x.code}>{x.name}</option>)}</select>
                    <input className="in xs" inputMode="decimal" value={m.ratio} onChange={(e) => setMaterial(m.key, { ratio: e.target.value.replace(/[^0-9.]/g, '') })} aria-label="혼용률" />%
                    <button type="button" className="lnk" onClick={() => set({ materials: f.materials.filter((x) => x.key !== m.key) })}>빼기</button>
                  </div>
                ))}
                <button type="button" className="btn sm" onClick={() => set({ materials: [...f.materials, { key: uid('m'), part: f.materials.at(-1)?.part || 'OUTER', materialCode: '', ratio: '' }] })}>+ 소재</button>
                <small> 부위별 합계 100% (신발·가방처럼 비율을 안 쓰면 비움){partsUsed.map((p) => { const sum = partSum(p); return sum ? <span key={p} className={sum === 100 ? '' : 'pp-warn'}> · {refs.parts.find((x) => x.code === p)?.name} {sum}%</span> : null })}</small>
              </td></tr>
              <tr><th>세탁 기호</th><td>
                {refs.cares.map((g) => (
                  <label className="fl in-l" key={g.group}>{g.name}
                    <select value={f.cares[g.group] || ''} onChange={(e) => set({ cares: { ...f.cares, [g.group]: e.target.value } })}>
                      <option value="">-</option>
                      {g.codes.map((c) => <option key={c.code} value={c.code}>{c.name}</option>)}
                    </select>
                  </label>
                ))}
              </td></tr>
            </tbody>
          </table>
        </section>

        <section className="box">
          <h3>실측 <small>cm · {category ? '카테고리 실측 항목' : '카테고리를 고르면 항목이 나와요'}</small></h3>
          {category && category.measureItems.length > 0 && f.sizes.length > 0 ? (
            <div className="tb-scroll">
              <table className="tb mini">
                <thead><tr><th>사이즈</th>{category.measureItems.map((it) => <th key={it.code}>{it.name}</th>)}</tr></thead>
                <tbody>
                  {f.sizes.map((s) => (
                    <tr key={s.key}><th>{s.label}</th>
                      {category.measureItems.map((it) => {
                        const k = `${s.key}|${it.code}`
                        return <td key={it.code}><input className="in xs" inputMode="decimal" value={f.measures[k] ?? ''} onChange={(e) => set({ measures: { ...f.measures, [k]: e.target.value.replace(/[^0-9.]/g, '') } })} /></td>
                      })}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : category && <p className="sub">{category.measureItems.length === 0 ? '이 카테고리는 실측 항목이 없어요.' : '사이즈를 넣으면 실측 표가 생겨요.'}</p>}
        </section>

        <section className="box">
          <h3>상품정보제공 고시</h3>
          <div className="chips">
            {refs.noticeTypes.map((t) => <button key={t.code} type="button" className={'chip' + (f.notice.noticeType === t.code ? ' on' : '')} onClick={() => setNotice({ noticeType: t.code })}>{t.name}</button>)}
          </div>
          <p className="sub">카테고리의 고시 유형 기본값에서 시작, 예외 상품은 바꿈. 유형마다 필수 칸이 달라요. <button type="button" className="lnk" onClick={fillNotice}>소재·색상·치수·취급 주의를 위 입력으로 채우기</button></p>
          {f.notice.noticeType && (
            <table className="tb kv">
              <tbody>
                {has('itemKind', f.notice.noticeType) && <tr><th>종류 *</th><td><input className="in pf-wide" maxLength={100} value={f.notice.itemKind} onChange={(e) => setNotice({ itemKind: e.target.value })} placeholder="예: 숄더백" /></td></tr>}
                <tr><th>소재 *</th><td><input className="in pf-wide" maxLength={500} value={f.notice.materialText} onChange={(e) => setNotice({ materialText: e.target.value })} placeholder="예: 겉감: 울 70%, 캐시미어 30% / 안감: 폴리에스터 100%" /></td></tr>
                {has('colorText', f.notice.noticeType) && <tr><th>색상 *</th><td><input className="in pf-wide" maxLength={200} value={f.notice.colorText} onChange={(e) => setNotice({ colorText: e.target.value })} /></td></tr>}
                <tr><th>치수 *</th><td><input className="in pf-wide" maxLength={500} value={f.notice.sizeText} onChange={(e) => setNotice({ sizeText: e.target.value })} /></td></tr>
                {has('weightText', f.notice.noticeType) && <tr><th>중량 *</th><td><input className="in" maxLength={100} value={f.notice.weightText} onChange={(e) => setNotice({ weightText: e.target.value })} placeholder="예: 45g" /></td></tr>}
                <tr><th>제조자 * · 수입자</th><td><input className="in" maxLength={100} value={f.notice.manufacturerName} onChange={(e) => setNotice({ manufacturerName: e.target.value })} placeholder="제조자" /> <input className="in" maxLength={100} value={f.notice.importerName} onChange={(e) => setNotice({ importerName: e.target.value })} placeholder="수입자(수입품만)" /></td></tr>
                <tr><th>제조국 *</th><td><input className="in" maxLength={100} value={f.notice.madeIn} onChange={(e) => setNotice({ madeIn: e.target.value })} placeholder="예: 대한민국" /></td></tr>
                <tr><th>취급 시 주의사항 *</th><td><input className="in pf-wide" maxLength={1000} value={f.notice.careText} onChange={(e) => setNotice({ careText: e.target.value })} /></td></tr>
                {has('manufacturedYm', f.notice.noticeType) && <tr><th>제조연월 *</th><td><input className="in" maxLength={50} value={f.notice.manufacturedYm} onChange={(e) => setNotice({ manufacturedYm: e.target.value })} placeholder="예: 2026년 10월" /></td></tr>}
                {has('specText', f.notice.noticeType) && <tr><th>주요 사양 * · 보증서</th><td><input className="in pf-wide" maxLength={500} value={f.notice.specText} onChange={(e) => setNotice({ specText: e.target.value })} placeholder="예: 무브먼트, 방수" /> <button type="button" className={'chip' + (f.notice.warrantyCard ? ' on' : '')} onClick={() => setNotice({ warrantyCard: !f.notice.warrantyCard })}>보증서 제공</button></td></tr>}
                <tr><th>품질보증기준 *</th><td><input className="in pf-wide" maxLength={500} value={f.notice.qualityWarranty} onChange={(e) => setNotice({ qualityWarranty: e.target.value })} /> <button type="button" className="lnk" onClick={copyBrand}>브랜드 기본값 복사</button></td></tr>
                <tr><th>A/S 책임자 · 전화 *</th><td><input className="in" maxLength={100} value={f.notice.asManagerName} onChange={(e) => setNotice({ asManagerName: e.target.value })} /> <input className="in" maxLength={30} value={f.notice.asPhone} onChange={(e) => setNotice({ asPhone: e.target.value })} /></td></tr>
              </tbody>
            </table>
          )}
        </section>

        {error && <div className="msg err pf-err">{error}</div>}
        <div className="pf-btns">
          <Link className="btn" to="/partner/products">{editing ? '목록으로' : '취소'}</Link>
          <button type="button" className="btn blk" disabled={busy || uploading > 0} onClick={save}>
            {busy ? '저장 중…' : editing ? (meta.inspectStatus === 'REJECTED' ? '저장하고 다시 검수 요청' : '저장') : '검수 요청'}
          </button>
        </div>
        {!editing && <p className="sub pf-note">검수 요청하면 '검수 대기'가 되고 상품 검수 이력에 요청이 남아요. 운영자가 승인하기 전에는 고객에게 보이지 않습니다. (로그인: {user.brandUserId})</p>}
      </div>
    </>
  )
}

/** 수정 화면 응답 → 폼 상태 */
function fromServer(e) {
  const s = e.form
  const colors = s.colors.map((c) => ({ key: 'c' + c.colorNo, colorNo: c.colorNo, name: c.name, colorCode: c.colorCode }))
  const sizes = s.sizes.map((z) => ({ key: 's' + z.sizeNo, sizeNo: z.sizeNo, label: z.label }))
  const options = {}
  s.options.forEach((o) => {
    options[`${colors[o.color].key}|${sizes[o.size].key}`] = { optionNo: o.optionNo, extraPrice: String(o.extraPrice ?? 0), stock: String(o.stock ?? 0), baseStock: o.baseStock, active: o.active }
  })
  const measures = {}
  s.measures.forEach((m) => { measures[`${sizes[m.size].key}|${m.item}`] = String(m.value) })
  const n = s.notice || {}
  return {
    brandId: s.brandId, categoryCode: s.categoryCode, productName: s.productName, styleNo: s.styleNo || '', gender: s.gender,
    listPrice: String(s.listPrice), salePrice: String(s.salePrice), saleStartedAt: s.saleStartedAt || '', exclusive: Boolean(s.exclusive), status: s.status,
    images: s.images.map((i, k) => ({ url: i.url, preview: e.imagePreviews[k] || i.url, colorKey: i.color == null ? null : colors[i.color]?.key ?? null })),
    listImageUrl: s.listImageUrl, listPreview: e.listImagePreview,
    colors, sizes, options, excluded: Object.fromEntries(colors.flatMap((c) => sizes.map((z) => [`${c.key}|${z.key}`, !options[`${c.key}|${z.key}`]]))),
    materials: s.materials.length ? s.materials.map((m) => ({ key: uid('m'), part: m.part, materialCode: m.materialCode, ratio: m.ratio == null ? '' : String(m.ratio) }))
      : [{ key: uid('m'), part: 'OUTER', materialCode: '', ratio: '' }],
    cares: { ...s.cares }, measures,
    notice: Object.fromEntries(Object.entries({ ...EMPTY_NOTICE, ...n }).map(([k, v]) => [k, v == null ? (k === 'warrantyCard' ? false : '') : v])),
    stockReason: '',
  }
}
