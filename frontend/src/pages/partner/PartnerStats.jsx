import { won } from '../../api.js'
import { StatCard, diff } from '../../components/BlockChart.jsx'
import { PaidOrders, TabChart } from '../../components/StatChart.jsx'

const SALES = [['salesAmount', '판매 금액', '원'], ['quantity', '판매 수량', '개', true], ['likes', '찜', '명', true]]

/** 브랜드 관리자 대시보드 그래프: 고른 브랜드(전체 = 맡은 브랜드 모두). 오늘 숫자 카드 → 왼쪽 판매 금액/판매 수량/찜, 오른쪽 결제완료건수 (최근 30일) */
export default function PartnerStats({ stats: { days, likeTotal } }) {
  const now = days.at(-1)
  const yesterday = days.at(-2)
  return (
    <>
      <section className="ad-cards" aria-label="오늘 판매와 찜">
        {SALES.map(([k, name, unit]) => <StatCard key={k} name={'오늘 ' + name} n={now[k]} unit={unit} values={days.slice(-7).map((d) => d[k])} foot={<>어제보다 <b>{diff(now[k] - yesterday[k])}{unit}</b></>} />)}
        <StatCard name="상품 찜 전체" n={likeTotal} unit="명" foot={<>최근 30일 새 찜 <b>{won(days.reduce((a, d) => a + d.likes, 0))}명</b></>} />
      </section>
      <div className="st-pair">
        <TabChart days={days} metrics={SALES} note="판매 금액은 쿠폰·포인트를 빼기 전 상품 금액이고, 나중에 취소·반품해도 결제한 날 숫자는 그대로입니다. 배송비는 넣지 않습니다." />
        <PaidOrders days={days} />
      </div>
    </>
  )
}
