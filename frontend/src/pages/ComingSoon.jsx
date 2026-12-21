import { Link, useLocation } from 'react-router-dom'
import { useTitle } from '../AppContext.jsx'

const MOCKUP = 'https://jjonong.github.io/fashion-shoppingmall/mockup/'
// 주소 앞부분 → [화면 이름, 화면 시안 파일] (앞에서부터 맞는 것)
const SCREENS = [
  ['/cart', '장바구니', 'cart.html'],
  ['/order', '주문서', 'order.html'],
  ['/search', '검색 결과', 'search.html'],
  ['/brands/', '브랜드관', 'brand.html'],
  ['/brands', '브랜드 목록', 'brands.html'],
  ['/mypage/claims/new', '반품 신청', 'claim.html'],
  ['/mypage/claims', '취소·반품·교환', 'mypage-orders.html'],
  ['/mypage/reviews', '리뷰 쓰기', 'review-write.html'],
  ['/mypage/benefit', '찜·쿠폰·포인트', 'mypage-benefit.html'],
  ['/mypage', '회원 정보', 'mypage-info.html'],
  ['/partner', '브랜드 관리자', 'partner-index.html'],
]

/** 아직 만들지 않은 화면: 안내 + 화면 시안 링크 */
export default function ComingSoon() {
  const { pathname } = useLocation()
  const [, name, file] = SCREENS.find(([prefix]) => pathname.startsWith(prefix)) ?? ['', '이 화면', 'index.html']
  useTitle(name)
  return (
    <div className="wrap coming">
      <h1>{name} 화면은 아직 구현 전이에요</h1>
      <p>지금은 회원가입 · 로그인 · 상품 목록 · 상품 상세 · 장바구니 · 주문 · 결제 · 주문 내역까지 만들었어요. 이 화면의 모양은 화면 시안에서 볼 수 있어요.</p>
      <div className="btns"><Link className="btn" to="/">메인으로</Link><a className="btn blk" href={MOCKUP + file} target="_blank" rel="noopener noreferrer">화면 시안 보기 ↗</a></div>
    </div>
  )
}
