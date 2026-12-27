// 메인 화면 사진. Unsplash(Unsplash License, 실제 브랜드 로고가 보이지 않는 사진), 작가는 꼬리말 사진 작가 목록에
// tone: 헤더 글자색 (light = 흰 글자: 어두운 사진)
export const HERO = { id: '1792588192943-38393006e391', who: 'Tristan Davison', tone: 'light' } // 걸을 때 치맛자락이 날리는 흑백 사진 (얼굴 없음)
export const CATEGORY = [
  { code: 'CLOTHING', label: '의류', en: 'CLOTHING', id: '1718837464856-4f4c6cc606c7', who: 'lhon karwan' },
  { code: 'SHOES', label: '신발', en: 'SHOES', id: '1743100619742-f64e39f209db', who: 'Thomas-Olivier Guimond' },
  { code: 'BAG', label: '가방', en: 'BAGS', id: '1789110854963-5a33f2aa2e43', who: 'engin akyurt' },
  { code: 'ACC', label: '잡화', en: 'ACCESSORIES', id: '1664815535218-30497990b10c', who: 'pure julia' },
]
// 단독 상품 구역: 해 질 녘 바위 해변을 걷는 검은 원피스 모델 (왼쪽 하늘이 비어 글을 올림, 사람은 가운데 오른쪽)
export const EXCLUSIVE = { id: '1528521269196-a364e0051f49', who: 'Jenna Anderson' }
export const MAIN_CREDITS = [HERO, ...CATEGORY, EXCLUSIVE].map((p) => p.who)

export const photoUrl = (p, w, h) => `https://images.unsplash.com/photo-${p.id}?w=${w}&h=${h}&fit=crop&q=75&auto=format`
