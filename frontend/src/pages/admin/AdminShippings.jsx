import { Link } from 'react-router-dom'
import { at, Pager } from './AdminApp.jsx'
import { ListBar, Table, Tabs, useList } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'

const STATUS = { ORDERED: '신규 주문', PREPARING: '상품 준비중', SHIPPING: '배송중', DELIVERED: '배송 완료', CONFIRMED: '구매 확정' }
const LATE = 3 // 결제하고 이만큼 지나도 보내지 않았으면 빨갛게

/** 배송 관리: 주문 안의 브랜드마다 한 줄. 상품 준비·송장 입력은 브랜드가 하고 여기서는 늦는 곳을 봄 */
export default function AdminShippings() {
  const { data, error, f, go } = useList('/admin/shippings', ['status', 'q'])
  const before = data && ['ORDERED', 'PREPARING'].includes(data.status)
  return (
    <>
      <h1 className="pt">배송 관리 <Info>여러 브랜드의 상품을 함께 주문한 경우 브랜드별로 구분하여 표시합니다. 결제 후 {LATE}일이 경과한 미발송 주문은 빨간색으로 표시합니다.</Info></h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <Tabs label="배송 상태" value={data.status} onChange={(status) => go({ status })} items={Object.entries(STATUS).map(([v, l]) => [v, l, data.counts[v]])} />
          <ListBar total={data.total} q={f.q} onSearch={(q) => go({ q })} placeholder="주문 번호·송장 번호·브랜드" />
          <Table cols={[140, 146, 0, 92, 150, 124, 150]} head={['주문 번호', '브랜드', '상품', '주문자', '결제일시', '택배 · 송장', before ? '기다린 날' : '배송']} rows={data.rows} empty={STATUS[data.status] + ' 상태인 주문이 없습니다.'}>
            {data.rows.map((r) => (
              <tr key={r.orderNo + r.brandId}>
                <td><Link className="lnk" to={'/admin/orders/' + r.orderNo}>{r.orderNo}</Link></td>
                <td>{r.brandNameEn}</td>
                <td className="ad-l">{r.productName}{r.itemCount > 1 && ` 외 ${r.itemCount - 1}개`}</td>
                <td>{r.ordererName}<br /><small>{r.memberId || '비회원'}</small></td>
                <td>{at(r.paidAt)}</td>
                <td>{r.invoiceNo ? <>{r.carrierName}<br /><small>{r.invoiceNo}</small></> : r.shipStatus === 'READY' ? '송장 입력 전' : '-'}</td>
                <td>{before ? (r.waitDays >= LATE ? <b className="pp-warn">{r.waitDays}일째</b> : r.waitDays ? r.waitDays + '일째' : '오늘') : r.deliveredAt ? <>{at(r.deliveredAt)}<br /><small>배송 완료</small></> : r.shippedAt ? <>{at(r.shippedAt)}<br /><small>보냄</small></> : '-'}</td>
              </tr>
            ))}
          </Table>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
