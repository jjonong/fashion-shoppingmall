import { Link } from 'react-router-dom'
import logo from '../assets/logo.svg'

/**
 * 두 관리자 페이지의 왼쪽 줄 (사용자 요청 2026-12-29: 위쪽 머리말 없이 콘텐츠가 화면 맨 위부터 오른쪽 끝까지 쓰게).
 * 위에서부터 로고 → 계정·로그아웃 → extra(브랜드 고르기) → 메뉴 → [기본 배치로] 자리(#desk-slot, Board가 채움). 좁은 화면은 위쪽에 가로로.
 * @param who 계정 이름 줄  @param sub 그 아래 작은 글  @param timer 자동 로그아웃까지 남은 시간 (운영자만)
 */
export default function DeskSide({ home, tag, extra, who, sub, timer, onLogout, children }) {
  return (
    <aside className="ad-side-bar">
      <Link className="logo" to={home}><img src={logo} alt="H MALL" /><span>{tag}</span></Link>
      <div className="ad-me">
        <p><b>{who}</b><span>{sub}</span></p>
        <div>
          <a className="lnk" href="/" target="_blank" rel="noreferrer">쇼핑몰 보기</a>
          <button type="button" className="lnk" onClick={onLogout}>로그아웃</button>
        </div>
        {timer}
      </div>
      {extra}
      {children}
      <div id="desk-slot" />
    </aside>
  )
}
