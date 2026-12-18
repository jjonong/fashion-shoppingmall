import { useApp } from '../AppContext.jsx'

export default function Footer() {
  const { credits } = useApp()
  return (
    <footer className="ft"><div className="wrap">
      {credits.length > 0 && (
        <p className="credit">사진: <a href="https://unsplash.com" target="_blank" rel="noopener noreferrer">Unsplash</a> — {credits.join(', ')} (Unsplash License)</p>
      )}
      <p>(주)패션몰 · 통신판매중개자로서 상품·거래 정보와 거래에 대한 책임은 각 판매자(입점사)에게 있습니다. · 포트폴리오용 가상 쇼핑몰</p>
    </div></footer>
  )
}
