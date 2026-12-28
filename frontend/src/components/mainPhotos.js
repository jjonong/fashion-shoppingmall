// 메인 화면 사진. Unsplash(Unsplash License, 실제 브랜드 로고가 보이지 않는 사진), 작가는 꼬리말 사진 작가 목록에
// tone: 헤더 글자색 (light = 흰 글자: 어두운 사진)
export const HERO = { id: '1792588192943-38393006e391', who: 'Tristan Davison', tone: 'light' } // 걸을 때 치맛자락이 날리는 흑백 사진 (얼굴 없음)
export const CATEGORY = [
  { code: 'CLOTHING', label: '의류', en: 'CLOTHING', id: '1718837464856-4f4c6cc606c7', who: 'lhon karwan' },
  { code: 'SHOES', label: '신발', en: 'SHOES', id: '1743100619742-f64e39f209db', who: 'Thomas-Olivier Guimond' },
  { code: 'BAG', label: '가방', en: 'BAGS', id: '1789110854963-5a33f2aa2e43', who: 'engin akyurt' },
  { code: 'ACC', label: '잡화', en: 'ACCESSORIES', id: '1664815535218-30497990b10c', who: 'pure julia' },
]
// 단독 상품 구역: 짙은 벽 앞의 네이비 수트 (어둡고 얼굴이 안 보이는 사진, 사용자 요청 2026-12-28).
// rect: 원본(5760×3840)에서 잘라 쓸 범위 x,y,폭,높이. 위쪽 입·턱을 잘라 냄
export const EXCLUSIVE = { id: '1579731342642-7931d1f3ba4e', rect: '500,620,4700,3220', who: 'Andrew Wagner' }
export const MAIN_CREDITS = [HERO, ...CATEGORY, EXCLUSIVE].map((p) => p.who)

export const photoUrl = (p, w, h) => `https://images.unsplash.com/photo-${p.id}?w=${w}&h=${h}&fit=crop&q=75&auto=format`
