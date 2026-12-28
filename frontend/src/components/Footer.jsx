import { Link } from 'react-router-dom'
import logoFooter from '../assets/logo-footer.svg'
import { MENUS } from './menus.js'

// 서비스 이름은 H MALL, 운영 회사는 기초 데이터의 플랫폼 운영사(docs/seed/02_brand.json의 입점사 fashionmall)와 같게.
// 대표 이름 말고는 존재할 수 없는 값: 없는 행정구역·우편번호, 검증번호가 틀린 사업자등록번호, 0으로 시작하는 국번, .example 메일
const COMPANY = [
  ['대표', '임혜원'],
  ['사업자등록번호', '120-88-99001'],
  ['통신판매업신고', '2026-서울한빛-00001'],
  ['주소', '00100 서울특별시 한빛구 에이치몰로 100 에이치몰타워 20층'],
]

const NAV = [
  ['SHOP', MENUS.map((m) => [m.label, m.to])],
  ['MY', [['주문 내역', '/mypage/orders'], ['취소·반품·교환', '/mypage/claims'], ['찜', '/mypage/benefit'], ['쿠폰·포인트', '/mypage/benefit?tab=coupon'], ['상품 문의', '/mypage/questions'], ['회원 정보', '/mypage/info']]],
  ['GUIDE', [['로그인', '/login'], ['회원가입', '/join'], ['비회원 주문 조회', '/login?tab=guest'], ['장바구니', '/cart']]],
]

/** 꼬리말: 로고 + 회사 정보, 메뉴, 고객센터. 사진 출처는 적지 않음 (사용자 요청 2026-12-28, Unsplash·Pexels 라이선스는 표기가 의무가 아님) */
export default function Footer() {
  return (
    <footer className="ft"><div className="wrap">
      <div className="ft-in">
        <div className="ft-co">
          <img className="ft-logo" src={logoFooter} alt="H MALL" />
          <b>주식회사 패션몰</b>
          <dl>{COMPANY.map(([k, v]) => <div key={k}><dt>{k}</dt><dd>{v}</dd></div>)}</dl>
        </div>
        <nav className="ft-nav" aria-label="꼬리말 메뉴">{NAV.map(([title, links]) => (
          <div key={title}><b>{title}</b><ul>{links.map(([label, to]) => <li key={to}><Link to={to}>{label}</Link></li>)}</ul></div>
        ))}</nav>
        <div className="ft-cs">
          <b>고객센터</b>
          <strong>02-0123-4567</strong>
          <span>help@hmall.example</span>
        </div>
      </div>
      <p className="ft-end">주식회사 패션몰은 통신판매중개자로서 상품·거래 정보와 거래에 대한 책임은 각 판매자(입점사)에게 있습니다.</p>
    </div></footer>
  )
}
