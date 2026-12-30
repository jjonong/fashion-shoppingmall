import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import { dt, usePartner } from './PartnerApp.jsx'
import CategoryPick from '../../components/CategoryPick.jsx'
import Info from '../../components/Info.jsx'
import PhotoBox from './PhotoBox.jsx'
import { statusNames } from './PartnerProducts.jsx'
import { show } from '../../components/showField.js'
import { changed, FIELD_NAMES, fieldsIn } from './fixFields.js'
import LabelBox, { MAX_LABELS } from './LabelBox.jsx'
import PhotoFill, { same } from './PhotoFill.jsx'
import '../../styles/product-form.css'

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
  if (!res.ok) throw new Error(data?.message || '사진을 업로드하지 못했습니다.')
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
  const [labelUp, setLabelUp] = useState(0) // 업로드 중인 라벨 사진
  const base = useRef(null) // 수정: 처음 값 (고칠 칸을 고쳤는지 봄)
  const editorRef = useRef(null)
  const rangeRef = useRef(null)
  const [newColor, setNewColor] = useState({ name: '', colorCode: '' })
  const [newSize, setNewSize] = useState('')
  const [ai, setAi] = useState({ points: '', busy: false, error: '', checks: [], before: null }) // 상세 설명 AI 초안
  const [filling, setFilling] = useState('') // 사진 분석 중
  const [filled, setFilled] = useState([]) // AI가 채운 칸 (PhotoFill)
  const [sure, setSure] = useState(false) // 추정값을 확인했다고 표시
  const state = useRef(null)
  useEffect(() => { state.current = { f, html } }, [f, html])

  const load = (e) => {
    const v = { f: fromServer(e), html: cleanDetail(e.form.detailHtml) }
    base.current = v
    setMeta(e)
    setF(v.f)
    setHtml(v.html)
  }
  useEffect(() => {
    let alive = true
    setError(null)
    Promise.all([api('/partner/products/form'), editing ? api(`/partner/products/${code}`) : Promise.resolve(null)]).then(([r, e]) => {
      if (!alive) return
      setRefs(r)
      if (e) {
        load(e)
      } else {
        const b = r.brands[0]
        setF({
          brandId: b?.brandId || '', categoryCode: '', productName: '', styleNo: '', gender: 'WOMEN', genderSet: false, listPrice: '', salePrice: '', saleStartedAt: '',
          exclusive: false, status: 'ACTIVE', images: [], labels: [], listImageUrl: null, listPreview: null, colors: [], sizes: [], options: {}, excluded: {},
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

  // AI가 만든 고시 문구는 소재·컬러·사이즈·세탁을 고치면 따라 바뀜 (사람이 고친 문구는 그대로)
  useEffect(() => {
    if (!refs || !f || filling) return
    const mine = filled.filter((x) => x.quiet && f.notice[x.name.slice(7)] === x.after)
    const next = mine.length ? noticeOf(f) : null
    const old = mine.filter((x) => next[x.name.slice(7)] !== x.after)
    if (!old.length) return
    setF((v) => ({ ...v, notice: { ...v.notice, ...Object.fromEntries(old.map((x) => [x.name.slice(7), next[x.name.slice(7)]])) } }))
    setFilled((l) => l.map((x) => (old.includes(x) ? { ...x, after: next[x.name.slice(7)] } : x)))
  }, [f, filled, filling, refs])

  const category = useMemo(() => refs?.categories.find((c) => c.code === f?.categoryCode) || null, [refs, f?.categoryCode])

  if (error && !f) return <><h1 className="pt">{editing ? '상품 수정' : '상품 등록'}</h1><div className="msg err">{error}</div></>
  if (!refs || !f) return <h1 className="pt">{editing ? '상품 수정' : '상품 등록'}</h1>

  // 반려된 상품: 사유와 규칙에서 찾은 고칠 칸. 고치면 표시가 풀림
  const rejected = editing && meta.inspectStatus === 'REJECTED'
  const why = rejected ? meta.history.find((h) => h.reason)?.reason : null
  const fixes = rejected ? [...new Set([...fieldsIn(why), ...meta.checks.filter((c) => c.warn).map((c) => c.area)])].filter((n) => FIELD_NAMES[n]).map((name) => ({ name, done: changed(name, { f, html }, base.current) })) : []
  const mark = (name) => ({ 'data-f': name, 'data-fix': fixes.some((x) => x.name === name && !x.done) ? '' : undefined })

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
  const moveImage = (from, to) => setF((v) => {
    const imgs = [...v.images]
    imgs.splice(to, 0, ...imgs.splice(from, 1))
    return { ...v, images: imgs }
  })
  const addLabels = async (files) => {
    setError(null)
    const list = [...files].slice(0, MAX_LABELS - f.labels.length)
    setLabelUp((n) => n + list.length)
    for (const file of list) {
      try {
        const url = await upload(file)
        setF((v) => ({ ...v, labels: [...v.labels, url] }))
      } catch (e) {
        setError(e.message)
      } finally {
        setLabelUp((n) => n - 1)
      }
    }
  }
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

  // ----- 사진으로 자동 입력: AI의 답 → 채울 칸 (PhotoFill) -----
  const fillSteps = (d, urls) => {
    const cat = refs.categories.find((c) => c.code === d.categoryCode)
    const nameOf = (list, v) => list.find((x) => x.code === v)?.name || v
    // 값 하나짜리 칸: pick = 상태에서 읽기, patch = 값 → 폼에서 바꿀 것
    const one = (name, label, text, value, empty, pick, patch) => value && { name, label, text, empty: (v) => empty(v.f), get: (v) => pick(v.f), put: (v) => ({ ...v, f: { ...v.f, ...patch(value, v.f) } }), back: (v, old) => ({ ...v, f: { ...v.f, ...patch(old, v.f) } }) }
    const note = (name, label, k, value) => one(name, label, value, value, (x) => !x.notice[k].trim(), (x) => x.notice[k], (value, x) => ({ notice: { ...x.notice, [k]: value } }))
    // 다시 채워도 같은 이름이면 같은 key: 옵션 재고와 실측이 key에 묶여 있음
    const now = state.current.f
    const colors = d.colors.map((c) => ({ key: now.colors.find((x) => x.name === c.name)?.key || uid('c'), colorNo: null, name: c.name, colorCode: c.colorCode }))
    const sizes = d.sizes.map((label) => ({ key: now.sizes.find((x) => x.label === label)?.key || uid('s'), sizeNo: null, label }))
    const itemName = (code) => cat?.measureItems.find((x) => x.code === code)?.name || code
    // 고시 문구는 위에서 채운 값으로 만드므로 넣는 순간에 계산. 목록에는 한 줄로만 보임
    const text = (k, label) => ({ name: 'notice-' + k, label, quiet: true, empty: (v) => !v.f.notice[k].trim(), get: (v) => v.f.notice[k], put: (v) => ({ ...v, f: { ...v.f, notice: { ...v.f.notice, [k]: noticeOf(v.f)[k] || v.f.notice[k] } } }), back: (v, old) => ({ ...v, f: { ...v.f, notice: { ...v.f.notice, [k]: old } } }) })
    const materials = d.materials.map((m) => ({ key: uid('m'), part: m.part, materialCode: m.materialCode, ratio: m.ratio == null ? '' : String(m.ratio) }))
    const type = cat?.defaultNoticeType || state.current.f.notice.noticeType
    return [
      one('category', '카테고리', cat?.path.split(' > ').at(-1), cat && { categoryCode: cat.code, noticeType: cat.defaultNoticeType }, (x) => !x.categoryCode,
        (x) => ({ categoryCode: x.categoryCode, noticeType: x.notice.noticeType }), (v, x) => ({ categoryCode: v.categoryCode, notice: { ...x.notice, noticeType: v.noticeType } })),
      one('productName', '상품 이름', d.productName, d.productName, (x) => !x.productName.trim(), (x) => x.productName, (v) => ({ productName: v })),
      one('gender', '성별', d.gender, d.gender && { gender: d.gender, genderSet: true }, (x) => !x.genderSet, (x) => ({ gender: x.gender, genderSet: x.genderSet }), (v) => v),
      one('price', '가격', d.listPrice && (d.salePrice < d.listPrice ? `${won(d.listPrice)}원 → ${won(d.salePrice)}원` : `${won(d.listPrice)}원`), d.listPrice && { listPrice: String(d.listPrice), salePrice: String(d.salePrice) }, (x) => !x.listPrice && !x.salePrice,
        (x) => ({ listPrice: x.listPrice, salePrice: x.salePrice }), (v) => v),
      one('colors', '컬러', colors.map((c) => c.name).join(', '), colors.length > 0 && { colors, on: urls.map((u, i) => [u, colors[d.colors.findIndex((c) => c.photos.includes(i))]?.key ?? null]) }, (x) => x.colors.length === 0,
        (x) => ({ colors: x.colors, on: x.images.map((i) => [i.url, i.colorKey]).sort() }),
        (v, x) => ({ colors: v.colors, images: x.images.map((i) => { const on = v.on.find(([u]) => u === i.url); return on ? { ...i, colorKey: on[1] } : i }) })),
      one('sizes', '사이즈', d.sizes.join(', '), sizes.length > 0 && sizes, (x) => x.sizes.length === 0, (x) => x.sizes, (v) => ({ sizes: v })),
      one('materials', '소재', d.materials.map((m) => nameOf(refs.materials, m.materialCode) + (m.ratio == null ? '' : ` ${m.ratio}%`)).join(', '), materials.length > 0 && materials, (x) => x.materials.every((m) => !m.materialCode), (x) => x.materials, (v) => ({ materials: v })),
      one('cares', '세탁 기호', Object.entries(d.cares).map(([g, c]) => careName(g, c)).join(', '), Object.keys(d.cares).length > 0 && d.cares, (x) => !Object.values(x.cares).some(Boolean), (x) => x.cares, (v) => ({ cares: v })),
      d.measures.length > 0 && { name: 'measures', label: '실측', text: [...new Set(d.measures.map((m) => itemName(m.item)))].join(', '), empty: (v) => !Object.values(v.f.measures).some(Boolean) && v.f.categoryCode === d.categoryCode, get: (v) => v.f.measures,
        put: (v) => ({ ...v, f: { ...v.f, measures: Object.fromEntries(d.measures.flatMap((m) => { const s = v.f.sizes.find((x) => x.label === m.size); return s ? [[`${s.key}|${m.item}`, String(m.value)]] : [] })) } }), back: (v, old) => ({ ...v, f: { ...v.f, measures: old } }) },
      has('itemKind', type) && note('itemKind', '종류', 'itemKind', d.itemKind),
      one('manufacturer', '제조자', d.manufacturer, d.manufacturer && { manufacturerName: d.manufacturer, importerName: d.importer || '' }, (x) => !x.notice.manufacturerName.trim() && !x.notice.importerName.trim(),
        (x) => ({ manufacturerName: x.notice.manufacturerName, importerName: x.notice.importerName }), (v, x) => ({ notice: { ...x.notice, ...v } })),
      note('madeIn', '제조국', 'madeIn', d.madeIn),
      has('manufacturedYm', type) && note('manufacturedYm', '제조연월', 'manufacturedYm', d.manufacturedYm),
      text('materialText', '고시 소재'), has('colorText', type) && text('colorText', '고시 색상'), text('sizeText', '고시 치수'), text('careText', '취급 시 주의사항'),
      d.detailHtml && { name: 'detail', label: '상세 설명', text: new DOMParser().parseFromString(d.detailHtml, 'text/html').querySelector('h3')?.textContent, empty: (v) => !/<img/i.test(v.html) && !v.html.replace(/<[^>]*>|&nbsp;/g, '').trim(), get: (v) => v.html, put: (v) => ({ ...v, html: d.detailHtml }), back: (v, old) => ({ ...v, html: old }) },
    ].filter(Boolean).map((s) => ({ ...s, guess: d.guesses[s.name] }))
  }
  // 사진에서 읽은 것이 아니라 추정한 칸 중 사람이 아직 고치지 않은 것: 확인했다고 표시해야 등록
  const guessed = filled.filter((x) => x.guess && same(x.step.get({ f, html }), x.after))
  const N = f.notice, need = (k) => !String(N[k]).trim()
  const todo = [['category', '카테고리', !f.categoryCode], ['productName', '상품 이름', !f.productName.trim()], ['price', '가격', !f.listPrice || !f.salePrice], ['colors', '컬러', !f.colors.length], ['sizes', '사이즈', !f.sizes.length], ['materials', '소재', f.materials.every((m) => !m.materialCode)], ['notice', '고시', ['materialText', 'sizeText', 'manufacturerName', 'madeIn', 'careText', 'qualityWarranty', 'asManagerName', 'asPhone', 'itemKind', 'colorText', 'weightText', 'manufacturedYm', 'specText'].some((k) => has(k, N.noticeType) && need(k))],
    ['stock', '재고', combos.length > 0 && combos.every(({ key }) => !Number(digits(opt(key).stock)))]]
    .filter(([, , on]) => on).map(([name, label]) => ({ name, label }))

  // ----- 컬러·사이즈 -----
  const addColor = () => {
    const name = newColor.name.trim()
    if (!name || !newColor.colorCode) { setError('컬러 이름과 표준 색상을 입력해 주십시오.'); return }
    if (f.colors.some((c) => c.name.trim().toLowerCase() === name.toLowerCase())) { setError('이미 등록된 컬러입니다.'); return }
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
  function noticeOf(f) {
    const cat = refs.categories.find((c) => c.code === f.categoryCode)
    const parts = [...new Set(f.materials.filter((m) => m.materialCode).map((m) => m.part))]
    const matName = (c) => refs.materials.find((m) => m.code === c)?.name || c
    const partName = (p) => refs.parts.find((x) => x.code === p)?.name || p
    const material = parts.map((p) => `${partName(p)}: ` + f.materials.filter((m) => m.part === p && m.materialCode)
      .map((m) => matName(m.materialCode) + (m.ratio !== '' ? ` ${m.ratio}%` : '')).join(', ')).join(' / ')
    const careText = Object.entries(f.cares).filter(([, c]) => c).map(([g, c]) => careName(g, c)).join(', ')
    return {
      materialText: material || f.notice.materialText,
      colorText: f.colors.map((c) => c.name).join(', ') || f.notice.colorText,
      sizeText: f.sizes.length ? f.sizes.map((s) => s.label).join(', ') + (cat?.measureItems.length ? ' (상세 사이즈 표 참고)' : '') : f.notice.sizeText,
      careText: careText || f.notice.careText,
    }
  }
  const fillNotice = () => setNotice(noticeOf(f))
  const setAllStock = (n) => setF((v) => ({ ...v, options: { ...v.options, ...Object.fromEntries(combos.filter(({ key }) => !v.excluded[key]).map(({ key }) => [key, { ...opt(key), stock: n }])) } }))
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
      stockReason: blank(f.stockReason.trim()), labels: f.labels,
    }
  }
  const save = async () => {
    setError(null)
    setMsg(null)
    if (uploading + labelUp > 0) { setError('사진 업로드가 완료된 후 다시 시도해 주십시오.'); return }
    if (guessed.length && !sure) { setError('자동 입력된 추정값을 검토한 후 하단의 확인란을 선택해 주십시오.'); return }
    setBusy(true)
    try {
      const r = await api(editing ? `/partner/products/${code}` : '/partner/products', { method: 'POST', body: toBody() })
      if (editing) {
        const e = await api(`/partner/products/${code}`)
        load(e)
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
      <h1 className="pt">{editing ? `상품 수정 · ${code}` : '상품 등록'} {!editing && <Info>검수 요청 후 운영자가 승인하면 고객에게 공개됩니다.</Info>}</h1>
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
      {editing && !rejected && (
        <p className="p-ed-n">
          {meta.inspectStatus === 'APPROVED' && '저장 즉시 고객 화면에 반영됩니다.'}
          {meta.inspectStatus === 'PENDING' && '검수 대기 중인 상품은 고객에게 공개되지 않습니다.'}
        </p>
      )}
      {rejected && (
        <div className="fx" role="status">
          <p><b>반려 사유</b>{why || '등록된 사유가 없습니다.'}</p>
          {fixes.length > 0 && (
            <p className="fx-l"><b>수정 필요 항목</b>{fixes.map((x) => (
              <button key={x.name} type="button" className={x.done ? 'ok' : undefined} onClick={() => show([x.name, 'notice'], true)}>{x.done && <svg viewBox="0 0 16 16" aria-hidden="true"><path d="M3.5 8.5l3 3 6-7" /></svg>}{FIELD_NAMES[x.name]}{x.done && ' 고침'}</button>
            ))} <Info>반려 사유에 해당하거나 입력 정보가 일치하지 않는 항목입니다. 수정 후 저장하면 재검수가 요청됩니다.</Info></p>
          )}
        </div>
      )}
      {msg && <div className="msg">{msg}</div>}
      <div className="p-form">
        <div className="pf-top">
        <PhotoBox images={f.images} colors={f.colors} uploading={uploading} scanning={filling === 'look'} {...mark('images')} onAdd={addImages} onMove={moveImage}
          onRemove={(i) => set({ images: f.images.filter((_, j) => j !== i) })} onColor={(i, colorKey) => set({ images: f.images.map((x, j) => (j === i ? { ...x, colorKey } : x)) })}
          list={f.images.length > 0 && (
            <p className="sub pf-list">
              {f.listImageUrl ? <>목록 이미지: <span className="thumb sm"><span className="im"><img src={f.listPreview || f.listImageUrl} alt="" /></span></span> <button type="button" className="btn sm" onClick={() => set({ listImageUrl: null, listPreview: null })}>지정 안 함</button></>
                : <>목록 이미지: 대표 이미지</>}
              {' '}<label className="btn sm">별도 등록<input type="file" accept="image/*" hidden onChange={(e) => { if (e.target.files[0]) setListImage(e.target.files[0]); e.target.value = '' }} /></label>
            </p>
          )}>
          <LabelBox labels={f.labels} uploading={labelUp} disabled={filling === 'look'} onAdd={addLabels} onRemove={(url) => set({ labels: f.labels.filter((x) => x !== url) })} {...mark('labels')} />
          {!editing && <PhotoFill labels={f.labels} urls={f.images.map((i) => i.url)} productName={f.productName} brandId={f.brandId} done={filled} setDone={(v) => { setFilled(v); setSure(false) }} onStock={combos.length > 0 ? setAllStock : null} uploading={uploading + labelUp} steps={fillSteps} state={state} setState={(v) => { setF(v.f); setHtml(v.html) }} todo={todo} busy={filling} setBusy={setFilling} />}
        </PhotoBox>
        <div className="pf-r">
        <section className="box">
          <h3>기본 정보</h3>
          <table className="tb kv">
            <tbody>
              <tr><th>상품 코드</th><td>{editing ? <b>{code}</b> : <small>저장할 때 발급</small>}</td></tr>
              <tr><th>브랜드 <Info>등록 후에는 변경할 수 없습니다.</Info></th><td>
                {editing ? <><b>{brand?.brandNameEn || f.brandId}</b></> : (
                  <select className="p-brand" value={f.brandId} onChange={(e) => { const b = refs.brands.find((x) => x.brandId === e.target.value); set({ brandId: e.target.value }); if (b) setNotice({ asManagerName: b.asManagerName || '', asPhone: b.asPhone || '', qualityWarranty: b.qualityWarranty || '' }) }}>
                    {refs.brands.map((b) => <option key={b.brandId} value={b.brandId}>{b.brandNameEn}</option>)}
                  </select>
                )}
              </td></tr>
              <tr {...mark('category')}><th>카테고리 <Info>최하위 카테고리까지 순서대로 선택하면 고시 유형과 실측 항목이 자동으로 설정됩니다.</Info></th><td>
                <CategoryPick items={refs.categories} value={f.categoryCode} onChange={pickCategory} />
              </td></tr>
              <tr {...mark('productName')}><th>상품 이름</th><td><input className="in pf-wide" maxLength={200} value={f.productName} onChange={(e) => set({ productName: e.target.value })} /></td></tr>
              <tr><th>브랜드 품번 <Info>선택 항목입니다. 같은 브랜드 안에서 겹칠 수 없습니다.</Info></th><td><input className="in" maxLength={50} value={f.styleNo} onChange={(e) => set({ styleNo: e.target.value })} /></td></tr>
              <tr {...mark('gender')}><th>성별</th><td>{['WOMEN', 'MEN', 'UNISEX'].map((g) => <button key={g} type="button" className={'chip' + (f.gender === g ? ' on' : '')} onClick={() => set({ gender: g, genderSet: true })}>{g}</button>)}</td></tr>
              <tr {...mark('price')}><th>가격 <Info>판매가는 정가보다 높을 수 없습니다. 판매가 인하 시 해당 상품을 찜한 고객에게 인하 금액이 표시됩니다.</Info></th><td className="pf-price">
                정가 <input className="in" inputMode="numeric" value={f.listPrice} onChange={(e) => set({ listPrice: digits(e.target.value) })} />
                판매가 <input className="in" inputMode="numeric" value={f.salePrice} onChange={(e) => set({ salePrice: digits(e.target.value) })} />
                {rate > 0 && <small>할인율 {rate}%</small>}
              </td></tr>
              <tr><th>판매 시작일시 <Info>검수 승인 후 지정한 시각부터 상품이 공개됩니다. 미입력 시 현재 시각으로 설정됩니다.</Info></th><td>
                {started ? <small>{f.saleStartedAt.replace('T', ' ')} · 이미 판매를 시작한 상품</small> : <>
                  <input className="in" type="datetime-local" value={f.saleStartedAt} onChange={(e) => set({ saleStartedAt: e.target.value })} />
                </>}
              </td></tr>
              <tr><th>단독</th><td><button type="button" className={'chip' + (f.exclusive ? ' on' : '')} onClick={() => set({ exclusive: !f.exclusive })}>H MALL 단독</button></td></tr>
              {editing && <tr><th>판매 상태 <Info>품절은 여기가 아니라 옵션 재고를 0으로 두면 됩니다.</Info></th><td>
                {statusNames(meta.inspectStatus).map(([v, l]) => <button key={v} type="button" className={'chip' + (f.status === v ? ' on' : '')} onClick={() => set({ status: v })}>{l}</button>)}
              </td></tr>}
            </tbody>
          </table>
        </section>

        <section className="box" {...mark('detail')}>
          <h3>상세 설명 <Info>저장 시 제목, 본문, 굵게, 구분선, 이미지 이외의 태그는 삭제됩니다. 모델의 신장과 착용 사이즈도 입력해 주십시오.</Info></h3>
          <div className="ai-bar">
            <input className="in" value={ai.points} onChange={(e) => setAi({ ...ai, points: e.target.value })} maxLength={300} placeholder="강조할 점 (선택) 예: 출근과 주말에 모두 입는 코트" aria-label="AI 초안에 강조할 점" />
            <button type="button" className="btn sm" onClick={draftDetail} disabled={ai.busy}>{ai.busy ? '초안 작성 중…' : 'AI 설명 초안'}</button>
            {ai.before !== null && !ai.busy && <button type="button" className="btn sm" onClick={undoDraft}>되돌리기</button>}
            <Info>입력한 상품 정보로 초안을 작성하여 본문 상단에 추가합니다. 입력한 정보는 외부 AI 서비스(Anthropic)에 전송됩니다.</Info>
          </div>
          {ai.error && <p className="ai-err" role="alert">{ai.error}</p>}
          {ai.checks.length > 0 && <ul className="ai-chk" role="status">{ai.checks.map((c, i) => <li key={i}>{c}</li>)}</ul>}
          <div className="de-tabs">
            {[['ed', '편집'], ['src', 'HTML'], ['pv', '미리보기']].map(([t, l]) => <button key={t} type="button" className={'de-tab' + (tab === t ? ' on' : '')} onClick={() => switchTab(t)}>{l}</button>)}
          </div>
          {tab === 'ed' && (
            <div className="de-pane on">
              <div className="de-bar">
                <label className="btn sm" onMouseDown={saveRange}>이미지 삽입<input type="file" accept="image/*" multiple hidden onChange={(e) => { insertDetailImages(e.target.files); e.target.value = '' }} /></label>
                <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => cmd('formatBlock', 'h3')}>제목</button>
                <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => cmd('formatBlock', 'p')}>본문</button>
                <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => cmd('bold')}><b>B</b></button>
                <button type="button" onMouseDown={(e) => e.preventDefault()} onClick={() => cmd('insertHorizontalRule')}>구분선</button>
              </div>
              <div ref={editorRef} className="de-ed detail" contentEditable suppressContentEditableWarning onInput={syncFromEditor} onBlur={() => { saveRange(); syncFromEditor() }} onKeyUp={saveRange} onMouseUp={saveRange} />
            </div>
          )}
          {tab === 'src' && <div className="de-pane on"><textarea className="de-src" spellCheck={false} value={html} onChange={(e) => setHtml(e.target.value)} /></div>}
          {tab === 'pv' && <div className="de-pane on"><div className="de-pv detail" dangerouslySetInnerHTML={{ __html: cleanDetail(html) }} /></div>}
        </section>

        <section className="box">
          <h3>컬러 · 사이즈 · 옵션 재고 <Info>등록된 컬러, 사이즈 및 옵션은 삭제할 수 없습니다. 판매를 중단하려면 해당 옵션의 상태를 판매 중지로 변경해 주십시오.</Info></h3>
          <table className="tb kv">
            <tbody>
              <tr {...mark('colors')}><th>컬러</th><td>
                <div className="pf-chips">
                  {f.colors.map((c, i) => (
                    <span className="pf-chip" key={c.key}>
                      <input className="in sm" maxLength={50} value={c.name} onChange={(e) => set({ colors: f.colors.map((x) => (x.key === c.key ? { ...x, name: e.target.value } : x)) })} aria-label="컬러 이름" />
                      <select value={c.colorCode} onChange={(e) => set({ colors: f.colors.map((x) => (x.key === c.key ? { ...x, colorCode: e.target.value } : x)) })} aria-label="표준 색상">
                        {refs.colors.map((s) => <option key={s.code} value={s.code}>표준: {s.name}</option>)}
                      </select>
                      <button type="button" onClick={() => moveIn('colors', i, -1)} disabled={i === 0} aria-label="앞으로">◀</button>
                      {c.colorNo == null && <button type="button" onClick={() => removeColor(c.key)} aria-label="제거">×</button>}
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
              <tr {...mark('sizes')}><th>사이즈</th><td>
                <div className="pf-chips">
                  {f.sizes.map((s, i) => (
                    <span className="pf-chip" key={s.key}>
                      <input className="in xs" maxLength={20} value={s.label} onChange={(e) => set({ sizes: f.sizes.map((x) => (x.key === s.key ? { ...x, label: e.target.value } : x)) })} aria-label="사이즈" />
                      <button type="button" onClick={() => moveIn('sizes', i, -1)} disabled={i === 0} aria-label="앞으로">◀</button>
                      {s.sizeNo == null && <button type="button" onClick={() => removeSize(s.key)} aria-label="제거">×</button>}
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
            <div className="tb-scroll" {...mark('stock')}>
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
          ) : <p className="sub">컬러와 사이즈를 등록하면 옵션 표가 생성됩니다.</p>}
          {stockChanged && (
            <p className="pf-reason">재고 조정 사유 <Info>입력한 변경분만 재고에 반영합니다. 수정 중 주문으로 차감된 수량은 유지됩니다.</Info> <input className="in pf-wide" maxLength={200} value={f.stockReason} onChange={(e) => set({ stockReason: e.target.value })} placeholder="예: 실사 결과 2개 부족, 추가 입고" /></p>
          )}
        </section>

        <section className="box">
          <h3>소재 · 세탁 방법</h3>
          <table className="tb kv">
            <tbody>
              <tr {...mark('materials')}><th>소재 <Info>부위별 혼용률 합계는 100%여야 합니다. 신발·가방 등 혼용률을 표시하지 않는 상품은 비워 두십시오.</Info></th><td>
                {f.materials.map((m) => (
                  <div className="pf-row" key={m.key}>
                    <select value={m.part} onChange={(e) => setMaterial(m.key, { part: e.target.value })} aria-label="부위">{refs.parts.map((p) => <option key={p.code} value={p.code}>{p.name}</option>)}</select>
                    <select value={m.materialCode} onChange={(e) => setMaterial(m.key, { materialCode: e.target.value })} aria-label="소재"><option value="">소재</option>{refs.materials.map((x) => <option key={x.code} value={x.code}>{x.name}</option>)}</select>
                    <input className="in xs" inputMode="decimal" value={m.ratio} onChange={(e) => setMaterial(m.key, { ratio: e.target.value.replace(/[^0-9.]/g, '') })} aria-label="혼용률" />%
                    <button type="button" className="lnk" onClick={() => set({ materials: f.materials.filter((x) => x.key !== m.key) })}>제거</button>
                  </div>
                ))}
                <button type="button" className="btn sm" onClick={() => set({ materials: [...f.materials, { key: uid('m'), part: f.materials.at(-1)?.part || 'OUTER', materialCode: '', ratio: '' }] })}>+ 소재</button>
                <small>{partsUsed.map((p) => { const sum = partSum(p); return sum ? <span key={p} className={sum === 100 ? '' : 'pp-warn'}> · {refs.parts.find((x) => x.code === p)?.name} {sum}%</span> : null })}</small>
              </td></tr>
              <tr {...mark('cares')}><th>세탁 기호</th><td>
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

        <section className="box" {...mark('measures')}>
          <h3>실측 <small>cm · {category ? '카테고리 실측 항목' : '카테고리 선택 시 항목 표시'}</small></h3>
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
          ) : category && <p className="sub">{category.measureItems.length === 0 ? '해당 카테고리에는 실측 항목이 없습니다.' : '사이즈를 등록하면 실측 표가 생성됩니다.'}</p>}
        </section>

        <section className="box" {...mark('notice')}>
          <h3>상품정보제공 고시 <Info>카테고리에 따라 기본 유형이 설정되며 필요 시 변경할 수 있습니다. 필수 입력 항목은 유형별로 다릅니다.</Info></h3>
          <div className="chips">
            {refs.noticeTypes.map((t) => <button key={t.code} type="button" className={'chip' + (f.notice.noticeType === t.code ? ' on' : '')} onClick={() => setNotice({ noticeType: t.code })}>{t.name}</button>)}
          </div>
          <p className="sub"><button type="button" className="lnk" onClick={fillNotice}>소재·색상·치수·취급 주의를 위 입력으로 채우기</button></p>
          {f.notice.noticeType && (
            <table className="tb kv">
              <tbody>
                {has('itemKind', f.notice.noticeType) && <tr {...mark('itemKind')}><th>종류 *</th><td><input className="in pf-wide" maxLength={100} value={f.notice.itemKind} onChange={(e) => setNotice({ itemKind: e.target.value })} placeholder="예: 숄더백" /></td></tr>}
                <tr><th>소재 *</th><td><input className="in pf-wide" maxLength={500} value={f.notice.materialText} onChange={(e) => setNotice({ materialText: e.target.value })} placeholder="예: 겉감: 울 70%, 캐시미어 30% / 안감: 폴리에스터 100%" /></td></tr>
                {has('colorText', f.notice.noticeType) && <tr><th>색상 *</th><td><input className="in pf-wide" maxLength={200} value={f.notice.colorText} onChange={(e) => setNotice({ colorText: e.target.value })} /></td></tr>}
                <tr><th>치수 *</th><td><input className="in pf-wide" maxLength={500} value={f.notice.sizeText} onChange={(e) => setNotice({ sizeText: e.target.value })} /></td></tr>
                {has('weightText', f.notice.noticeType) && <tr><th>중량 *</th><td><input className="in" maxLength={100} value={f.notice.weightText} onChange={(e) => setNotice({ weightText: e.target.value })} placeholder="예: 45g" /></td></tr>}
                <tr {...mark('manufacturer')}><th>제조자 * · 수입자</th><td><input className="in" maxLength={100} value={f.notice.manufacturerName} onChange={(e) => setNotice({ manufacturerName: e.target.value })} placeholder="제조자" /> <input className="in" maxLength={100} value={f.notice.importerName} onChange={(e) => setNotice({ importerName: e.target.value })} placeholder="수입자(수입품만)" /></td></tr>
                <tr {...mark('madeIn')}><th>제조국 *</th><td><input className="in" maxLength={100} value={f.notice.madeIn} onChange={(e) => setNotice({ madeIn: e.target.value })} placeholder="예: 대한민국" /></td></tr>
                <tr><th>취급 시 주의사항 *</th><td><input className="in pf-wide" maxLength={1000} value={f.notice.careText} onChange={(e) => setNotice({ careText: e.target.value })} /></td></tr>
                {has('manufacturedYm', f.notice.noticeType) && <tr {...mark('manufacturedYm')}><th>제조연월 *</th><td><input className="in" maxLength={50} value={f.notice.manufacturedYm} onChange={(e) => setNotice({ manufacturedYm: e.target.value })} placeholder="예: 2026년 10월" /></td></tr>}
                {has('specText', f.notice.noticeType) && <tr><th>주요 사양 * · 보증서</th><td><input className="in pf-wide" maxLength={500} value={f.notice.specText} onChange={(e) => setNotice({ specText: e.target.value })} placeholder="예: 무브먼트, 방수" /> <button type="button" className={'chip' + (f.notice.warrantyCard ? ' on' : '')} onClick={() => setNotice({ warrantyCard: !f.notice.warrantyCard })}>보증서 제공</button></td></tr>}
                <tr><th>품질보증기준 *</th><td><input className="in pf-wide" maxLength={500} value={f.notice.qualityWarranty} onChange={(e) => setNotice({ qualityWarranty: e.target.value })} /> <button type="button" className="lnk" onClick={copyBrand}>브랜드 기본값 복사</button></td></tr>
                <tr><th>A/S 책임자 · 전화 *</th><td><input className="in" maxLength={100} value={f.notice.asManagerName} onChange={(e) => setNotice({ asManagerName: e.target.value })} /> <input className="in" maxLength={30} value={f.notice.asPhone} onChange={(e) => setNotice({ asPhone: e.target.value })} /></td></tr>
              </tbody>
            </table>
          )}
        </section>

        </div>
        </div>

        {guessed.length > 0 && !filling && (
          <div className="pf-sure">
            <label><input type="checkbox" checked={sure} onChange={(e) => { setSure(e.target.checked); if (e.target.checked) setError(null) }} /> 추정해서 채운 값이 실제 상품과 맞는지 확인했습니다</label>
            <p>{guessed.map((x) => <button key={x.name} type="button" onClick={() => show(x.name, true)}>{x.label}</button>)}</p>
          </div>
        )}
        {error && <div className="msg err pf-err">{error}</div>}
        <div className="pf-btns">
          <Link className="btn" to="/partner/products">{editing ? '목록으로' : '취소'}</Link>
          <button type="button" className="btn blk" disabled={busy || uploading + labelUp > 0 || !!filling} onClick={save}>
            {busy ? '저장 중…' : editing ? (meta.inspectStatus === 'REJECTED' ? '저장하고 다시 검수 요청' : '저장') : '검수 요청'}
          </button>
        </div>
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
    labels: s.labels || [],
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
