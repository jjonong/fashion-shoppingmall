import { Link, useLocation } from 'react-router-dom'
import { won } from '../api.js'

// 마이페이지 틀: 왼쪽 메뉴(닉네임·등급·포인트·쿠폰 + 메뉴) + 오른쪽 본문. 아직 없는 메뉴는 준비 중 화면으로
const MENU = [
  ['쇼핑', [['/mypage/orders', '주문 내역'], ['/mypage/claims', '취소 · 반품 · 교환'], ['/mypage/reviews', '리뷰 쓰기']]],
  ['혜택 · 관심', [['/mypage/benefit', '찜 · 재입고 알림 · 쿠폰 · 포인트']]],
  ['정보', [['/mypage/info', '회원 정보 · 배송지 · 알림']]],
]

export default function MyLayout({ summary, children }) {
  const { pathname } = useLocation()
  return (
    <div className="wrap my">
      <aside className="lnb my-lnb">
        {summary && (
          <>
            <div className="me"><b>{summary.nickname}님</b><span className="grade">{summary.gradeName}</span>{summary.gradeSlogan && <small>{summary.gradeSlogan}</small>}</div>
            <dl className="my-kv"><dt>포인트</dt><dd>{won(summary.pointBalance)}P</dd><dt>쿠폰</dt><dd>{summary.couponCount}장</dd></dl>
          </>
        )}
        <nav className="my-menu">
          {MENU.map(([h, items]) => (
            <div key={h}>
              <h3>{h}</h3>
              <ul>{items.map(([to, label]) => <li key={to} className={pathname.startsWith(to) ? 'on' : undefined}><Link to={to}>{label}</Link></li>)}</ul>
            </div>
          ))}
        </nav>
      </aside>
      <section className="my-main">{children}</section>
    </div>
  )
}
