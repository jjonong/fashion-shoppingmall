import { createContext, useContext, useEffect, useState } from 'react'
import { Link, Navigate, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../../api.js'
import logo from '../../assets/logo.svg'
import '../../styles/admin.css'
import AdminLogin from './AdminLogin.jsx'
import AdminDashboard from './AdminDashboard.jsx'
import AdminAssistant from './AdminAssistant.jsx'
import AdminProducts from './AdminProducts.jsx'
import AdminProduct from './AdminProduct.jsx'
import AdminMembers from './AdminMembers.jsx'
import AdminMember from './AdminMember.jsx'
import AdminOrders from './AdminOrders.jsx'
import AdminOrder from './AdminOrder.jsx'
import AdminCancels from './AdminCancels.jsx'
import AdminClaims from './AdminClaims.jsx'
import AdminSellers from './AdminSellers.jsx'
import AdminSeller from './AdminSeller.jsx'
import AdminSellerForm from './AdminSellerForm.jsx'
import AdminSettlements from './AdminSettlements.jsx'
import AdminSettlement from './AdminSettlement.jsx'
import AdminReviews from './AdminReviews.jsx'
import AdminQuestions from './AdminQuestions.jsx'
import AdminCoupons from './AdminCoupons.jsx'
import AdminCoupon from './AdminCoupon.jsx'
import AdminCouponForm from './AdminCouponForm.jsx'
import AdminPoints from './AdminPoints.jsx'
import AdminAccounts from './AdminAccounts.jsx'
import AdminRoles from './AdminRoles.jsx'
import AdminLogs from './AdminLogs.jsx'
import AdminPassword from './AdminPassword.jsx'

const AdminContext = createContext(null)
export const useAdmin = () => useContext(AdminContext)

/** [주소, 이름, 필요한 권한] 권한이 없으면 메뉴에도 없음 (서버가 요청마다 다시 확인) */
const MENU = [
  ['/admin', '대시보드', null],
  ['/admin/assistant', '운영 비서', null],
  ['/admin/products', '상품 검수', 'PRODUCT_INSPECT'],
  ['/admin/orders', '주문 관리', 'ORDER_MANAGE'],
  ['/admin/claims', '취소 · 반품 · 교환', 'ORDER_MANAGE'],
  ['/admin/members', '회원 관리', 'MEMBER_VIEW'],
  ['/admin/sellers', '입점사', 'SELLER_MANAGE'],
  ['/admin/settlements', '정산', 'SETTLEMENT_MANAGE'],
  ['/admin/reviews', '리뷰 관리', 'REVIEW_HIDE'],
  ['/admin/questions', '상품 문의 관리', 'REVIEW_HIDE'],
  ['/admin/coupons', '쿠폰 관리', 'BENEFIT_MANAGE'],
  ['/admin/points', '포인트 관리', 'BENEFIT_MANAGE'],
  ['/admin/accounts', '운영자 계정', 'ADMIN_MANAGE'],
  ['/admin/roles', '역할 · 권한', 'ADMIN_MANAGE'],
  ['/admin/logs', '접속 기록', 'ADMIN_MANAGE'],
  ['/admin/password', '비밀번호 변경', null],
]

/** 운영자 페이지 (/admin/...): 고객·브랜드 관리자와 따로 로그인 */
export default function AdminApp() {
  const [user, setUser] = useState(undefined) // undefined = 확인 중, null = 로그인 전
  const [info, setInfo] = useState({ passwordOld: false, idleMinutes: 30, demo: false })
  const location = useLocation()

  useEffect(() => {
    api('/admin/me').then((d) => { setInfo({ passwordOld: d.passwordOld, idleMinutes: d.idleMinutes, demo: d.demo === true }); setUser(d.user ?? null) }).catch(() => setUser(null))
    const ended = () => setUser(null)
    window.addEventListener('admin-401', ended)
    return () => window.removeEventListener('admin-401', ended)
  }, [])

  useEffect(() => { document.title = '운영자 페이지 · H MALL' }, [location.pathname])

  if (user === undefined) return <div className="pt-app" />
  const ctx = { user, setUser, info, setInfo }
  if (location.pathname === '/admin/login') {
    return <AdminContext.Provider value={ctx}><AdminLogin /></AdminContext.Provider>
  }
  if (!user) {
    return <Navigate to={'/admin/login?redirect=' + encodeURIComponent(location.pathname + location.search)} replace />
  }
  const allow = (permission, el) => (user.permissions.includes(permission) ? el : <Navigate to="/admin" replace />)
  return (
    <AdminContext.Provider value={ctx}>
      <AdminLayout>
        <Routes>
          <Route index element={<AdminDashboard />} />
          <Route path="assistant" element={<AdminAssistant />} />
          <Route path="products" element={allow('PRODUCT_INSPECT', <AdminProducts />)} />
          <Route path="products/:code" element={allow('PRODUCT_INSPECT', <AdminProduct />)} />
          <Route path="orders" element={allow('ORDER_MANAGE', <AdminOrders />)} />
          <Route path="orders/:orderNo" element={allow('ORDER_MANAGE', <AdminOrder />)} />
          <Route path="cancels" element={allow('ORDER_MANAGE', <AdminCancels />)} />
          <Route path="claims" element={allow('ORDER_MANAGE', <AdminClaims />)} />
          <Route path="members" element={allow('MEMBER_VIEW', <AdminMembers />)} />
          <Route path="members/:id" element={allow('MEMBER_VIEW', <AdminMember />)} />
          <Route path="sellers" element={allow('SELLER_MANAGE', <AdminSellers />)} />
          <Route path="sellers/new" element={allow('SELLER_MANAGE', <AdminSellerForm key="register" mode="register" />)} />
          <Route path="sellers/:id/edit" element={allow('SELLER_MANAGE', <AdminSellerForm key="seller" mode="seller" />)} />
          <Route path="sellers/:id/brands/new" element={allow('SELLER_MANAGE', <AdminSellerForm key="brandNew" mode="brandNew" />)} />
          <Route path="sellers/:id/brands/:brandId" element={allow('SELLER_MANAGE', <AdminSellerForm key="brand" mode="brand" />)} />
          <Route path="sellers/:id" element={allow('SELLER_MANAGE', <AdminSeller />)} />
          <Route path="settlements" element={allow('SETTLEMENT_MANAGE', <AdminSettlements />)} />
          <Route path="settlements/:sellerId/:ym" element={allow('SETTLEMENT_MANAGE', <AdminSettlement />)} />
          <Route path="reviews" element={allow('REVIEW_HIDE', <AdminReviews />)} />
          <Route path="questions" element={allow('REVIEW_HIDE', <AdminQuestions />)} />
          <Route path="coupons" element={allow('BENEFIT_MANAGE', <AdminCoupons />)} />
          <Route path="coupons/new" element={allow('BENEFIT_MANAGE', <AdminCouponForm key="new" />)} />
          <Route path="coupons/:code" element={allow('BENEFIT_MANAGE', <AdminCoupon />)} />
          <Route path="coupons/:code/edit" element={allow('BENEFIT_MANAGE', <AdminCouponForm key="edit" />)} />
          <Route path="points" element={allow('BENEFIT_MANAGE', <AdminPoints />)} />
          <Route path="accounts" element={allow('ADMIN_MANAGE', <AdminAccounts />)} />
          <Route path="roles" element={allow('ADMIN_MANAGE', <AdminRoles />)} />
          <Route path="logs" element={allow('ADMIN_MANAGE', <AdminLogs />)} />
          <Route path="password" element={<AdminPassword />} />
          <Route path="*" element={<Navigate to="/admin" replace />} />
        </Routes>
      </AdminLayout>
    </AdminContext.Provider>
  )
}

function AdminLayout({ children }) {
  const { user, setUser, info } = useAdmin()
  const navigate = useNavigate()
  const logout = async () => {
    await api('/admin/logout', { method: 'POST' }).catch(() => {})
    setUser(null)
    navigate('/admin/login', { replace: true })
  }
  return (
    <div className="pt-app ad-app">
      <div className="p-top">
        <Link className="logo" to="/admin"><img src={logo} alt="H MALL" /><span>ADMIN</span></Link>
        <span className="p-who"><b>{user.name}</b> ({user.roleName} · A:{user.adminId})</span>
        <a className="lnk" href="/" target="_blank" rel="noreferrer">쇼핑몰 보기</a>
        <button type="button" className="lnk p-out" onClick={logout}>로그아웃</button>
      </div>
      <div className="p-wrap">
        <nav className="p-nav">
          {MENU.filter(([, , p]) => !p || user.permissions.includes(p)).map(([to, label]) => (
            <NavLink key={to} to={to} end={to === '/admin'} className={({ isActive }) => (isActive ? 'on' : '')}>{label}</NavLink>
          ))}
          <div className="p-nav-f">{info.idleMinutes}분 동안 쓰지 않으면 로그아웃됩니다</div>
        </nav>
        <main className="p-main">
          {info.passwordOld && <div className="msg">비밀번호를 바꾼 지 90일이 지났습니다. <Link className="lnk" to="/admin/password">비밀번호 변경</Link></div>}
          {children}
        </main>
      </div>
    </div>
  )
}

/** 2026-12-23T15:30:00 → 2026-12-23 15:30 */
export const at = (s) => (s ? s.slice(0, 16).replace('T', ' ') : '-')

export function Pager({ page, pages, go }) {
  if (pages <= 1) return null
  const from = Math.max(1, Math.min(page - 4, pages - 9))
  return (
    <div className="pager">
      {Array.from({ length: Math.min(10, pages) }, (_, i) => from + i).map((n) => (
        <button key={n} type="button" className={n === page ? 'on' : ''} onClick={() => go(n)}>{n}</button>
      ))}
    </div>
  )
}
