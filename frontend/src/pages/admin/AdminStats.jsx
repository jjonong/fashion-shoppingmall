import { won } from '../../api.js'
import { StatCard, diff } from '../../components/BlockChart.jsx'
import { PaidOrders, TabChart } from '../../components/StatChart.jsx'

const TRAFFIC = [['visitors', '방문자', '명'], ['pageViews', '페이지뷰', '뷰'], ['joins', '가입자', '명', true]]

/** 운영자 대시보드: 오늘 숫자 카드 → 왼쪽 방문자/페이지뷰/가입자, 오른쪽 결제완료건수 그래프 (개수만, 최근 30일) */
export default function AdminStats({ stats: { days, memberTotal } }) {
  const now = days.at(-1)
  const yesterday = days.at(-2)
  return (
    <>
      <section className="ad-cards" aria-label="오늘 방문과 회원">
        {TRAFFIC.map(([k, name, unit]) => <StatCard key={k} name={'오늘 ' + name} n={now[k]} unit={unit} values={days.slice(-7).map((d) => d[k])} foot={<>어제보다 <b>{diff(now[k] - yesterday[k])}{unit}</b></>} />)}
        <StatCard name="총 회원 수" n={memberTotal} unit="명" foot={<>최근 30일 가입 <b>{won(days.reduce((a, d) => a + d.joins, 0))}명</b></>} />
      </section>
      <div className="st-pair">
        <TabChart days={days} metrics={TRAFFIC} note="방문자는 하루에 한 번만 세고, 페이지뷰는 화면을 옮길 때마다 셉니다." />
        <PaidOrders days={days} />
      </div>
    </>
  )
}
