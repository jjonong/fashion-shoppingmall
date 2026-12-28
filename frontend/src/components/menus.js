// 쇼핑 메뉴 (헤더와 꼬리말이 같이 씀). query = 펼친 카테고리에 이어 붙일 조건
export const MENUS = [
  { label: 'WOMEN', to: '/products?gender=WOMEN', query: 'gender=WOMEN' },
  { label: 'MEN', to: '/products?gender=MEN', query: 'gender=MEN' },
  { label: 'NEW', to: '/products', query: '' },
  { label: 'BEST', to: '/products?sort=popular', query: 'sort=popular' },
  { label: 'BRAND', to: '/brands', brand: true },
  { label: 'EXCLUSIVE', to: '/products?exclusive=Y', query: 'exclusive=Y' },
]
