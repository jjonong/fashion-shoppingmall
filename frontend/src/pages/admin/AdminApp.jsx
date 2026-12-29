import { Fragment, createContext, useContext, useEffect, useState } from 'react'
import { Link, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../../api.js'
import logo from '../../assets/logo.svg'
import '../../styles/admin.css'
import '../../styles/admin-theme.css'
import '../../styles/board.css'
import '../../styles/desk-motion.css'
import '../../styles/board-dense.css'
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
import AdminShippings from './AdminShippings.jsx'
import AdminGoods from './AdminGoods.jsx'
import AdminCategories from './AdminCategories.jsx'
import AdminStocks from './AdminStocks.jsx'
import AdminRestocks from './AdminRestocks.jsx'
import AdminWithdrawals from './AdminWithdrawals.jsx'
import AdminGrades from './AdminGrades.jsx'
import AdminPointHistory from './AdminPointHistory.jsx'
import AdminSales from './AdminSales.jsx'
import AdminVisits from './AdminVisits.jsx'
import AdminRanking from './AdminRanking.jsx'
import AdminKeywords from './AdminKeywords.jsx'
import AdminTerms from './AdminTerms.jsx'
import { currentMenu, menusFor } from './adminMenu.jsx'
import Info from '../../components/Info.jsx'

const AdminContext = createContext(null)
export const useAdmin = () => useContext(AdminContext)

/** 운영자 페이지 (/admin/...): 고객·브랜드 관리자와 따로 로그인 */
export default function AdminApp() {
  const [user, setUser] = useState(undefined) // undefined = 확인 중, null = 로그인 전
  const [info, setInfo] = useState({ passwordOld: false, idleMinutes: 30, demo: false })
  const location = useLocation()

  useEffect(() => {
    api('/admin/me').then((d) => { setInfo({ passwordOld: d.passwordOld, idleMinutes: d.idleMinutes, demo: d.demo === true, savedId: d.savedId, autoLoginDays: d.autoLoginDays, autoLogin: d.autoLogin === true }); setUser(d.user ?? null) }).catch(() => setUser(null))
    const ended = () => setUser(null)
    window.addEventListener('admin-401', ended)
    return () => window.removeEventListener('admin-401', ended)
  }, [])

  useEffect(() => { document.title = '운영자 페이지 · H MALL' }, [location.pathname])

  if (user === undefined) return <div className="pt-app ad-app" />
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
          <Route path="shippings" element={allow('ORDER_MANAGE', <AdminShippings />)} />
          <Route path="goods" element={allow('PRODUCT_INSPECT', <AdminGoods />)} />
          <Route path="categories" element={allow('PRODUCT_INSPECT', <AdminCategories />)} />
          <Route path="stocks" element={allow('PRODUCT_INSPECT', <AdminStocks />)} />
          <Route path="restocks" element={allow('PRODUCT_INSPECT', <AdminRestocks />)} />
          <Route path="withdrawals" element={allow('MEMBER_VIEW', <AdminWithdrawals />)} />
          <Route path="grades" element={allow('MEMBER_VIEW', <AdminGrades />)} />
          <Route path="point-history" element={allow('BENEFIT_MANAGE', <AdminPointHistory />)} />
          <Route path="stats/sales" element={allow('ORDER_MANAGE', <AdminSales />)} />
          <Route path="stats/visits" element={<AdminVisits />} />
          <Route path="stats/ranking" element={allow('ORDER_MANAGE', <AdminRanking />)} />
          <Route path="stats/keywords" element={<AdminKeywords />} />
          <Route path="terms" element={allow('ADMIN_MANAGE', <AdminTerms />)} />
          <Route path="password" element={<AdminPassword />} />
          <Route path="*" element={<Navigate to="/admin" replace />} />
        </Routes>
      </AdminLayout>
    </AdminContext.Provider>
  )
}

function AdminLayout({ children }) {
  const { user, setUser, info, setInfo } = useAdmin()
  const navigate = useNavigate()
  const location = useLocation()
  const menus = menusFor(user.permissions)
  const here = currentMenu(menus, location)
  const group = menus.find((g) => g.items.some(([to]) => to === here)) || menus[0]
  const label = group.items.find(([to]) => to === here)?.[1]
  const subs = group.items.map(([to, name]) => <Link key={to} to={to} className={to === here ? 'on' : undefined} aria-current={to === here ? 'page' : undefined}>{name}</Link>)
  const logout = async () => {
    await api('/admin/logout', { method: 'POST' }).catch(() => {})
    setInfo({ ...info, autoLogin: false })
    setUser(null)
    navigate('/admin/login', { replace: true })
  }
  return (
    <div className="pt-app ad-app">
      <div className="p-top">
        <Link className="logo" to="/admin"><img src={logo} alt="H MALL" /><span>ADMIN</span></Link>
        <span className="ad-crumb">{group.name}{label && label !== group.name && <> <i aria-hidden="true">›</i> <b>{label}</b></>}</span>
        <span className="p-who"><b>{user.name}</b> ({user.roleName} · A:{user.adminId}) <Info>{info.autoLogin ? '이 기기에서 자동 로그인 중입니다.' : `${info.idleMinutes}분 동안 쓰지 않으면 로그아웃됩니다.`}</Info></span>
        <a className="lnk" href="/" target="_blank" rel="noreferrer">쇼핑몰 보기</a>
        <button type="button" className="lnk p-out" onClick={logout}>로그아웃</button>
      </div>
      <div className="p-wrap">
        <nav className="ad-rail" aria-label="운영자 메뉴">
          {menus.map((g) => (
            <Fragment key={g.name}>
            <Link to={g.items[0][0]} className={[g === group && 'on', g.foot && 'foot'].filter(Boolean).join(' ') || undefined} aria-current={g === group ? 'true' : undefined}>{g.icon}<span>{g.name}</span></Link>
            {/* 넓은 화면은 고른 묶음 바로 아래에, 좁은 화면은 아래 줄(ad-sub)에 */}
            {g === group && g.items.length > 1 && <div className="ad-in-sub">{subs}</div>}
            </Fragment>
          ))}
        </nav>
        {group.items.length > 1 && (
          <nav className="ad-sub" aria-label={group.name}>
            {subs}
          </nav>
        )}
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
