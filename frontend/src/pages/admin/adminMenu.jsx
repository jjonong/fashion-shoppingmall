/** 메뉴 그림: 24 × 24 선 */
export const icon = (d) => <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" strokeWidth="1.5" aria-hidden="true"><path d={d} /></svg>

/**
 * 왼쪽 메뉴: 묶음 → 화면. items = [주소, 이름, 필요한 권한]. 권한이 없으면 메뉴에도 없음 (서버가 요청마다 다시 확인).
 * 주소에 ?값이 있으면 그 값까지 같을 때 그 메뉴가 켜짐.
 */
const MENU = [
  { name: '홈', icon: icon('M4 11l8-7 8 7v9h-6v-6h-4v6H4z'), items: [['/admin', '대시보드', null]] },
  { name: '주문관리', icon: icon('M3 4h3l2.5 11h10L21 7H7M10 18.5a1 1 0 100 2 1 1 0 000-2zM17 18.5a1 1 0 100 2 1 1 0 000-2z'), items: [
    ['/admin/orders?status=PAYMENT_WAITING', '결제 대기', 'ORDER_MANAGE'],
    ['/admin/orders', '전체 주문', 'ORDER_MANAGE'],
    ['/admin/shippings', '배송 관리', 'ORDER_MANAGE'],
    ['/admin/cancels', '취소 관리', 'ORDER_MANAGE'],
    ['/admin/claims?type=RETURN', '반품 관리', 'ORDER_MANAGE'],
    ['/admin/claims?type=EXCHANGE', '교환 관리', 'ORDER_MANAGE'],
  ] },
  { name: '상품관리', icon: icon('M4 9h16v11H4zM4 9l2-5h12l2 5M9 13h6'), items: [
    ['/admin/goods', '상품 목록', 'PRODUCT_INSPECT'],
    ['/admin/products', '상품 검수', 'PRODUCT_INSPECT'],
    ['/admin/categories', '카테고리', 'PRODUCT_INSPECT'],
    ['/admin/stocks', '재고 현황', 'PRODUCT_INSPECT'],
    ['/admin/restocks', '재입고 알림', 'PRODUCT_INSPECT'],
  ] },
  { name: '입점사', icon: icon('M5 21V4h9v17M14 9h5v12M3 21h18M8 8h3M8 12h3M8 16h3'), items: [
    ['/admin/sellers', '입점사 조회', 'SELLER_MANAGE'],
    ['/admin/sellers/new', '신규 입점 등록', 'SELLER_MANAGE'],
    ['/admin/settlements', '정산', 'SETTLEMENT_MANAGE'],
  ] },
  { name: '문의·후기', icon: icon('M4 5h16v11H11l-4 4v-4H4zM8 9h8M8 12h5'), items: [
    ['/admin/questions', '상품 문의', 'REVIEW_HIDE'],
    ['/admin/reviews', '상품 후기', 'REVIEW_HIDE'],
  ] },
  { name: '할인혜택', icon: icon('M3 7h18v3.5a1.5 1.5 0 000 3V17H3v-3.5a1.5 1.5 0 000-3zM14 7v2M14 11v2M14 15v2'), items: [
    ['/admin/coupons', '할인 쿠폰', 'BENEFIT_MANAGE'],
    ['/admin/points', '포인트 지급·회수', 'BENEFIT_MANAGE'],
    ['/admin/point-history', '포인트 내역', 'BENEFIT_MANAGE'],
  ] },
  { name: '회원관리', icon: icon('M12 12a4 4 0 100-8 4 4 0 000 8zM4 21c0-4 3.5-6 8-6s8 2 8 6'), items: [
    ['/admin/members', '회원 조회', 'MEMBER_VIEW'],
    ['/admin/withdrawals', '탈퇴 회원', 'MEMBER_VIEW'],
    ['/admin/grades', '회원 등급', 'MEMBER_VIEW'],
  ] },
  { name: '통계', icon: icon('M5 20v-8h3v8M10.5 20V4h3v16M16 20V9h3v11M3 20h18'), items: [
    ['/admin/stats/sales', '매출 통계', 'ORDER_MANAGE'],
    ['/admin/stats/visits', '방문 통계', null],
    ['/admin/stats/ranking', '상품 순위', 'ORDER_MANAGE'],
    ['/admin/stats/keywords', '검색어', null],
  ] },
  { name: '설정', icon: icon('M4 8h8.5M17.5 8H20M15 5.5a2.5 2.5 0 100 5 2.5 2.5 0 000-5zM4 16h2.5M11.5 16H20M9 13.5a2.5 2.5 0 100 5 2.5 2.5 0 000-5z'), items: [
    ['/admin/accounts', '운영자 계정', 'ADMIN_MANAGE'],
    ['/admin/roles', '역할 · 권한', 'ADMIN_MANAGE'],
    ['/admin/logs', '접속 기록', 'ADMIN_MANAGE'],
    ['/admin/terms', '약관', 'ADMIN_MANAGE'],
    ['/admin/password', '비밀번호 · 기기', null],
  ] },
  { name: 'AI 비서', foot: true, icon: icon('M12 3l2 7 7 2-7 2-2 7-2-7-7-2 7-2zM19 3v4M17 5h4'), items: [['/admin/assistant', '운영 비서', null]] },
]

/** 이 운영자가 볼 수 있는 묶음만 */
export const menusFor = (permissions) => MENU.map((g) => ({ ...g, items: g.items.filter(([, , p]) => !p || permissions.includes(p)) })).filter((g) => g.items.length)

/** 지금 주소에 맞는 메뉴 주소: 값까지 같은 것 → 가장 긴 주소 */
export function currentMenu(menus, { pathname, search }) {
  const now = new URLSearchParams(search)
  let best = null
  let score = -1
  for (const [to] of menus.flatMap((g) => g.items)) {
    const [path, query] = to.split('?')
    if (pathname !== path && (path === '/admin' || !pathname.startsWith(path + '/'))) continue
    const same = !query || [...new URLSearchParams(query)].every(([k, v]) => now.get(k) === v)
    const n = path.length * 10 + (query ? (same ? 5 : 0) : 1)
    if (n > score) { best = to; score = n }
  }
  return best
}
