import { Link } from 'react-router-dom'
import { won } from '../api.js'
import Info from './Info.jsx'
import Treemap, { sum } from './Treemap.jsx'

/** 카테고리별 판매 (대시보드 상자): 1단계 카테고리로 묶고 그 안에 2단계. cats = [{ groupName, name, quantity, amount }] 금액 큰 순 */
export default function SalesTreemap({ cats, more }) {
  const groups = [...new Set(cats.map((c) => c.groupName))].map((name) => ({ name, list: cats.filter((c) => c.groupName === name) })).sort((a, b) => sum(b.list) - sum(a.list))
  return (
    <section className="box tm">
      <h3>카테고리별 판매 <small>최근 30일 {won(sum(cats))}원</small><Info>영역의 크기는 카테고리별 판매 금액에 비례합니다. 각 그룹에서 판매 금액이 가장 높은 항목은 금색으로 표시합니다. 할인 전 금액 기준이며 취소 및 반품은 반영하지 않습니다.</Info>{more && <Link className="lnk" to={more}>더보기</Link>}</h3>
      {cats.length ? <Treemap groups={groups} /> : <p className="sub">최근 30일 동안 팔린 상품이 없습니다.</p>}
    </section>
  )
}
