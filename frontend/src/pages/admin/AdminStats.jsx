import { won } from '../../api.js'
import { StatCard, diff } from '../../components/BlockChart.jsx'
import { DESK_ICON } from './adminMenu.jsx'
import { PaidOrders, TabChart } from '../../components/StatChart.jsx'

const TRAFFIC = [['visitors', '방문자', '명'], ['pageViews', '페이지뷰', '뷰'], ['joins', '가입자', '명', true]]

/** 운영자 대시보드 상자(Board): 오늘 숫자 카드 4장, 방문자/페이지뷰/가입자 그래프, 결제완료건수 그래프 (개수만, 최근 30일) */
export function statBoxes({ days, memberTotal }) {
  const now = days.at(-1)
  const yesterday = days.at(-2)
  return [
    ...TRAFFIC.map(([k, name, unit]) => ({
      id: 'today-' + k, title: '오늘 ' + name, w: 3, min: 2,
      el: <StatCard icon={DESK_ICON[k]} name={'오늘 ' + name} n={now[k]} unit={unit} values={days.slice(-7).map((d) => d[k])} foot={<>어제보다 <b>{diff(now[k] - yesterday[k])}{unit}</b></>} />,
    })),
    { id: 'members', title: '총 회원 수', w: 3, min: 2, el: <StatCard icon={DESK_ICON.members} name="총 회원 수" n={memberTotal} unit="명" foot={<>최근 30일 가입 <b>{won(days.reduce((a, d) => a + d.joins, 0))}명</b></>} /> },
    { id: 'traffic', title: '방문 그래프', w: 6, min: 4, el: <TabChart days={days} metrics={TRAFFIC} note="방문자는 하루에 한 번만 세고, 페이지뷰는 화면을 옮길 때마다 셉니다." /> },
    { id: 'paid', title: '결제완료건수', w: 6, min: 4, el: <PaidOrders days={days} /> },
  ]
}
