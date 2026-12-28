import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { clearRecent } from '../recent.js'
import { api } from '../api.js'
import { useApp } from '../AppContext.jsx'
import logo from '../assets/logo.svg'
import logoWhite from '../assets/logo-white.svg'
import { scrollToTop } from '../smoothScroll.js'
import icUser from '../assets/icons/user.svg'
import icHeart from '../assets/icons/heart.svg'
import icCart from '../assets/icons/cart.svg'
import icSearch from '../assets/icons/search.svg'
import { subVisualOf } from './SubVisual.jsx'
import { HERO } from './mainPhotos.js'
import { MENUS } from './menus.js'
import { MegaMenu, useHoverMenu } from './CategoryMenu.jsx'
import { searchUrl } from '../pages/Search.jsx'


/** 선 아이콘: SVG 모양대로 색을 칠해서 글자색처럼 바꿀 수 있음 (확대하지 않아 깨지지 않음) */
const Icon = ({ src }) => <span className="ic" style={{ '--ic': `url("${src}")` }} />

/** 지금 화면이 속한 메뉴 (카테고리만 고른 목록·상세 등은 없음) */
function nowMenu(pathname, search) {
  if (pathname.startsWith('/brands')) return 'BRAND'
  if (pathname !== '/products') return null
  const p = new URLSearchParams(search)
  if (p.get('exclusive') === 'Y') return 'EXCLUSIVE'
  if (p.get('gender')) return p.get('gender')
  if (p.get('category')) return null
  return p.get('sort') === 'popular' ? 'BEST' : 'NEW'
}

/** 검색창 아래: 최근 검색어(하나씩·전체 지우기) + 인기 검색어. 누르면 그 검색어로 검색 */
function SearchSuggest({ data, onPick, onDelete }) {
  if (!data) return null
  return (
    <div className="sg" onMouseDown={(e) => e.preventDefault()}>
      <div className="sg-col">
        <div className="sg-h"><b>최근 검색어</b>{data.recent.length > 0 && <button type="button" className="lnk-btn" onClick={() => onDelete(null)}>전체 삭제</button>}</div>
        {data.recent.length === 0 ? <p className="sg-none">최근 검색어가 없습니다.</p>
          : <ul>{data.recent.map((k) => (
            <li key={k}><button type="button" className="sg-k" onClick={() => onPick(k, 'TYPED')}>{k}</button>
              <button type="button" className="sg-x" onClick={() => onDelete(k)} aria-label={k + ' 지우기'}>×</button></li>
          ))}</ul>}
      </div>
      <div className="sg-col">
        <div className="sg-h"><b>인기 검색어</b></div>
        {data.popular.length === 0 ? <p className="sg-none">아직 없습니다.</p>
          : <ol>{data.popular.map((k, i) => <li key={k}><button type="button" className="sg-k" onClick={() => onPick(k, 'POPULAR')}><b>{i + 1}</b>{k}</button></li>)}</ol>}
      </div>
    </div>
  )
}

const isWide = () => window.matchMedia('(min-width:1025px)').matches

