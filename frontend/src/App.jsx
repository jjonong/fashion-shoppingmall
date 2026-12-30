import { lazy, Suspense, useEffect } from 'react'
import { Navigate, Route, Routes, useLocation } from 'react-router-dom'
import Header from './components/Header.jsx'
import SubVisual, { subVisualOf } from './components/SubVisual.jsx'
import Footer from './components/Footer.jsx'
import ChatWidget from './components/ChatWidget.jsx'
import TopButton from './components/TopButton.jsx'
import StayMeter from './components/StayMeter.jsx'
import { api } from './api.js'
import { stopScroll } from './smoothScroll.js'
import Main from './pages/Main.jsx'
import ProductList from './pages/ProductList.jsx'
import ProductDetail from './pages/ProductDetail.jsx'
import Login from './pages/Login.jsx'
import JoinIdentity from './pages/JoinIdentity.jsx'
import JoinForm from './pages/JoinForm.jsx'
import Cart from './pages/Cart.jsx'
import OrderSheet from './pages/OrderSheet.jsx'
import OrderComplete from './pages/OrderComplete.jsx'
import { ClaimPayFail, ClaimPaySuccess, OrderFail, OrderSuccess } from './pages/OrderPayReturn.jsx'
import MyOrders from './pages/MyOrders.jsx'
import MyOrder from './pages/MyOrder.jsx'
import MyClaims from './pages/MyClaims.jsx'
import ClaimNew from './pages/ClaimNew.jsx'
import CancelNew from './pages/CancelNew.jsx'
import MyReviews from './pages/MyReviews.jsx'
import MyQuestions from './pages/MyQuestions.jsx'
import ReviewWrite from './pages/ReviewWrite.jsx'
import MyInfo from './pages/MyInfo.jsx'
import MyBenefit from './pages/MyBenefit.jsx'
import Search from './pages/Search.jsx'
import Taste from './pages/Taste.jsx'
import Brands from './pages/Brands.jsx'
import FindId from './pages/FindId.jsx'
import PasswordReset from './pages/PasswordReset.jsx'
import Dormant from './pages/Dormant.jsx'
import BrandHome from './pages/BrandHome.jsx'
import ComingSoon from './pages/ComingSoon.jsx'
import NotFound from './pages/NotFound.jsx'
// 고객이 받는 파일에 섞이지 않게 /admin에 들어올 때만 받음
const AdminApp = lazy(() => import('./pages/admin/AdminApp.jsx'))
const PartnerApp = lazy(() => import('./pages/partner/PartnerApp.jsx'))

/** 다른 화면으로 가면 맨 위로 (같은 화면에서 거르기만 바꿀 때는 그대로) */
function ScrollToTop() {
  const { pathname } = useLocation()
  // 바로 맨 위로: 부드러운 스크롤(style.css scroll-behavior·휠 움직임)이 남아 있으면 중간에 멈춰서
  useEffect(() => { stopScroll(); window.scrollTo({ top: 0, behavior: 'instant' }) }, [pathname])
  return null
}

let counted = null // 개발 모드(StrictMode)가 두 번 실행해도 한 번만

/** 방문 세기: 쇼핑몰 화면을 열거나 주소가 바뀔 때마다 한 번 (운영자 대시보드의 방문자·페이지뷰, 주소는 보내지 않음). 실패해도 화면은 그대로 */
function CountVisit() {
  const { pathname, search } = useLocation()
  const params = new URLSearchParams(search)
  params.delete('in') // 검색 화면이 받은 뒤 지우는 값
  const page = pathname + '?' + params
  useEffect(() => {
    if (counted === page) return
    counted = page
    api('/visits', { method: 'POST' }).catch(() => {})
  }, [page])
  return null
}

/** 목록형 화면(상품 목록·검색·브랜드 목록)의 서브비주얼, 헤더가 그 위에 투명하게 올라감 */
function TopVisual() {
  const { pathname, search } = useLocation()
  const photo = subVisualOf(pathname, search)
  return photo ? <SubVisual key={photo.id} photo={photo} /> : null
}

export default function App() {
  const { pathname } = useLocation()
  // 브랜드 관리자 센터는 쇼핑몰 머리말·꼬리말 없이 따로
  if (pathname === '/partner' || pathname.startsWith('/partner/')) {
    return (
      <>
        <ScrollToTop />
        <Routes><Route path="/partner/*" element={<Suspense fallback={null}><PartnerApp /></Suspense>} /></Routes>
      </>
    )
  }
  // 운영자 페이지도 따로
  if (pathname === '/admin' || pathname.startsWith('/admin/')) {
    return (
      <>
        <ScrollToTop />
        <Routes><Route path="/admin/*" element={<Suspense fallback={null}><AdminApp /></Suspense>} /></Routes>
      </>
    )
  }
  return (
    <>
      <ScrollToTop />
      <CountVisit />
      <StayMeter />
      <Header />
      <TopVisual />
      <main>
        <Routes>
          <Route path="/" element={<Main />} />
          <Route path="/products" element={<ProductList />} />
          <Route path="/products/:productCode" element={<ProductDetail />} />
          <Route path="/login" element={<Login />} />
          <Route path="/join" element={<JoinIdentity />} />
          <Route path="/join/form" element={<JoinForm />} />
          <Route path="/cart" element={<Cart />} />
          <Route path="/order/success" element={<OrderSuccess />} />
          <Route path="/order/fail" element={<OrderFail />} />
          <Route path="/order/complete/:orderNo" element={<OrderComplete />} />
          <Route path="/order/:sheetKey" element={<OrderSheet />} />
          <Route path="/mypage" element={<Navigate to="/mypage/orders" replace />} />
          <Route path="/mypage/orders" element={<MyOrders />} />
          <Route path="/mypage/orders/:orderNo" element={<MyOrder />} />
          <Route path="/mypage/claims" element={<MyClaims />} />
          <Route path="/mypage/claims/new" element={<ClaimNew />} />
          <Route path="/mypage/cancels/new" element={<CancelNew />} />
          <Route path="/mypage/reviews" element={<MyReviews />} />
          <Route path="/mypage/questions" element={<MyQuestions />} />
          <Route path="/mypage/reviews/write" element={<ReviewWrite />} />
          <Route path="/mypage/info" element={<MyInfo />} />
          <Route path="/mypage/benefit" element={<MyBenefit />} />
          <Route path="/taste" element={<Taste />} />
          <Route path="/search" element={<Search />} />
          <Route path="/brands" element={<Brands />} />
          <Route path="/find/id" element={<FindId />} />
          <Route path="/password/reset" element={<PasswordReset />} />
          <Route path="/dormant" element={<Dormant />} />
          <Route path="/guest/orders/:orderNo" element={<MyOrder guest />} />
          <Route path="/guest/claims" element={<MyClaims guest />} />
          <Route path="/guest/claims/new" element={<ClaimNew guest />} />
          <Route path="/guest/cancels/new" element={<CancelNew guest />} />
          <Route path="/brands/:brandId" element={<BrandHome />} />
          <Route path="/claim/success" element={<ClaimPaySuccess />} />
          <Route path="/claim/fail" element={<ClaimPayFail />} />
          {/* 아직 만들지 않은 화면: 안내 + 화면 시안 링크 */}
          {['/mypage/*'].map((p) => (
            <Route key={p} path={p} element={<ComingSoon />} />
          ))}
          <Route path="*" element={<NotFound />} />
        </Routes>
      </main>
      <Footer />
      <TopButton />
      <ChatWidget />
    </>
  )
}
