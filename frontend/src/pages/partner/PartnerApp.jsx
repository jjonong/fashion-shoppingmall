import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { Link, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../../api.js'
import logo from '../../assets/logo.svg'
import '../../styles/admin.css'
import '../../styles/admin-theme.css'
import '../../styles/board.css'
import '../../styles/desk-motion.css'
import { icon } from '../admin/adminMenu.jsx'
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
  ['/partner', '대시보드', icon('M4 11l8-7 8 7v9h-6v-6h-4v6H4z')],
  ['/partner/products', '상품 관리', icon('M4 9h16v11H4zM4 9l2-5h12l2 5M9 13h6')],
  ['/partner/products/new', '상품 등록', icon('M4 4h16v16H4zM12 8v8M8 12h8')],
  ['/partner/orders', '주문 · 출고', icon('M3 7h11v9H3zM14 10h4l3 3v3h-7M7 16.5a1.5 1.5 0 100 3 1.5 1.5 0 000-3zM17 16.5a1.5 1.5 0 100 3 1.5 1.5 0 000-3z')],
  ['/partner/cancels', '취소 · 반품 · 교환', icon('M8 5L4 9l4 4M4 9h11a5 5 0 010 10H8')],
  ['/partner/reviews', '리뷰 관리', icon('M12 4l2.4 5 5.6.7-4.1 3.8 1.1 5.5-5-2.8-5 2.8 1.1-5.5L4 9.700l5.600-.7z')],
  ['/partner/questions', '상품 문의', icon('M4 5h16v11H11l-4 4v-4H4zM8 9h8M8 12h5')],
  ['/partner/settlement', '정산', icon('M5 3h14v18l-3.500-2-3.500 2-3.500-2L5 21zM9 8h6M9 12h6')],
  ['/partner/password', '비밀번호 · 기기', icon('M6 11h12v9H6zM8.500 11V8a3.500 3.500 0 017 0v3M12 14.500v2')],
]

/** 고객 화면과 따로 그리는 브랜드 관리자 센터 (/partner/...): 쇼핑몰 머리말·꼬리말 없이 왼쪽 메뉴 */
export default function PartnerApp() {
  const [user, setUser] = useState(undefined) // undefined = 확인 중, null = 로그인 전
  const [brand, setBrand] = useState('')
  const [saved, setSaved] = useState({ id: null, days: 0 }) // 저장한 아이디, 자동 로그인 유지 일수
  const [demo, setDemo] = useState(false) // 연습용 버튼·안내를 보일지 (서버 설정)
  const location = useLocation()

  useEffect(() => {
    api('/partner/me').then((d) => { setDemo(d.demo === true); setSaved({ id: d.savedId, days: d.autoLoginDays }); setUser(d.user ?? null) }).catch(() => setUser(null))
    const ended = () => { setUser(null); setBrand('') }
    window.addEventListener('partner-401', ended)
    return () => window.removeEventListener('partner-401', ended)
  }, [])

  useEffect(() => { document.title = '브랜드 관리자 센터 · H MALL' }, [location.pathname])

  if (user === undefined) return <div className="pt-app ad-app" />
  const ctx = { user, setUser, brand, setBrand, demo, saved, setSaved }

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
  const menus = MENU.filter(([to]) => user.roleType === 'MASTER' || to !== '/partner/settlement')
  const path = location.pathname === '/partner/claims' ? '/partner/cancels' : location.pathname
  const here = menus.find(([to]) => to === path) || (path.startsWith('/partner/products/') ? menus[1] : menus[0])
  return (
    <div className="pt-app ad-app">
      <div className="p-top">
        <Link className="logo" to="/partner"><img src={logo} alt="H MALL" /><span>PARTNER</span></Link>
        <span className="ad-crumb"><b>{here[1]}</b></span>
        <select className="p-brand" value={brand} onChange={(e) => setBrand(e.target.value)} aria-label="브랜드 고르기">
          <option value="">{user.brands.length > 1 ? '전체 브랜드' : '맡은 브랜드'}</option>
          {user.brands.map((b) => <option key={b.brandId} value={b.brandId}>{b.brandNameEn}</option>)}
        </select>
        <span className="p-who">{user.sellerName} · <b>{user.name}</b> ({user.roleType === 'MASTER' ? '대표 관리자' : '담당자'} · B:{user.brandUserId})</span>
        <a className="lnk" href="/" target="_blank" rel="noreferrer">쇼핑몰 보기</a>
        <button type="button" className="lnk p-out" onClick={logout}>로그아웃</button>
      </div>
      <div className="p-wrap">
        <nav className="ad-rail" aria-label="브랜드 관리자 메뉴">
          {menus.map((m) => <Link key={m[0]} to={m[0]} className={m === here ? 'on' : undefined} aria-current={m === here ? 'page' : undefined}>{m[2]}<span>{m[1]}</span></Link>)}
          <div className="ad-rail-f">고객 정보를 열면 접속 기록이 남습니다(2년 보관)</div>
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
