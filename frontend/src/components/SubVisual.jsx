import { Fragment } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { useApp } from '../AppContext.jsx'

// 서브비주얼: 목록형 화면(상품 목록·검색·브랜드 목록) 맨 위 사진. 헤더가 이 위에 투명하게 올라감 (Figma 시안 「전체 상품 · FASHION MALL-sub」)
// tone: 사진 윗부분 밝기에 맞춘 헤더 글자색 (light = 흰 글자: 어두운 사진, dark = 검정 글자: 밝은 사진)
// 헤더 메뉴 뒤(사진 위쪽 80px)에 어두운·밝은 부분이 섞이지 않는 사진만 (섞이면 메뉴 글자가 묻힘), fpY = 세로로 잘라 쓸 중심(0 위 ~ 1 아래)
// ink: 왼쪽 가운데 글자(경로·메뉴 이름)의 색 (white = 어두운 사진, black = 밝은 사진)
// 사진은 Unsplash(Unsplash License, 무채색 위주, 실제 브랜드 로고가 보이지 않는 사진), 작가는 꼬리말 사진 작가 목록에 (사진 위에는 쓰지 않음)
const PHOTOS = {
  ALL: { id: '1567695753993-196ad109ae8b', who: 'Dong Xie', tone: 'light', ink: 'white' }, // 어두운 옷걸이 흑백 사진 (전체·NEW·카테고리)
  WOMEN: { id: '1611077675529-5b794e61db47', who: 'Dmitriy Frantsev', tone: 'dark', ink: 'black', fpY: 0.26 }, // 흑백, 흰 셔츠 (얼굴이 헤더에 가리지 않게 위쪽을 잘라 씀)
  MEN: { id: '1579731342642-7931d1f3ba4e', who: 'Andrew Wagner', tone: 'light', ink: 'white' }, // 어두운 벽 앞 네이비 수트 남성
  BEST: { id: '1765100935321-2c85dad6b6e6', who: 'Navid Abedi', tone: 'dark', ink: 'black', fpY: 0.6 }, // 흰 트렌치코트 (메인 사진과 같은 사진을 아래쪽으로 잘라 헤더 뒤가 밝게)
  EXCLUSIVE: { id: '1782364742355-da62665b2862', who: 'Anton Borzenkov', tone: 'light', ink: 'white' }, // 쇼윈도 마네킹
  SEARCH: { id: '1556630184-066f7ac4e15f', who: 'Vanessa Rauer', tone: 'dark', ink: 'black' }, // 흰 벽 옷걸이 봉
  BRANDS: { id: '1617229378071-daa5eeff0db7', who: 'Cat Han', tone: 'dark', ink: 'black' }, // 흰 선반 위 가방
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

// 화면이 따로 채우지 않으면 쓰는 글자
const TEXT = {
  '/search': { title: '검색', crumbs: [['검색', '/search']] },
  '/brands': { title: 'BRAND', crumbs: [['BRAND', '/brands']] },
}

export default function SubVisual({ photo }) {
  const { pathname, search } = useLocation()
  const { visual } = useApp()
  const text = TEXT[pathname] ?? visual
  const word = pathname === '/search' ? new URLSearchParams(search).get('q')?.trim() : ''
  const crumbs = word ? [...text.crumbs, [word, pathname + search]] : text?.crumbs // 검색은 검색어까지
  return (
    <div className={`sv sv-${photo.tone} sv-ink-${photo.ink}`}>
      <img src={src(photo, 1920, 480)} srcSet={`${src(photo, 1280, 480)} 1280w, ${src(photo, 1920, 480)} 1920w, ${src(photo, 2880, 720)} 2880w`}
        sizes="100vw" alt="" />
      {text && <div className="wrap sv-tx">
        <nav className="sv-crumb" aria-label="현재 위치"><Link to="/">HOME</Link>{crumbs.map(([label, to], i) => <Fragment key={to}><i aria-hidden="true">›</i>{i === crumbs.length - 1 ? <b aria-current="page">{label}</b> : <Link to={to}>{label}</Link>}</Fragment>)}</nav>
        <h1>{text.title}</h1>
      </div>}
    </div>
  )
}