export default function Header() {
  const { member, setMember, cartCount, setCartCount } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [q, setQ] = useState('')
  // 평소에는 돋보기만, 누르면 펼쳐짐 (넓은 화면은 그 자리에서 옆으로, 좁은 화면은 헤더 아래로)
  const [searchOpen, setSearchOpen] = useState(false)
  const searchRef = useRef(null)
  const [suggest, setSuggest] = useState(null) // 검색창을 누르면 받음
  useEffect(() => { setSearchOpen(false); setSuggest(null) }, [location.pathname, location.search])
  // 검색 화면이면 검색창에 지금 검색어
  useEffect(() => {
    setQ(location.pathname === '/search' ? new URLSearchParams(location.search).get('q') ?? '' : '')
  }, [location.pathname, location.search])
  const openSuggest = () => { api('/search/suggest').then(setSuggest).catch(() => {}) }
  const pick = (k, input) => { setSuggest(null); searchRef.current?.blur(); navigate(searchUrl(k, input)) }
  const deleteRecent = (keyword) => {
    api('/search/recent/delete', { method: 'POST', body: { keyword } }).then(setSuggest).catch(() => {})
  }
  useEffect(() => { if (searchOpen) searchRef.current?.focus() }, [searchOpen])

  const logout = async () => {
    setMeOpen(false)
    await api('/logout', { method: 'POST' })
    clearRecent()
    setMember(null)
    setCartCount(0)
    navigate('/')
  }

  // 맨 위: 메인·서브비주얼 화면이면 투명 헤더(글자색은 사진에 맞춰 흰색/검정). 조금이라도 내리면 낮은 흰 헤더
  const sv = location.pathname === '/' ? HERO : subVisualOf(location.pathname, location.search)
  const [scrolled, setScrolled] = useState(false)
  // 화면 중간의 사진 구역(data-hd-over="light|dark", 메인 단독 상품)이 헤더 밑을 덮으면 그 동안도 투명 헤더
  const [photo, setPhoto] = useState(null)
  useEffect(() => {
    const onScroll = () => {
      setScrolled(window.scrollY > 0)
      const hh = parseInt(getComputedStyle(document.documentElement).getPropertyValue('--hd-s'), 10) || 65
      const el = [...document.querySelectorAll('[data-hd-over]')].find((e) => { const r = e.getBoundingClientRect(); return r.top <= 1 && r.bottom >= hh })
      setPhoto(el ? el.dataset.hdOver : null)
    }
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [location.pathname])
  const mega = useHoverMenu()
  // 닫을 때 위로 올라가는 동안은 그리던 메뉴를 남겨 두었다가 치움 (header.css .mega의 올라가는 시간보다 조금 길게)
  const [lastMenu, setLastMenu] = useState(null)
  useEffect(() => {
    if (mega.open) { setLastMenu(mega.open); return undefined }
    const t = setTimeout(() => setLastMenu(null), 400)
    return () => clearTimeout(t)
  }, [mega.open])
  const megaMenu = mega.open ?? lastMenu
  // 서브메뉴가 열려 있으면(올라가는 동안에도) 사진 위에서도 흰 헤더
  const over = (photo || (sv && !scrolled)) && !(searchOpen && !isWide()) && !megaMenu
  const light = over && (photo ? photo === 'light' : sv.tone === 'light')
  const now = nowMenu(location.pathname, location.search)

  // 이름 + 사람 아이콘: 로그인 전이면 [비회원] → 로그인 화면, 로그인 회원이면 닉네임·마이페이지·로그아웃 작은 메뉴
  const [meOpen, setMeOpen] = useState(false)
  useEffect(() => { setMeOpen(false) }, [location.pathname, location.search])

  return (
    <header className={'hd' + (searchOpen ? ' search-on' : '') + (scrolled ? ' hd-slim' : '') + (over ? ' hd-over' : '') + (light ? ' hd-light' : '')} {...mega.area}><div className="wrap hd-in">
      {/* 메인에서 누르면 첫 화면으로 부드럽게 올라감 (다른 화면에서는 메인으로 이동하며 맨 위) */}
      <Link className="logo" to="/" onClick={(e) => { if (location.pathname === '/') { e.preventDefault(); scrollToTop() } }}><img src={light ? logoWhite : logo} alt="H MALL" /></Link>
      <nav className="gnb">
        {MENUS.map((m) => <Link key={m.label} to={m.to} className={mega.open === m || (!mega.open && now === m.label) ? 'on' : undefined} aria-current={now === m.label ? 'page' : undefined} {...mega.item(m, 'mega')}>{m.label}</Link>)}
      </nav>
      <div className="hd-r" onPointerEnter={() => mega.set(null, 180)}>
        {/* 취향 추천: 로그인하지 않아도 들어감. 폰에서는 메뉴 줄 오른쪽 끝에 (header.css) */}
        <Link className="hd-taste" to="/taste" aria-current={location.pathname === '/taste' ? 'page' : undefined}>
          <svg viewBox="0 0 16 16" width="16" height="16" aria-hidden="true"><path d="M7 1.5c.6 3.6 1.9 4.9 5.5 5.5C8.900 7.600 7.600 8.900 7 12.500 6.400 8.900 5.100 7.600 1.500 7 5.100 6.400 6.400 5.100 7 1.500ZM12.800 10.200c.25 1.500.8 2.050 2.300 2.300-1.500.25-2.050.8-2.300 2.300-.25-1.500-.8-2.050-2.300-2.300 1.500-.25 2.050-.8 2.300-2.300Z" fill="currentColor" /></svg>취향 추천</Link>
        <form className="search" role="search" onSubmit={(e) => { e.preventDefault(); if (q.trim()) pick(q, 'TYPED'); else if (isWide()) setSearchOpen(false) }}
          onBlur={(e) => { if (isWide() && !e.currentTarget.contains(e.relatedTarget)) setSearchOpen(false) }}>
          <input ref={searchRef} type="search" value={q} onChange={(e) => setQ(e.target.value)} maxLength={50} placeholder="브랜드 및 상품을 검색하세요." aria-label="검색어"
            onFocus={openSuggest} onBlur={() => setSuggest(null)} onKeyDown={(e) => { if (e.key === 'Escape') e.currentTarget.blur() }} />
          <button type="submit" className="search-go" aria-label="검색"><Icon src={icSearch} /></button>
          <SearchSuggest data={suggest} onPick={pick} onDelete={deleteRecent} />
        </form>
        <button type="button" className="hd-ic hd-sbtn" onClick={() => setSearchOpen(!searchOpen)} aria-expanded={searchOpen} aria-label={searchOpen ? '검색 닫기' : '검색'}>
          <Icon src={icSearch} /></button>
        <div className="hd-icons">
          {member === null && <Link className="hd-ic hd-user" to="/login" aria-label="비회원, 로그인하기" title="로그인"><span className="hd-name">비회원</span><Icon src={icUser} /></Link>}
          {member && <div className="hd-me-wrap" onMouseLeave={() => setMeOpen(false)}>
            <button type="button" className="hd-ic hd-user" onClick={() => setMeOpen(!meOpen)} aria-expanded={meOpen} aria-label={member.nickname + '님, 내 메뉴'} title={member.nickname + '님'}>
              <span className="hd-name"><b>{member.nickname}</b>님</span><Icon src={icUser} /></button>
            {meOpen && <div className="hd-me-menu">
              <p className="hd-me"><b>{member.nickname}</b>님 <small>{member.gradeCode}</small></p>
              <Link to="/mypage/orders">주문 내역</Link><Link to="/mypage/benefit">찜</Link><Link to="/mypage/benefit?tab=coupon">쿠폰</Link><Link to="/mypage/benefit?tab=point">포인트</Link><Link to="/taste">취향 추천</Link><Link to="/mypage/info">회원 정보</Link>
              <button type="button" className="lnk-btn" onClick={logout}>로그아웃</button>
            </div>}
          </div>}
          <Link className="hd-ic" to="/mypage/benefit" aria-label="찜" title="찜"><Icon src={icHeart} /></Link>
          <Link className="hd-ic hd-cart" to="/cart" aria-label="장바구니" title="장바구니"><Icon src={icCart} />{cartCount > 0 && <b className="cnt">{cartCount}</b>}</Link>
        </div>
      </div>
    </div>{megaMenu && <MegaMenu id="mega" menu={megaMenu} open={!!mega.open} {...mega.panel} />}</header>
  )
}
