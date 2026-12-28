import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { preload } from 'react-dom'
import gsap from 'gsap'
import { ScrollTrigger } from 'gsap/ScrollTrigger'
import { api, won } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import ProductCard from '../components/ProductCard.jsx'
import MainHero from '../components/MainHero.jsx'
import { CATEGORY, EXCLUSIVE, MAIN_CREDITS, photoUrl } from '../components/mainPhotos.js'
import { pageState, scrollToPage, setWheelPages } from '../smoothScroll.js'
import { dragRail } from '../dragRail.js'

// 메인 (참고 이미지 docs/ref/main_ref01~04, 사용자 요청 2026-12-23):
// 첫 화면 큰 사진 → 카테고리 사진 4장 → 신상품·인기 상품 탭 → 단독 상품 사진 → 브랜드 목록
gsap.registerPlugin(ScrollTrigger)

const SHOW = 12
const TABS = [
  { key: 'new', label: 'NEW', to: '/products', more: '신상품 전체 보기' },
  { key: 'best', label: 'BEST', to: '/products?sort=popular', more: '인기 상품 전체 보기' },
]

/** 화면에 들어올 때 한 번만 아래에서 부드럽게 올라오는 구역 (움직임은 motion.css, '동작 줄이기'면 그냥 보임) */
function Reveal({ className = '', label, children }) {
  const ref = useRef(null)
  const [seen, setSeen] = useState(false)
  useEffect(() => {
    const io = new IntersectionObserver(([e]) => { if (e.isIntersecting) { setSeen(true); io.disconnect() } }, { rootMargin: '0px 0px -12% 0px' })
    io.observe(ref.current)
    return () => io.disconnect()
  }, [])
  return <section ref={ref} className={`mn-rv${seen ? ' mn-seen' : ''} ${className}`} data-label={label}>{children}</section>
}

/** 문서 맨 위에서 잰 자리 (올라오는 움직임(translate)에 영향받지 않게 offsetTop으로) */
function docTop(el) {
  let y = 0
  for (let n = el; n; n = n.offsetParent) y += n.offsetTop
  return y
}

/** 페이지 단위 스크롤의 구역: 첫 화면 → 구역마다 → 꼬리말(맨 아래).
 *  구역은 헤더 아래 남은 화면의 가운데에(위아래 여백 최대 160, 화면이 낮으면 여백을 줄여서라도 한 화면에).
 *  헤더 아래 화면보다도 길면 위 여백 24로 보여 주고 끝이 보이는 자리(end)까지 휠대로 내려감 */
function mainPages(box) {
  const vh = window.innerHeight
  const slim = parseInt(getComputedStyle(document.documentElement).getPropertyValue('--hd-s'), 10) || 0
  const pages = [{ start: 0, end: 0, label: 'MAIN' }]
  for (const el of box.querySelectorAll(':scope > section:not(.mn-hero)')) {
    const top = docTop(el), h = el.offsetHeight
    if ('hdOver' in el.dataset) { pages.push({ start: top, end: top, label: el.dataset.label }); continue }
    const room = vh - slim - h
    if (room >= 0) {
      // 위쪽 여백을 아래보다 조금 넉넉히 (브랜드는 줄 간격이 화면 높이만큼 늘어나 위아래가 거의 같게)
      const start = top - slim - Math.min(160, room * (el.classList.contains('mn-brands') ? 0.55 : 0.65))
      pages.push({ start, end: start, label: el.dataset.label })
    } else pages.push({ start: top - slim - 24, end: top + h + 24 - vh, label: el.dataset.label })
  }
  pages.push({ start: Infinity, end: Infinity })
  return pages
}

const Arrow = () => <svg className="mn-arr" viewBox="0 0 28 10" width="28" height="10" aria-hidden="true"><path d="M0 5h26M22 1l4 4-4 4" fill="none" stroke="currentColor" strokeWidth="1.4" /></svg>

/** 상품 한 줄: 마우스로 끌어 옆으로 넘김(dragRail), 커서는 ‹ DRAG › 동그라미. 콘텐츠 폭까지만 보임.
 *  보이는 줄이면 양 끝에 닿았는지를 알려 줌(좌우 화살표를 막으려고) */
function Rail({ items, active, onEdge, elRef }) {
  const ref = useRef(null)
  useEffect(() => dragRail(ref.current), [])
  useEffect(() => {
    if (!active) return undefined
    const el = ref.current
    const tell = () => {
      const max = el.scrollWidth - el.clientWidth
      onEdge({ start: el.scrollLeft <= 2, end: el.scrollLeft >= max - 2 })
    }
    tell()
    el.addEventListener('scroll', tell, { passive: true })
    const ro = new ResizeObserver(tell)
    ro.observe(el)
    return () => { el.removeEventListener('scroll', tell); ro.disconnect() }
  }, [active, onEdge, items])
  return (
    <div ref={(el) => { ref.current = el; elRef(el) }} className="pl-grid mn-rail" data-cursor="DRAG" data-cursor-tone="dark" data-cursor-arrows="">
      {items?.map((p) => <ProductCard key={p.productCode} p={p} list />)}
    </div>
  )
}

