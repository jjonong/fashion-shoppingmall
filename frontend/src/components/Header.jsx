import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import { useApp } from '../AppContext.jsx'
import logo from '../assets/logo.svg'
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
        <form className="search" role="search" onSubmit={(e) => { e.preventDefault(); if (q.trim()) pick(q, 'TYPED') }}>
          <input ref={searchRef} type="search" value={q} onChange={(e) => setQ(e.target.value)} maxLength={50} placeholder="브랜드, 상품을 검색하세요" aria-label="검색어"
            onFocus={openSuggest} onBlur={() => setSuggest(null)} onKeyDown={(e) => { if (e.key === 'Escape') e.currentTarget.blur() }} />
          <SearchSuggest data={suggest} onPick={pick} onDelete={deleteRecent} />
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
