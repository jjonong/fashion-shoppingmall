/**
 * 표의 칸 너비를 내용이 아니라 미리 정한 비율로 (admin.css .tb:has(>colgroup)).
 * 내용에 맡기면 상태 탭이나 쪽을 바꿀 때마다 칸이 움직임 (사용자 요청 2026-12-30)
 * @param w 화면 폭 1280에서의 너비(px, 표 전체 1021) 목록. 0 = 남는 만큼, 'pic' = 상품 사진
 */
export default function Cols({ w }) {
  return <colgroup>{w.map((x, i) => <col key={i} style={x ? { width: x === 'pic' ? 80 : +(x / 10.21).toFixed(2) + '%' } : undefined} />)}</colgroup>
}