const Chevron = ({ dir }) => <svg viewBox="0 0 16 16" width="16" height="16" aria-hidden="true"><path d={dir < 0 ? 'M10 3 5 8l5 5' : 'M6 3l5 5-5 5'} fill="none" stroke="currentColor" strokeWidth="1.4" /></svg>

/** 신상품 · 인기 상품. 두 줄을 같은 자리에 겹쳐 두어 탭을 바꿔도 아래가 밀리지 않음.
 *  탭 선은 가는 쪽 끝이 먼저 늘어나고 뒤 끝이 따라옴, 점은 선이 멈춘 뒤 나타남 (motion.css). 제목 줄의 좌우 화살표는 보이는 상품 수만큼 넘김 */
function Picks({ lists }) {
  const [tab, setTab] = useState(0)
  const [edge, setEdge] = useState({ start: true, end: true })
  const rails = useRef([])
  const stage = useRef(null)
  useEffect(() => {
    const box = stage.current
    const set = () => {
      const im = box.querySelector('.mn-panes > .on .card .im')
      if (im) box.style.setProperty('--ay', im.offsetHeight / 2 + 'px')
    }
    set()
    const ro = new ResizeObserver(set)
    ro.observe(box)
    return () => ro.disconnect()
  }, [lists, tab])
  const onEdge = useCallback((e) => setEdge((p) => (p.start === e.start && p.end === e.end ? p : e)), [])
  const move = (dir) => {
    const el = rails.current[tab]
    const card = el?.querySelector('.card')
    if (!card) return
    const w = card.offsetWidth + 2
    const max = el.scrollWidth - el.clientWidth
    // 보이는 만큼(온전히 보이는 카드 수) 넘기고 카드 왼쪽 끝에 맞춤
    const to = Math.min(max, Math.max(0, Math.round((el.scrollLeft + dir * w * Math.max(1, Math.floor(el.clientWidth / w))) / w) * w))
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) el.scrollLeft = to
    else gsap.to(el, { scrollLeft: to, duration: 0.8, ease: 'power3.out', overwrite: true })
  }
  return (
    <Reveal className="wrap mn-picks" label="COLLECTION">
      {/* 제목 줄: 가운데 제목 · 오른쪽 전체 보기 */}
      <div className="mn-picks-hd">
        <span aria-hidden="true" />
        <h2 className="mn-h">COLLECTION</h2>
        <Link className="mn-more" to={TABS[tab].to}>{TABS[tab].more}<Arrow /></Link>
      </div>
      <div className={`mn-tabs at${tab}`} style={{ '--at': tab }}>
        {TABS.map((t, i) => <button key={t.key} type="button" className={i === tab ? 'on' : undefined} aria-pressed={i === tab} onClick={() => setTab(i)}>{t.label}</button>)}
        <i aria-hidden="true" />
      </div>
      {/* 좌우 화살표는 콘텐츠 폭 양 끝에 반쯤 걸쳐 사진 가운데 높이에 (--ay: 사진 높이의 반, 아래 효과에서 잼) */}
      <div className="mn-stage" ref={stage}>
      <button type="button" className="mn-nav prev" onClick={() => move(-1)} disabled={edge.start} aria-label="이전 상품"><Chevron dir={-1} /></button>
      <button type="button" className="mn-nav next" onClick={() => move(1)} disabled={edge.end} aria-label="다음 상품"><Chevron dir={1} /></button>
      <div className="mn-panes">
        {TABS.map((t, i) => (
          <div key={t.key} className={i === tab ? 'on' : undefined} inert={i !== tab}>
            <Rail items={lists[t.key]} active={i === tab} onEdge={onEdge} elRef={(el) => { rails.current[i] = el }} />
          </div>
        ))}
      </div>
      </div>
    </Reveal>
  )
}

/** 오른쪽 구역 표시 (페이지 단위 스크롤): 번호와 선, 지금 구역은 긴 금색 선, 마우스를 올리면 구역 이름, 누르면 그 구역으로.
 *  어두운 사진 위에서는 흰색. 태블릿 이하에서는 숨김 */
