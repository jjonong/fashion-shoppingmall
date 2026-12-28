import { PaidOrders, TabChart, TodayRow } from '../../components/StatChart.jsx'

const TRAFFIC = [['visitors', '방문자', '명'], ['pageViews', '페이지뷰', '뷰'], ['joins', '가입자', '명', true]]

/** 운영자 대시보드 맨 위 그래프: 왼쪽 방문자/페이지뷰/가입자 선, 오른쪽 결제완료건수 막대, 아래 오늘 숫자 (개수만, 최근 30일) */
export default function AdminStats({ stats: { days, memberTotal } }) {
  const now = days.at(-1)
  return (
    <>
      <div className="st-pair">
        <TabChart days={days} metrics={TRAFFIC} note="방문자는 하루에 한 번만 세고, 페이지뷰는 화면을 옮길 때마다 셉니다." />
        <PaidOrders days={days} />
      </div>
      <TodayRow label="오늘 방문과 회원" items={[...TRAFFIC.map(([k, name, unit]) => ['오늘 ' + name, now[k], unit]), ['총 회원 수', memberTotal, '명']]} />
    </>
  )
}
