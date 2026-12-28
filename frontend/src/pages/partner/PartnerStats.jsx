import { PaidOrders, TabChart, TodayRow } from '../../components/StatChart.jsx'

const SALES = [['salesAmount', '판매 금액', '원'], ['quantity', '판매 수량', '개', true], ['likes', '찜', '명', true]]

/** 브랜드 관리자 대시보드 그래프: 고른 브랜드(전체 = 맡은 브랜드 모두). 왼쪽 판매 금액/판매 수량/찜 선, 오른쪽 결제완료건수 막대, 아래 오늘 숫자 (최근 30일) */
export default function PartnerStats({ stats: { days, likeTotal } }) {
  const now = days.at(-1)
  return (
    <>
      <div className="st-pair">
        <TabChart days={days} metrics={SALES} note="판매 금액은 쿠폰·포인트를 빼기 전 상품 금액이고, 나중에 취소·반품해도 결제한 날 숫자는 그대로입니다. 배송비는 넣지 않습니다." />
        <PaidOrders days={days} />
      </div>
      <TodayRow label="오늘 판매와 찜" items={[...SALES.map(([k, name, unit]) => ['오늘 ' + name, now[k], unit]), ['상품 찜 전체', likeTotal, '명']]} />
    </>
  )
}