function PageNav() {
  const [st, setSt] = useState(null)
  useEffect(() => {
    let raf = 0
    const read = () => {
      raf = 0
      const s = pageState()
      if (!s) return
      const items = s.pages.map((p, i) => ({ i, label: p.label })).filter((p) => p.label)
      if (!items.length) return
      const at = s.pages[s.at]?.label ? s.at : items[items.length - 1].i // 꼬리말이면 마지막 구역
      // 뒤에 어두운 사진(첫 화면·카테고리·단독 상품)이 있으면 흰색
      const behind = document.elementsFromPoint(window.innerWidth - 60, window.innerHeight / 2).find((e) => !e.closest('.mn-dots'))
      const light = !!behind?.closest('.mn-hero, .mn-cate-l a, .mn-ex-box')
      const key = at + '|' + light + '|' + items.map((p) => p.i + p.label).join()
      setSt((prev) => (prev?.key === key ? prev : { key, at, light, items }))
    }
    const ask = () => { if (!raf) raf = requestAnimationFrame(read) }
    ask()
    window.addEventListener('scroll', ask, { passive: true })
    window.addEventListener('resize', ask)
    const ro = new ResizeObserver(ask)
    ro.observe(document.body)
    return () => { cancelAnimationFrame(raf); window.removeEventListener('scroll', ask); window.removeEventListener('resize', ask); ro.disconnect() }
  }, [])
  if (!st) return null
  return (
    <nav className={`mn-dots${st.light ? ' light' : ''}`} aria-label="메인 구역">
      {st.items.map((p, n) => (
        <button key={p.label} type="button" className={p.i === st.at ? 'on' : undefined} aria-current={p.i === st.at ? 'true' : undefined} onClick={() => scrollToPage(p.i)}>
          <span>{p.label}</span><em>{String(n + 1).padStart(2, '0')}</em><i aria-hidden="true" />
        </button>
      ))}
    </nav>
  )
}

/** 단독 상품: 화면을 꽉 채운 사진 배경(헤더는 그 위에서 투명, 흰 글자)을 어둡게 누르고 그 위 가운데에 글 (사용자 요청 2026-12-28: 첫 화면처럼 보이지 않게 글은 작게 모음).
 *  들어올 때 사진이 콘텐츠 폭에서 화면 끝까지 펼쳐지고, 글이 차례로 올라옴(스크롤에 맞춰) */
function Exclusive() {
  const box = useRef(null)
  useEffect(() => {
    const el = box.current
    const mm = gsap.matchMedia()
    mm.add('(prefers-reduced-motion: no-preference)', () => {
      const side = () => Math.max(24, (window.innerWidth - 1440) / 2, window.innerWidth * 0.06) // 처음 상자: 콘텐츠 폭(좁은 화면도 양옆 6%는 비워 펼쳐지는 게 보이게)
      gsap.fromTo(el.querySelector('.mn-ex-pic'), { clipPath: () => `inset(0px ${side()}px)` }, { clipPath: 'inset(0px 0px)', ease: 'none', scrollTrigger: { trigger: el, start: 'top bottom', end: 'top top', scrub: true, invalidateOnRefresh: true } })
      gsap.from(el.querySelectorAll('.mn-ex-in > *'), { opacity: 0, y: 32, stagger: 0.2, ease: 'none', scrollTrigger: { trigger: el, start: 'top 55%', end: 'top 10%', scrub: true } })
    })
    return () => mm.revert()
  }, [])
  const src = (w) => `https://images.unsplash.com/photo-${EXCLUSIVE.id}?rect=${EXCLUSIVE.rect}&w=${w}&q=75&auto=format`
  return (
    <section ref={box} className="mn-ex" data-label="EXCLUSIVE" data-hd-over="light">
      <div className="mn-ex-box">
        <div className="mn-ex-in">
          <p className="mn-ex-eye">ONLY AT H MALL</p>
          <h2 className="mn-ex-h">EXCLUSIVE</h2>
          <p className="mn-ex-lead">다른 곳에서는 찾을 수 없는, H MALL 단독 상품</p>
          <Link className="mn-ex-more" to="/products?exclusive=Y">단독 상품 보기<Arrow /></Link>
        </div>
        <div className="mn-ex-pic"><img src={src(2400)} srcSet={`${src(1200)} 1200w, ${src(2400)} 2400w`} sizes="(max-aspect-ratio:3/2) 150vh, 100vw" alt="" loading="lazy" /></div>
      </div>
    </section>
  )
}

