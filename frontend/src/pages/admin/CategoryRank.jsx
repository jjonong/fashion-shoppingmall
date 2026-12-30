import { useState } from 'react'
import { won } from '../../api.js'
import Info from '../../components/Info.jsx'
import Treemap, { sum } from '../../components/Treemap.jsx'
import { Table } from './AdminUi.jsx'

/** 바로 앞 기간과 견준 증감. 앞 기간에 판 적이 없으면 null */
function change(r) {
  if (!r.prevAmount) return null
  const p = Math.round((r.amount / r.prevAmount - 1) * 100)
  return p === 0 ? '변동 없음' : p >= 1000 ? `▲ ${won(Math.round(r.amount / r.prevAmount))}배` : `${p > 0 ? '▲' : '▼'} ${Math.abs(p)}%`
}

/** 상품 순위 > 카테고리별 판매: 전체(1단계로 묶은 2단계) → 묶음을 고르면 그 안(2단계로 묶은 3단계). 표는 트리맵에 보이는 칸과 같은 단계. cats = AdminStatView.Cat 금액 큰 순 */
export default function CategoryRank({ cats, days, byAmount }) {
  const [pick, setPick] = useState('')
  const mids = cats.filter((c) => c.leafName === null)
  const roots = [...new Set(mids.map((c) => c.groupName))].map((name) => ({ name, amount: sum(mids.filter((c) => c.groupName === name)) })).sort((a, b) => b.amount - a.amount)
  const root = roots.some((r) => r.name === pick) ? pick : '' // 기간을 바꿔 그 묶음이 없어지면 전체로
  const leaves = (c) => cats.filter((l) => l.leafName !== null && l.groupName === c.groupName && l.name === c.name)
  const cell = (r, name, sub) => ({ name, quantity: r.quantity, amount: r.amount, note: change(r), sub })
  const groups = root
    ? mids.filter((m) => m.groupName === root).map((m) => ({ name: m.name, list: leaves(m).map((l) => cell(l, l.leafName)) }))
    : roots.map(({ name }) => ({ name, list: mids.filter((m) => m.groupName === name).map((m) => cell(m, m.name, leaves(m).slice(0, 4).map((l) => l.leafName).join(' · '))) }))
  const rows = root ? cats.filter((c) => c.leafName !== null && c.groupName === root) : [...mids]
  if (!byAmount) rows.sort((a, b) => b.quantity - a.quantity || b.amount - a.amount)
  const total = sum(rows)
  if (!cats.length) return <Table cols={[60, 0, 110, 110, 140]} head={['순위', '카테고리', '주문', '판매 수량', '판매 금액']} rows={[]} empty="이 기간에 팔린 상품이 없습니다." />
  return (
    <>
      <section className="box tm tm-big">
        <h3>{root || '전체'} <small>최근 {days}일 {won(total)}원</small><Info>칸이 넓을수록 판매 금액이 크고, 금색 칸은 그 묶음에서 1위입니다. 비율은 지금 보고 있는 묶음 안에서의 비율이고, ▲▼는 바로 앞 {days}일의 판매 금액과 견준 것입니다.</Info>
          <span className="chips" role="group" aria-label="묶음 선택">{['', ...roots.map((r) => r.name)].map((name) => <button key={name} type="button" className={'chip' + (root === name ? ' on' : '')} aria-pressed={root === name} onClick={() => setPick(name)}>{name || '전체'}</button>)}</span>
        </h3>
        <Treemap key={root + days} groups={groups} onPick={root ? undefined : setPick} />
      </section>
      <Table cols={[60, 80, 0, 110, 110, 140, 90, 130]} head={['순위', '묶음', '카테고리', '주문', '판매 수량', '판매 금액', '비율', `이전 ${days}일보다`]} rows={rows} empty="">
        {rows.map((r, i) => (
          <tr key={r.groupName + r.name + r.leafName}><td>{i + 1}</td><td>{root ? r.name : r.groupName}</td><td><b>{r.leafName ?? r.name}</b></td><td>{won(r.orders)}건</td><td>{won(r.quantity)}개</td><td>{won(r.amount)}원</td><td>{((r.amount / total) * 100).toFixed(1)}%</td><td>{change(r) || '-'}</td></tr>
        ))}
      </Table>
    </>
  )
}
