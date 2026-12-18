import { Link } from 'react-router-dom'
import { useTitle } from '../AppContext.jsx'

export default function NotFound({ message = '찾는 화면이 없습니다.' }) {
  useTitle('찾을 수 없음')
  return (
    <div className="wrap coming">
      <h1>{message}</h1>
      <p>주소를 확인해 주세요.</p>
      <div className="btns"><Link className="btn" to="/">메인으로</Link><Link className="btn blk" to="/products">상품 보기</Link></div>
    </div>
  )
}
