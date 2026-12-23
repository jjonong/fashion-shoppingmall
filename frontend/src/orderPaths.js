// 주문 화면 주소: 회원은 마이페이지, 비회원은 /guest (같은 화면을 메뉴 없이)
export const orderPaths = (guest) => (guest ? {
  order: (no) => '/guest/orders/' + no,
  claims: (no) => '/guest/claims?order=' + no,
  claimNew: (no, item) => `/guest/claims/new?order=${no}&item=${item}`,
  cancelNew: (no, items) => `/guest/cancels/new?order=${no}` + (items ? '&items=' + items : ''),
} : {
  order: (no) => '/mypage/orders/' + no,
  claims: () => '/mypage/claims',
  claimNew: (no, item) => `/mypage/claims/new?order=${no}&item=${item}`,
  cancelNew: (no, items) => `/mypage/cancels/new?order=${no}` + (items ? '&items=' + items : ''),
})
