import { useApp } from '../AppContext.jsx'
import { useLocation } from 'react-router-dom'
import logoFooter from '../assets/logo-footer.svg'
import { subVisualOf } from './SubVisual.jsx'
import { MENU_CREDITS } from './menuPhotos.js'

export default function Footer() {
  const { credits: pageCredits } = useApp()
  // 서브비주얼·펼침 메뉴 사진 작가도 같은 줄에 (사진 위에는 표기하지 않음)
  const { pathname, search } = useLocation()
  const sv = subVisualOf(pathname, search)
  const credits = [...new Set([...(sv ? [sv.who] : []), ...pageCredits, ...MENU_CREDITS])]
  return (
    <footer className="ft"><div className="wrap">
      <img className="ft-logo" src={logoFooter} alt="H MALL" />
      {credits.length > 0 && (
        <p className="credit">사진: <a href="https://unsplash.com" target="_blank" rel="noopener noreferrer">Unsplash</a> — {credits.join(', ')} (Unsplash License)</p>
      )}
      {pathname === '/' && <p className="credit">영상: <a href="https://www.pexels.com/video/close-up-view-of-a-fabric-cloth-4870526/" target="_blank" rel="noopener noreferrer">Pexels</a> — Kaboompics (Pexels License)</p>}
      {/* 서비스 이름은 H MALL, 운영 회사는 기초 데이터의 플랫폼 운영사(주식회사 패션몰) */}
      <p>(주)패션몰 · 통신판매중개자로서 상품·거래 정보와 거래에 대한 책임은 각 판매자(입점사)에게 있습니다. · 포트폴리오용 가상 쇼핑몰</p>
    </div></footer>
  )
}
