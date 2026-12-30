import { won } from '../api.js'
import { Table, Thumb } from '../pages/admin/AdminUi.jsx'

export const STAY_SORT = [{ code: '', name: '평균 머문 시간 순' }, { code: 'VIEWS', name: '조회 순' }]

/** 83 → "1분 23초" */
export const stayText = (s) => (s >= 3600 ? `${won(Math.floor(s / 3600))}시간 ${Math.floor((s % 3600) / 60)}분` : s >= 60 ? `${Math.floor(s / 60)}분 ${s % 60}초` : `${s}초`)

/** 상품별 머문 시간 표 (운영자 상품 순위와 브랜드 관리자 센터 상품 관심도가 같이 씀). link(코드, 이름) = 상품 이름 칸 */
export default function StayProducts({ data, link }) {
  const miss = data.group === 'MISS'
  const head = ['순위', '', '상품', '평균 머문 시간', '조회', '주문', '판매가', ...(miss ? ['살펴볼 점'] : ['판매 수량'])]
  return (
    <Table cols={[60, 'pic', 0, 130, 90, 90, 120, miss ? 200 : 110]} head={head} rows={data.items}
      empty={miss ? '이 기간에는 해당하는 상품이 없습니다.' : `이 기간에 ${data.minViews}회 이상 조회된 상품이 없습니다.`}>
      {data.items.map(({ row: r, avgSeconds, imageUrl, checks }, i) => (
        <tr key={r.productCode}>
          <td>{i + 1}</td><td><Thumb src={imageUrl} /></td>
          <td className="ad-l">{link(r.productCode, r.productName)}<br /><small>{r.brandNameEn} · {r.productCode}</small></td>
          <td><b>{stayText(avgSeconds)}</b></td><td>{won(r.views)}</td><td>{won(r.orders)}건</td><td>{won(r.salePrice)}</td>
          <td>{miss ? (checks.length ? checks.join(' · ') : '–') : won(r.quantity)}</td>
        </tr>
      ))}
    </Table>
  )
}

/** 두 화면이 같이 쓰는 기준 설명 */
export const stayNote = (data) => (data.group === 'MISS'
  ? `${data.from} ~ ${data.to}. 평균(${stayText(data.avgSeconds)})보다 오래 봤지만 조회 대비 주문이 평균(${data.orderRate}%)의 절반 이하인 상품입니다. ${data.minViews}회 이상 조회된 판매 중 상품만 비교합니다.`
  : `${data.from} ~ ${data.to}. 화면을 보고 움직인 시간만 집계하고, 1분간 움직임이 없으면 멈춥니다. ${data.minViews}회 이상 조회된 판매 중 상품만 표시합니다. 조회는 사람 수가 아닌 횟수입니다.`)
