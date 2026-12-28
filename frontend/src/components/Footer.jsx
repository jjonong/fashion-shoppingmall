import logoFooter from '../assets/logo-footer.svg'

// 서비스 이름은 H MALL, 운영 회사는 기초 데이터의 플랫폼 운영사(docs/seed/02_brand.json의 입점사 fashionmall)와 같게
const COMPANY = [
  ['대표', '정우진'],
  ['사업자등록번호', '120-88-99001'],
  ['통신판매업신고', '2023-서울강남-04567'],
  ['주소', '06164 서울특별시 강남구 테헤란로 521 20층'],
]

/** 꼬리말: 로고 + 회사 정보, 오른쪽에 고객센터. 사진 출처는 적지 않음 (사용자 요청 2026-12-28, Unsplash·Pexels 라이선스는 표기가 의무가 아님) */
export default function Footer() {
  return (
    <footer className="ft"><div className="wrap">
      <div className="ft-in">
        <div className="ft-co">
          <img className="ft-logo" src={logoFooter} alt="H MALL" />
          <b>주식회사 패션몰</b>
          <dl>{COMPANY.map(([k, v]) => <div key={k}><dt>{k}</dt><dd>{v}</dd></div>)}</dl>
        </div>
        <div className="ft-cs">
          <b>고객센터</b>
          <strong>1588-0000</strong>
          <span>partner@fashionmall.example.com</span>
        </div>
      </div>
      <div className="ft-end">
        <p>주식회사 패션몰은 통신판매중개자로서 상품·거래 정보와 거래에 대한 책임은 각 판매자(입점사)에게 있습니다.</p>
        <p>포트폴리오용 가상 쇼핑몰로, 위 회사 정보는 실제가 아닙니다.</p>
      </div>
    </div></footer>
  )
}
