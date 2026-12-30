import { Link } from 'react-router-dom'
import { won } from '../api.js'
import Info from './Info.jsx'
import Treemap, { sum } from './Treemap.jsx'

/** 카테고리별 판매 (대시보드 상자): 1단계 카테고리로 묶고 그 안에 2단계. cats = [{ groupName, name, quantity, amount }] 금액 큰 순 */
export default function SalesTreemap({ cats, more }) {
  const groups = [...new Set(cats.map((c) => c.groupName))].map((name) => ({ name, list: cats.filter((c) => c.groupName === name) })).sort((a, b) => sum(b.list) - sum(a.list))
  return (
    <section className="box tm">
      <h3>카테고리별 판매 <small>최근 30일 {won(sum(cats))}원</small><Info>칸이 넓을수록 많이 팔린 카테고리입니다. 금색 칸은 그 묶음에서 1위입니다. 할인 전 판매 금액이고 취소·반품해도 그대로입니다.</Info>{more && <Link className="lnk" to={more}>더보기</Link>}</h3>
      {cats.length ? <Treemap groups={groups} /> : <p className="sub">최근 30일 동안 팔린 상품이 없습니다.</p>}
    </section>
  )
}
