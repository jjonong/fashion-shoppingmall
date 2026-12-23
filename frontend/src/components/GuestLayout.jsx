import { Link, useParams, useSearchParams } from 'react-router-dom'

/** 비회원 주문 화면 틀 (마이페이지 메뉴 없이). 주문 번호 + 비밀번호로 조회했거나 이 브라우저에서 주문한 주문만 열림 */
export default function GuestLayout({ children }) {
  const { orderNo } = useParams()
  const [params] = useSearchParams()
  const no = params.get('order')
  return (
    <div className="wrap guest-order">
      <p className="sub"><Link className="lnk" to="/login?tab=guest">비회원 주문 조회</Link> › {orderNo ? '주문 상세' : <Link className="lnk" to={'/guest/orders/' + no}>주문 상세 {no}</Link>}</p>
      {children}
    </div>
  )
}
