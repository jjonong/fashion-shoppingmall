import { won } from '../../api.js'
import Info from '../../components/Info.jsx'
import { StatCard, diff } from '../../components/BlockChart.jsx'
import { DESK_ICON } from './adminMenu.jsx'
import { PaidOrders, TabChart } from '../../components/StatChart.jsx'

const TRAFFIC = [['visitors', '방문자', '명'], ['pageViews', '페이지뷰', '뷰'], ['joins', '가입자', '명', true]]

/** 운영자 대시보드 상자(Board): 첫 상자(Hello) 안에 넣는 오늘 숫자 카드 4장 cards(매출을 볼 수 있으면 매출 → 주문 → 방문자 → 구매 전환율, 아니면 방문·회원 숫자), 방문자/페이지뷰/가입자 그래프, 결제완료건수 그래프 (개수만, 최근 30일) */
export function statBoxes({ days, memberTotal, sales }) {
  const now = days.at(-1)
  const yesterday = days.at(-2)
  const card = (k, name, values, unit, to) => <StatCard key={k} to={to} icon={DESK_ICON[k]} name={name} n={values.at(-1)} unit={unit} foot={<>어제보다 <b>{diff(values.at(-1) - values.at(-2))}{unit}</b></>} />
  // 구매 전환율은 0.1% 단위의 정수로 셈 (62 = 6.2%)
  const rates = days.map((d) => (d.visitors ? Math.round((d.paidOrders / d.visitors) * 1000) : 0))
  const tenth = (v) => (v / 10).toFixed(1)
  const gap = rates.at(-1) - rates.at(-2)
  const cards = sales ? [
    card('salesAmount', '오늘 매출', sales, '원', '/admin/stats/sales'),
    card('ORDER', '오늘 주문', days.map((d) => d.paidOrders), '건', '/admin/orders'),
    card('visitors', '오늘 방문자', days.map((d) => d.visitors), '명', '/admin/stats/visits'),
    <StatCard key="rate" icon={DESK_ICON.rate} name={<>구매 전환율 <Info>오늘 주문 수를 오늘 방문자 수로 나눈 값입니다.</Info></>} n={rates.at(-1)} show={tenth} unit="%" foot={<>어제보다 <b>{gap > 0 ? '+' : gap < 0 ? '−' : ''}{tenth(Math.abs(gap))}%p</b></>} />,
  ] : [
    ...TRAFFIC.map(([k, name, unit]) => card(k, '오늘 ' + name, days.map((d) => d[k]), unit)),
    <StatCard key="all" icon={DESK_ICON.members} name="총 회원 수" n={memberTotal} unit="명" foot={<>최근 30일 가입 <b>{won(days.reduce((a, d) => a + d.joins, 0))}명</b></>} />,
  ]
  return {
    cards,
    main: { id: 'traffic', title: '방문 그래프', w: 6, min: 4, el: <TabChart days={days} metrics={TRAFFIC} note="방문자 수는 하루에 한 번만 집계하며, 페이지뷰는 페이지를 이동할 때마다 집계합니다." /> },
    paid: { id: 'paid', title: '결제완료건수', w: 6, min: 4, el: <PaidOrders days={days} /> },
  }
}
