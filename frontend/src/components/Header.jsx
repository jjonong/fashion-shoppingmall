import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import { useApp } from '../AppContext.jsx'
import logo from '../assets/logo.svg'

export default function Header() {
  const { member, setMember, cartCount, setCartCount } = useApp()
  const navigate = useNavigate()
  const location = useLocation()
  const [q, setQ] = useState('')
  // 좁은 화면: 검색창은 [검색]을 눌러야 헤더 아래에 펼쳐짐 (넓은 화면은 늘 보임)
  const [searchOpen, setSearchOpen] = useState(false)
  const searchRef = useRef(null)
  useEffect(() => { setSearchOpen(false) }, [location.pathname, location.search])
  useEffect(() => { if (searchOpen) searchRef.current?.focus() }, [searchOpen])

  const logout = async () => {
    await api('/logout', { method: 'POST' })
    setMember(null)
    setCartCount(0)
    navigate('/')
  }

  return (
    <header className={'hd' + (searchOpen ? ' search-on' : '')}><div className="wrap hd-in">
      <Link className="logo" to="/"><img src={logo} alt="H MALL" /></Link>
      <nav className="gnb">
        <Link to="/products?gender=WOMEN">WOMEN</Link><Link to="/products?gender=MEN">MEN</Link>
        <Link to="/products">NEW</Link><Link to="/products?sort=popular">BEST</Link>
        <Link to="/brands">BRAND</Link><Link to="/products?exclusive=Y">EXCLUSIVE</Link>
      </nav>
      <div className="hd-r">
        <form className="search" role="search" onSubmit={(e) => { e.preventDefault(); navigate('/search?q=' + encodeURIComponent(q)) }}>
          <input ref={searchRef} type="search" value={q} onChange={(e) => setQ(e.target.value)} placeholder="브랜드, 상품을 검색하세요" aria-label="검색어" />
        </form>
        <button type="button" className="lnk-btn hd-sbtn" onClick={() => setSearchOpen(!searchOpen)} aria-expanded={searchOpen}>{searchOpen ? '닫기' : '검색'}</button>
        {member === null && <><Link to="/login">로그인</Link><Link className="hd-pc" to="/join">회원가입</Link></>}
        {member && <>
          <span className="hd-me hd-pc"><b>{member.nickname}</b>님 <small>{member.gradeCode}</small></span>
          <button type="button" className="lnk-btn" onClick={logout}>로그아웃</button>
        </>}
        <Link to="/mypage/orders">MY</Link><Link className="hd-pc" to="/mypage/benefit">찜</Link><Link to="/cart" className="hd-cart">장바구니{cartCount > 0 && <b className="cnt">{cartCount}</b>}</Link>
      </div>
    </div></header>
  )
}
