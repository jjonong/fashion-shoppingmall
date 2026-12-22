import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import { useApp } from '../AppContext.jsx'
import logo from '../assets/logo.svg'
import logoWhite from '../assets/logo-white.svg'
import icUser from '../assets/icons/user.svg'
import icHeart from '../assets/icons/heart.svg'
import icCart from '../assets/icons/cart.svg'
import icSearch from '../assets/icons/search.svg'
import { subVisualOf } from './SubVisual.jsx'
import { searchUrl } from '../pages/Search.jsx'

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

export default function Header() {
  const { member, setMember, cartCount, setCartCount } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [q, setQ] = useState('')
  // 좁은 화면: 검색창은 [검색]을 눌러야 헤더 아래에 펼쳐짐 (넓은 화면은 늘 보임)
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
    setMember(null)
    setCartCount(0)
    navigate('/')
  }

  // 서브비주얼 화면: 사진 위에서는 투명 헤더(글자색은 사진에 맞춰 흰색/검정), 사진을 지나 내려가면 흰 헤더
  const sv = subVisualOf(location.pathname, location.search)
  const [overTop, setOverTop] = useState(true)
  useEffect(() => {
    if (!sv) return undefined
    const onScroll = () => {
      const img = document.querySelector('.sv')
      const hd = document.querySelector('.hd')
      setOverTop(!img || !hd || window.scrollY < img.offsetHeight - hd.offsetHeight)
    }
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    window.addEventListener('resize', onScroll)
    return () => { window.removeEventListener('scroll', onScroll); window.removeEventListener('resize', onScroll) }
  }, [sv])
  const over = sv && overTop && !searchOpen
  const light = over && sv.tone === 'light'

  // 사람 아이콘: 로그인 전이면 로그인 화면, 로그인 회원이면 닉네임·마이페이지·로그아웃 작은 메뉴
  const [meOpen, setMeOpen] = useState(false)
  useEffect(() => { setMeOpen(false) }, [location.pathname, location.search])

  return (
    <header className={'hd' + (searchOpen ? ' search-on' : '') + (over ? ' hd-over' : '') + (light ? ' hd-light' : '')}><div className="wrap hd-in">
      <Link className="logo" to="/"><img src={light ? logoWhite : logo} alt="H MALL" /></Link>
      <nav className="gnb">
        <Link to="/products?gender=WOMEN">WOMEN</Link><Link to="/products?gender=MEN">MEN</Link>
        <Link to="/products">NEW</Link><Link to="/products?sort=popular">BEST</Link>
        <Link to="/brands">BRAND</Link><Link to="/products?exclusive=Y">EXCLUSIVE</Link>
      </nav>
      <div className="hd-r">
        <form className="search" role="search" onSubmit={(e) => { e.preventDefault(); if (q.trim()) pick(q, 'TYPED') }}>
          <input ref={searchRef} type="search" value={q} onChange={(e) => setQ(e.target.value)} maxLength={50} placeholder="브랜드 및 상품을 검색하세요." aria-label="검색어"
            onFocus={openSuggest} onBlur={() => setSuggest(null)} onKeyDown={(e) => { if (e.key === 'Escape') e.currentTarget.blur() }} />
          <button type="submit" className="search-go" aria-label="검색"><img src={icSearch} alt="" width="16" height="16" /></button>
          <SearchSuggest data={suggest} onPick={pick} onDelete={deleteRecent} />
        </form>
        <button type="button" className="hd-ic hd-sbtn" onClick={() => setSearchOpen(!searchOpen)} aria-expanded={searchOpen} aria-label={searchOpen ? '검색 닫기' : '검색'}>
          <img src={icSearch} alt="" width="16" height="16" /></button>
        <div className="hd-icons">
          {member === null && <Link className="hd-ic" to="/login" aria-label="로그인" title="로그인"><img src={icUser} alt="" width="24" height="24" /></Link>}
          {member && <div className="hd-me-wrap" onMouseLeave={() => setMeOpen(false)}>
            <button type="button" className="hd-ic" onClick={() => setMeOpen(!meOpen)} aria-expanded={meOpen} aria-label="내 메뉴" title={member.nickname + '님'}>
              <img src={icUser} alt="" width="24" height="24" /></button>
            {meOpen && <div className="hd-me-menu">
              <p className="hd-me"><b>{member.nickname}</b>님 <small>{member.gradeCode}</small></p>
              <Link to="/mypage/orders">주문 내역</Link><Link to="/mypage/benefit">찜·쿠폰·포인트</Link><Link to="/mypage/info">회원 정보</Link>
              <button type="button" className="lnk-btn" onClick={logout}>로그아웃</button>
            </div>}
          </div>}
          <Link className="hd-ic" to="/mypage/benefit" aria-label="찜" title="찜"><img src={icHeart} alt="" width="24" height="24" /></Link>
          <Link className="hd-ic hd-cart" to="/cart" aria-label="장바구니" title="장바구니"><img src={icCart} alt="" width="24" height="24" />{cartCount > 0 && <b className="cnt">{cartCount}</b>}</Link>
        </div>
      </div>
    </div></header>
  )
}
