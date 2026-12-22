// 서브비주얼: 목록형 화면(상품 목록·검색·브랜드 목록) 맨 위 사진. 헤더가 이 위에 투명하게 올라감 (Figma 시안 「전체 상품 · FASHION MALL-sub」)
// tone: 사진 윗부분 밝기에 맞춘 헤더 글자색 (light = 흰 글자: 어두운 사진, dark = 검정 글자: 밝은 사진)
// 헤더 메뉴 뒤(사진 위쪽 80px)에 어두운·밝은 부분이 섞이지 않는 사진만 (섞이면 메뉴 글자가 묻힘), fpY = 세로로 잘라 쓸 중심(0 위 ~ 1 아래)
// 사진은 Unsplash(Unsplash License, 무채색 위주, 실제 브랜드 로고가 보이지 않는 사진), 오른쪽 아래에 작가 표기
const PHOTOS = {
  ALL: { id: '1529720317453-c8da503f2051', who: 'No Revisions', tone: 'dark' }, // 옷걸이에 걸린 검정 옷 (전체·NEW·카테고리)
  WOMEN: { id: '1611077675529-5b794e61db47', who: 'Dmitriy Frantsev', tone: 'dark', fpY: 0.15 }, // 흑백, 흰 셔츠 (얼굴이 헤더에 가리지 않게 위쪽을 잘라 씀)
  MEN: { id: '1645561305502-63a9ba09ab09', who: 'mojtaba mosayebzadeh', tone: 'light' }, // 회색 코트
  BEST: { id: '1765100935321-2c85dad6b6e6', who: 'Navid Abedi', tone: 'dark', fpY: 0.6 }, // 흰 트렌치코트 (메인 사진과 같은 사진을 아래쪽으로 잘라 헤더 뒤가 밝게)
  EXCLUSIVE: { id: '1782364742355-da62665b2862', who: 'Anton Borzenkov', tone: 'light' }, // 쇼윈도 마네킹
  SEARCH: { id: '1556630184-066f7ac4e15f', who: 'Vanessa Rauer', tone: 'dark' }, // 흰 벽 옷걸이 봉
  BRANDS: { id: '1617229378071-daa5eeff0db7', who: 'Cat Han', tone: 'dark' }, // 흰 선반 위 가방
}

/** 이 주소에 서브비주얼이 있으면 사진 정보, 없으면 null (상품 상세·주문·마이페이지·브랜드관 등은 흰 헤더 그대로) */
export function subVisualOf(pathname, search) {
  const p = new URLSearchParams(search)
  if (pathname === '/search') return PHOTOS.SEARCH
  if (pathname === '/brands') return PHOTOS.BRANDS
  if (pathname !== '/products') return null
  if (p.get('exclusive') === 'Y') return PHOTOS.EXCLUSIVE
  if (p.get('gender') === 'WOMEN') return PHOTOS.WOMEN
  if (p.get('gender') === 'MEN') return PHOTOS.MEN
  if (p.get('sort') === 'popular') return PHOTOS.BEST
  return PHOTOS.ALL
}

const src = (photo, w, h) => `https://images.unsplash.com/photo-${photo.id}?w=${w}&h=${h}&fit=crop&q=75&auto=format` + (photo.fpY ? `&crop=focalpoint&fp-x=0.5&fp-y=${photo.fpY}` : '')

export default function SubVisual({ photo }) {
  return (
    <div className={'sv sv-' + photo.tone}>
      <img src={src(photo, 1920, 680)} srcSet={`${src(photo, 1280, 453)} 1280w, ${src(photo, 1920, 680)} 1920w, ${src(photo, 2880, 1020)} 2880w`}
        sizes="100vw" alt="" />
      <small className="sv-credit">Photo: {photo.who} · <a href="https://unsplash.com/?utm_source=hmall&utm_medium=referral" target="_blank" rel="noreferrer">Unsplash</a></small>
    </div>
  )
}
