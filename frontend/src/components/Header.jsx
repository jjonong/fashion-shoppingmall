import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import { useApp } from '../AppContext.jsx'

export default function Header() {
  const { member, setMember } = useApp()
  const navigate = useNavigate()
  const [q, setQ] = useState('')

  const logout = async () => {
    await api('/logout', { method: 'POST' })
    setMember(null)
    navigate('/')
  }

  return (
    <header className="hd"><div className="wrap hd-in">
      <Link className="logo" to="/">FASHION MALL</Link>
      <nav className="gnb">
        <Link to="/products?gender=WOMEN">WOMEN</Link><Link to="/products?gender=MEN">MEN</Link>
        <Link to="/products">NEW</Link><Link to="/products?sort=popular">BEST</Link>
        <Link to="/brands">BRAND</Link><Link to="/products?exclusive=Y">EXCLUSIVE</Link>
      </nav>
      <div className="hd-r">
        <form className="search" onSubmit={(e) => { e.preventDefault(); navigate('/search?q=' + encodeURIComponent(q)) }}>
          <input type="search" value={q} onChange={(e) => setQ(e.target.value)} placeholder="브랜드, 상품을 검색하세요" aria-label="검색어" />
        </form>
        {member === null && <><Link to="/login">로그인</Link><Link to="/join">회원가입</Link></>}
        {member && <>
          <span className="hd-me"><b>{member.nickname}</b>님 <small>{member.gradeCode}</small></span>
          <button type="button" className="lnk-btn" onClick={logout}>로그아웃</button>
        </>}
        <Link to="/mypage/orders">MY</Link><Link to="/mypage/benefit">찜</Link><Link to="/cart">장바구니</Link>
      </div>
    </div></header>
  )
}
