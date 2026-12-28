import { useEffect, useRef } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { won } from '../api.js'

// 마이페이지 틀: 왼쪽 메뉴(닉네임·등급·포인트·쿠폰 + 메뉴) + 오른쪽 본문. 항목마다 메뉴 1줄 (사용자 요청 2026-12-28)
const MENU = [
  ['쇼핑', [['/mypage/orders', '주문 내역'], ['/mypage/claims', '취소 · 반품 · 교환'], ['/mypage/reviews', '리뷰 쓰기'], ['/mypage/questions', '상품 문의']]],
  ['혜택 · 관심', [['/mypage/benefit', '찜'], ['/mypage/benefit?tab=restock', '재입고 알림'], ['/mypage/benefit?tab=coupon', '쿠폰'], ['/mypage/benefit?tab=point', '포인트'], ['/taste', '취향 추천']]],
  ['정보', [['/mypage/info', '회원 정보'], ['/mypage/info?tab=address', '배송지'], ['/mypage/info?tab=refund', '환불 계좌'], ['/mypage/info?tab=body', '체형 정보'],
    ['/mypage/info?tab=notice', '알림 설정'], ['/mypage/info?tab=social', '소셜 연동'], ['/mypage/info?tab=grade', '회원 등급']]],
]
const ITEMS = MENU.flatMap(([, items]) => items.map(([to]) => to))

/** 지금 화면의 메뉴: 주소 + tab이 같은 줄, 없으면(하위 화면·메뉴에 없는 탭) 주소만 같은 줄 */
function current(pathname, search) {
  const tab = new URLSearchParams(search).get('tab')
  const full = pathname + (tab ? '?tab=' + tab : '')
  return ITEMS.find((to) => to === full) ?? ITEMS.find((to) => !to.includes('?') && pathname.startsWith(to))
}

export default function MyLayout({ summary, children }) {
  const { pathname, search } = useLocation()
  const now = current(pathname, search)
  const menu = useRef(null)
  // 좁은 화면은 메뉴를 옆으로 미므로 지금 메뉴가 보이게
  useEffect(() => {
    const li = menu.current?.querySelector('li.on')
    if (li && menu.current.scrollWidth > menu.current.clientWidth) {
      menu.current.scrollLeft += li.getBoundingClientRect().left - menu.current.getBoundingClientRect().left - 24
    }
  }, [now])
  return (
    <div className="wrap my">
      <aside className="lnb my-lnb">
        {summary && (
          <>
            <div className="me"><b>{summary.nickname}님</b><span className="grade">{summary.gradeName}</span>{summary.gradeSlogan && <small>{summary.gradeSlogan}</small>}</div>
            <dl className="my-kv"><dt>포인트</dt><dd>{won(summary.pointBalance)}P</dd><dt>쿠폰</dt><dd>{summary.couponCount}장</dd></dl>
          </>
        )}
        <nav className="my-menu" ref={menu}>
          {MENU.map(([h, items]) => (
            <div key={h}>
              <h3>{h}</h3>
              <ul>{items.map(([to, label]) => <li key={to} className={to === now ? 'on' : undefined}><Link to={to} aria-current={to === now ? 'page' : undefined}>{label}</Link></li>)}</ul>
            </div>
          ))}
        </nav>
      </aside>
      <section className="my-main">{children}</section>
    </div>
  )
}
