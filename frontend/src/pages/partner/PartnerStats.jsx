import { won } from '../../api.js'
import { StatCard, diff } from '../../components/BlockChart.jsx'
import { DESK_ICON } from '../admin/adminMenu.jsx'
import { PaidOrders, TabChart } from '../../components/StatChart.jsx'

const SALES = [['salesAmount', '판매 금액', '원'], ['quantity', '판매 수량', '개', true], ['likes', '찜', '명', true]]

/** 브랜드 관리자 대시보드 상자(Board): 고른 브랜드(전체 = 맡은 브랜드 모두)의 첫 상자(Hello) 안에 넣는 오늘 숫자 카드 4장 cards, 판매 그래프, 결제완료건수 그래프 (최근 30일) */
export function salesBoxes({ days, likeTotal }) {
  const now = days.at(-1)
  const yesterday = days.at(-2)
  const card = (k, icon, name, unit, to, more) => <StatCard key={k} to={to} icon={DESK_ICON[icon]} name={name} n={now[k]} unit={unit} foot={<>어제보다 <b>{diff(now[k] - yesterday[k])}{unit}</b>{more}</>} />
  const cards = [
    card('salesAmount', 'salesAmount', '오늘 판매 금액', '원'),
    card('paidOrders', 'ORDER', '오늘 주문', '건', '/partner/orders'),
    card('quantity', 'quantity', '오늘 판매 수량', '개'),
    card('likes', 'likes', '오늘 찜', '명', undefined, <> · 전체 <b>{won(likeTotal)}명</b></>),
  ]
  return {
    cards,
    main: { id: 'sales', title: '판매 그래프', w: 6, min: 4, el: <TabChart days={days} metrics={SALES} note="판매 금액은 쿠폰 할인과 포인트 사용 전 상품 금액으로 집계하며 배송비는 제외합니다. 결제일 기준 집계에는 이후 취소 및 반품이 반영되지 않습니다." /> },
    paid: { id: 'paid', title: '결제완료건수', w: 6, min: 4, el: <PaidOrders days={days} /> },
  }
}
