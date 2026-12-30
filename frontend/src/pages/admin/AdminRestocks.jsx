import { Link } from 'react-router-dom'
import { won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'
import { ListBar, Table, Tabs, Thumb, useList } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'

/** 재입고 알림 신청을 옵션마다 모아 봄 */
export default function AdminRestocks() {
  const { data, error, f, go } = useList('/admin/restocks', ['state', 'q'])
  return (
    <>
      <h1 className="pt">재입고 알림 신청 <Info>재입고 알림은 상품 입고 시 한 번만 발송됩니다.<br />발송 내역은 90일간 보관됩니다.</Info></h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <Tabs label="발송 상태" value={f.state} onChange={(state) => go({ state })} items={[['', '전체', data.counts.ALL], ['WAITING', '발송 전', data.counts.WAITING], ['NOTIFIED', '발송 완료', data.counts.NOTIFIED]]} />
          <ListBar total={data.total} unit="개 옵션" q={f.q} onSearch={(q) => go({ q })} placeholder="상품 이름·코드·품번·브랜드" />
          <Table cols={['pic', 0, 150, 84, 106, 84, 148, 148]} head={['', '상품', '옵션', '지금 재고', '기다리는 회원', '보낸 알림', '가장 오래된 신청', '마지막 발송']} rows={data.rows} empty="재입고 알림 신청이 없습니다.">
            {data.rows.map(({ row: r, imageUrl }) => (
              <tr key={r.productCode + '-' + r.optionNo}>
                <td><Thumb src={imageUrl} /></td>
                <td className="ad-l"><Link to={`/admin/products/${r.productCode}`}>{r.productName}</Link><br /><small>{r.brandNameEn} · {r.productCode}</small></td>
                <td>{r.optionName}</td>
                <td>{r.stockQty === 0 ? <b className="pp-warn">품절</b> : won(r.stockQty)}</td>
                <td>{r.waiting ? <b>{won(r.waiting)}명</b> : '-'}</td>
                <td>{r.notified ? won(r.notified) + '건' : '-'}</td>
                <td>{at(r.firstWaitingAt)}</td>
                <td>{at(r.lastNotifiedAt)}</td>
              </tr>
            ))}
          </Table>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
