import { useApp } from '../AppContext.jsx'
import logoFooter from '../assets/logo-footer.svg'

export default function Footer() {
  const { credits } = useApp()
  return (
    <footer className="ft"><div className="wrap">
      <img className="ft-logo" src={logoFooter} alt="H MALL" />
      {credits.length > 0 && (
        <p className="credit">사진: <a href="https://unsplash.com" target="_blank" rel="noopener noreferrer">Unsplash</a> — {credits.join(', ')} (Unsplash License)</p>
      )}
      {/* 서비스 이름은 H MALL, 운영 회사는 기초 데이터의 플랫폼 운영사(주식회사 패션몰) */}
      <p>(주)패션몰 · 통신판매중개자로서 상품·거래 정보와 거래에 대한 책임은 각 판매자(입점사)에게 있습니다. · 포트폴리오용 가상 쇼핑몰</p>
    </div></footer>
  )
}
