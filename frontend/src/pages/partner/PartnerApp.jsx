import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { Link, Navigate, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../../api.js'
import logo from '../../assets/logo.svg'
import PartnerLogin from './PartnerLogin.jsx'
import PartnerDashboard from './PartnerDashboard.jsx'
import PartnerOrders from './PartnerOrders.jsx'
import PartnerCancels from './PartnerCancels.jsx'
import PartnerClaims from './PartnerClaims.jsx'
import PartnerReviews from './PartnerReviews.jsx'
import PartnerQuestions from './PartnerQuestions.jsx'
import PartnerSettlement from './PartnerSettlement.jsx'
import PartnerProducts from './PartnerProducts.jsx'
import PartnerProductForm from './PartnerProductForm.jsx'
import PartnerPassword from './PartnerPassword.jsx'

/** 브랜드 관리자 센터 공용 값: 로그인한 관리자, 고른 브랜드(빈 값 = 전체) */
const PartnerContext = createContext(null)
export const usePartner = () => useContext(PartnerContext)

const MENU = [
  ['/partner', '대시보드', true],
  ['/partner/products', '상품 관리'],
  ['/partner/products/new', '상품 등록'],
  ['/partner/orders', '주문 · 출고'],
  ['/partner/cancels', '취소 · 반품 · 교환'],
  ['/partner/reviews', '리뷰 관리'],
  ['/partner/questions', '상품 문의'],
  ['/partner/settlement', '정산'],
  ['/partner/password', '비밀번호 변경'],
]

/** 고객 화면과 따로 그리는 브랜드 관리자 센터 (/partner/...): 쇼핑몰 머리말·꼬리말 없이 왼쪽 메뉴 */
export default function PartnerApp() {
  const [user, setUser] = useState(undefined) // undefined = 확인 중, null = 로그인 전
  const [brand, setBrand] = useState('')
  const [demo, setDemo] = useState(false) // 연습용 버튼·안내를 보일지 (서버 설정)
  const location = useLocation()

  useEffect(() => {
    api('/partner/me').then((d) => { setDemo(d.demo === true); setUser(d.user ?? null) }).catch(() => setUser(null))
    const ended = () => { setUser(null); setBrand('') }
    window.addEventListener('partner-401', ended)
    return () => window.removeEventListener('partner-401', ended)
  }, [])

  useEffect(() => { document.title = '브랜드 관리자 센터 · H MALL' }, [location.pathname])

  if (user === undefined) return <div className="pt-app" />
  const ctx = { user, setUser, brand, setBrand, demo }

  if (location.pathname === '/partner/login') {
    return <PartnerContext.Provider value={ctx}><PartnerLogin /></PartnerContext.Provider>
  }
  if (!user) {
    return <Navigate to={'/partner/login?redirect=' + encodeURIComponent(location.pathname + location.search)} replace />
  }
  return (
    <PartnerContext.Provider value={ctx}>
      <PartnerLayout>
        <Routes>
          <Route index element={<PartnerDashboard />} />
          <Route path="orders" element={<PartnerOrders />} />
          <Route path="cancels" element={<PartnerCancels />} />
          <Route path="reviews" element={<PartnerReviews />} />
          <Route path="questions" element={<PartnerQuestions />} />
          <Route path="settlement" element={<PartnerSettlement />} />
          <Route path="claims" element={<PartnerClaims />} />
          <Route path="products" element={<PartnerProducts />} />
          <Route path="products/new" element={<PartnerProductForm key="new" />} />
          <Route path="products/:code" element={<PartnerProductForm />} />
          <Route path="password" element={<PartnerPassword />} />
          <Route path="*" element={<Navigate to="/partner" replace />} />
        </Routes>
      </PartnerLayout>
    </PartnerContext.Provider>
  )
}

function PartnerLayout({ children }) {
  const { user, setUser, brand, setBrand } = usePartner()
  const navigate = useNavigate()
  const location = useLocation()
  const logout = async () => {
    await api('/partner/logout', { method: 'POST' }).catch(() => {})
    setUser(null)
    navigate('/partner/login', { replace: true })
  }
  return (
    <div className="pt-app">
      <div className="p-top">
        <Link className="logo" to="/partner"><img src={logo} alt="H MALL" /><span>PARTNER</span></Link>
        <select className="p-brand" value={brand} onChange={(e) => setBrand(e.target.value)} aria-label="브랜드 고르기">
          <option value="">{user.brands.length > 1 ? '전체 브랜드' : '맡은 브랜드'}</option>
          {user.brands.map((b) => <option key={b.brandId} value={b.brandId}>{b.brandNameEn}</option>)}
        </select>
        <span className="p-who">{user.sellerName} · <b>{user.name}</b> ({user.roleType === 'MASTER' ? '대표 관리자' : '담당자'} · B:{user.brandUserId})</span>
        <a className="lnk" href="/" target="_blank" rel="noreferrer">쇼핑몰 보기</a>
        <button type="button" className="lnk p-out" onClick={logout}>로그아웃</button>
      </div>
      <div className="p-wrap">
        <nav className="p-nav">
          {MENU.filter(([to]) => user.roleType === 'MASTER' || to !== '/partner/settlement').map(([to, label, end]) => <NavLink key={to} to={to} end={end || to === '/partner/products'} className={({ isActive }) => (isActive || (to === '/partner/cancels' && location.pathname === '/partner/claims') ? 'on' : '')}>{label}</NavLink>)}
          <div className="p-nav-f">고객 정보를 열면 접속 기록이 남습니다(2년 보관)</div>
        </nav>
        <main className="p-main">{children}</main>
      </div>
    </div>
  )
}

/** 고른 브랜드를 붙인 조회 주소 */
export function useBrandQuery() {
  const { brand } = usePartner()
  return useCallback((path, params = {}) => {
    const q = new URLSearchParams()
    if (brand) q.set('brand', brand)
    Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') q.set(k, v) })
    const s = q.toString()
    return path + (s ? '?' + s : '')
  }, [brand])
}

/** 2026-12-22T15:30:00 → 12-22 15:30 */
export const dt = (s) => (s ? s.slice(5, 16).replace('T', ' ') : '')
