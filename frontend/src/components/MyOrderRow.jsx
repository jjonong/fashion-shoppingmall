import { Link } from 'react-router-dom'
import { won } from '../api.js'
import { orderPaths } from '../orderPaths.js'

// 주문 상품 한 줄 (주문 내역·주문 상세 같이 씀): 사진·이름·옵션 / 상태 + 버튼 / 금액.
// pick({checked, onChange})을 주면 맨 앞에 취소할 상품을 고르는 체크박스 (취소할 수 없는 줄은 빈 칸)
// guest: 비회원 주문 (반품·교환만, 구매 확정은 자동으로만·리뷰는 회원만)
export default function MyOrderRow({ orderNo, i, onConfirm, busy, pick, guest }) {
  return (
    <div className="row">
      {pick && (
        <label className="cl-ck">
          {i.canCancel && <input type="checkbox" checked={pick.checked} onChange={pick.onChange} aria-label={i.productName + ' 취소할 상품으로 선택'} />}
        </label>
      )}
      <Link to={'/products/' + i.productCode} className="thumb"><div className="im"><img src={i.imageUrl} alt={i.productName} loading="lazy" /></div></Link>
      <div className="row-tx"><div className="c-brand">{i.brandNameEn}</div><Link to={'/products/' + i.productCode}>{i.productName}</Link>
        <div className="opt-tx">{i.option} · {i.quantity}개</div>
      </div>
      <div className="row-st">
        <b>{i.statusText}</b>
        {i.note && <><br /><small>{i.note}</small></>}
        {(guest ? i.canClaim : i.canConfirm || i.canClaim || i.canReview || i.hasReview) && (
          <div className="acts">
            {!guest && i.canConfirm && <button type="button" className="btn sm blk" disabled={busy} onClick={() => onConfirm(orderNo, i)}>구매 확정</button>}
            {i.canClaim && <Link className="btn sm" to={orderPaths(guest).claimNew(orderNo, i.itemNo)}>반품 · 교환 신청</Link>}
            {!guest && i.canReview && <Link className="btn sm blk" to={`/mypage/reviews/write?order=${orderNo}&item=${i.itemNo}`}>리뷰 쓰기</Link>}
            {!guest && i.hasReview && <Link className="btn sm" to={`/products/${i.productCode}#review`}>리뷰 보기</Link>}
          </div>
        )}
      </div>
      <div className="row-pr">{i.listAmount > i.amount && <s>{won(i.listAmount)}</s>}<b>{won(i.amount)}원</b></div>
    </div>
  )
}

/** 구매 확정 묻고 보내기 → 적립 안내 문장 (실패면 서버 문장을 던짐) */
export async function confirmPurchase(api, orderNo, i) {
  if (!window.confirm(`${i.productName}을(를) 구매 확정할까요?\n구매 확정 후에는 단순 변심으로 반품·교환할 수 없습니다.\n불량·파손·오배송은 배송 완료일로부터 90일 이내에 신청할 수 있습니다.`)) return null
  const r = await api(`/my/orders/${orderNo}/items/${i.itemNo}/confirm`, { method: 'POST', body: {} })
  return r.earnPoint > 0 ? `구매 확정했습니다. ${won(r.earnPoint)}P를 적립했습니다.` : '구매 확정했습니다.'
}