/** 브랜드: 왼쪽 사진은 오른쪽에서 가리킨 브랜드의 상품 사진 */
function BrandList({ rows }) {
  const [at, setAt] = useState(0)
  // 처음 가리킬 때도 로고가 바로 뜨도록 마우스 환경에서만 미리 받는다.
  useEffect(() => {
    if (!window.matchMedia('(hover:hover) and (pointer:fine) and (prefers-reduced-motion:no-preference)').matches) return
    for (const { logo } of rows) {
      if (logo) preload(logo, { as: 'image' })
    }
  }, [rows])
  return (
    <Reveal className="wrap mn-brands" label="BRAND">
      <div className="mn-br-l">
        <h2 className="mn-h">BRAND</h2>
        <Link className="mn-br-pic" to={`/brands/${rows[at].id}`} data-cursor={rows[at].initials} data-cursor-logo={rows[at].logo} aria-hidden="true" tabIndex={-1}>{rows.map((r, i) => <img key={r.id} className={i === at ? 'on' : undefined} src={r.img} alt="" loading="lazy" />)}</Link>
      </div>
      <div className="mn-br-r">
        <ul>{rows.map((r, i) => (
          <li key={r.id}><Link to={`/brands/${r.id}`} data-cursor={r.initials} data-cursor-logo={r.logo} className={i === at ? 'on' : undefined} onPointerEnter={() => setAt(i)} onFocus={() => setAt(i)}>
            <img src={r.img} alt="" loading="lazy" />
            <span className="mn-br-t"><b>{r.name}</b><span>{r.text}</span></span>
            <small>{r.type}</small><Arrow />
          </Link></li>
        ))}</ul>
        <Link className="mn-more" to="/brands">브랜드 전체 보기<Arrow /></Link>
      </div>
    </Reveal>
  )
}

// 가방 브랜드는 가방 사진이 먼저 보이게
const brandRow = ({ brand: b, preview }) => ({
  id: b.brandId, logo: b.logoUrl, initials: b.initials || b.brandNameEn.slice(0, 2), name: b.brandNameEn, text: b.description, type: b.typeName,
  img: (preview.find((p) => p.rootCategory === 'BAG') ?? preview[0])?.imageUrl,
})

export default function Main() {
  const { setCredits } = useApp()
  const [lists, setLists] = useState({})
  const [brands, setBrands] = useState([])
  const [error, setError] = useState(null)
  const box = useRef(null)
  useTitle('메인')

  // 화면이 사라지는 순간 바로 풀리게 layout effect로 (늦으면 없어진 화면의 구역을 재려다 오류)
  useLayoutEffect(() => setWheelPages(() => mainPages(box.current)), [])
  // 목록이 늦게 와서 위 구역 높이가 바뀌면 스크롤 효과의 시작·끝 자리를 다시 잼
  useEffect(() => { ScrollTrigger.refresh() }, [lists, brands])

  useEffect(() => {
    let alive = true
    setCredits(MAIN_CREDITS)
    Promise.all([api('/main'), api('/products?sort=popular'), api('/brands')])
      .then(([m, b, br]) => {
        if (!alive) return
        setLists({ new: m.data.newArrivals.slice(0, SHOW), best: b.data.items.slice(0, SHOW) })
        setBrands(br.data.brands.filter((x) => x.preview.length > 0).slice(0, 6).map(brandRow))
        setCredits([...new Set([...MAIN_CREDITS, ...m.photoCredits, ...(b.photoCredits ?? []), ...(br.photoCredits ?? [])])])
      })
      .catch((e) => { if (alive) setError(e.message) })
    return () => { alive = false }
  }, [setCredits])

  return (
    <div className="mn" ref={box}>
      <MainHero />
      <PageNav />

      <Reveal className="mn-cate" label="CATEGORY">
        <div className="wrap mn-intro">
          <p className="mn-eye">CATEGORY</p>
          <h2 className="mn-h">옷부터 잡화까지 한곳에서</h2>
          <p>디자이너, 수입, 자체 브랜드의 의류와 신발, 가방, 잡화를 모았습니다. 찾는 종류부터 골라 보세요.</p>
        </div>
        {/* 참고: seowooin.com BUSINESS. 화면 폭 4칸, 평소에는 어둡게 덮였다가 마우스를 올리면 걷히고 이름 아래 화살표 동그라미 */}
        <div className="mn-cate-l">{CATEGORY.map((c) => (
          <Link key={c.code} to={`/products?category=${c.code}`}>
            <img src={photoUrl(c, 720, 1040)} alt="" loading="lazy" />
            <span className="mn-cate-t"><small>{c.en}</small><b>{c.label}</b><i aria-hidden="true"><Arrow /></i></span>
          </Link>
        ))}</div>
      </Reveal>

      {error && <div className="wrap"><div className="msg err">{error}</div></div>}
      <Picks lists={lists} />

      <Exclusive />

      {brands.length > 0 && <BrandList rows={brands} />}
    </div>
  )
}
