import { Fragment, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'
import { ListBar, Pick, Table, Tabs, Thumb, useList } from './AdminUi.jsx'

/** 옵션마다 재고, 최근 30일 판매, 재입고를 기다리는 회원 수. 줄을 열면 재고 이력 */
export default function AdminStocks() {
  const { data, error, f, go } = useList('/admin/stocks', ['state', 'q', 'brand'])
  const [open, setOpen] = useState(null)
  return (
    <>
      <h1 className="pt">재고 현황</h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <Tabs label="재고 상태" value={f.state} onChange={(state) => go({ state })} items={[['', '전체 옵션', data.counts.ALL], ['SOLD_OUT', '품절', data.counts.SOLD_OUT], ['LOW', `${data.low}개 이하`, data.counts.LOW]]} />
          <ListBar total={data.total} q={f.q} onSearch={(q) => go({ q })} placeholder="상품 이름·코드·품번·브랜드">
            <Pick label="브랜드" all="모든 브랜드" value={f.brand} onChange={(brand) => go({ brand })} items={data.brands} />
          </ListBar>
          <Table cols={['pic', 0, 160, 70, 90, 100, 150, 84]} head={['', '상품', '옵션', '재고', '30일 판매', '재입고 대기', '마지막 변경', '']} rows={data.rows} empty="조건에 맞는 옵션이 없습니다.">
            {data.rows.map(({ row: r, imageUrl }) => {
              const key = r.productCode + '-' + r.optionNo
              return (
                <Fragment key={key}>
                  <tr>
                    <td><Thumb src={imageUrl} /></td>
                    <td className="ad-l"><Link to={`/admin/products/${r.productCode}`}>{r.productName}</Link><br /><small>{r.brandNameEn} · {r.productCode}{r.optionStatus === 'PAUSED' && ' · 판매 중지'}</small></td>
                    <td>{r.optionName}</td>
                    <td>{r.stockQty === 0 ? <b className="pp-warn">품절</b> : r.stockQty <= data.low ? <b className="pp-on">{r.stockQty}</b> : won(r.stockQty)}</td>
                    <td>{won(r.soldQty)}</td>
                    <td>{r.waiting ? r.waiting + '명' : '-'}</td>
                    <td>{at(r.changedAt)}</td>
                    <td><button type="button" className="btn sm" aria-expanded={open === key} onClick={() => setOpen(open === key ? null : key)}>{open === key ? '닫기' : '이력'}</button></td>
                  </tr>
                  {open === key && <tr className="ad-open"><td colSpan="8"><History path={`/admin/stocks/${r.productCode}/${r.optionNo}`} /></td></tr>}
                </Fragment>
              )
            })}
          </Table>
          <Pager page={data.page} pages={data.pages} go={(n) => { setOpen(null); go({ page: String(n) }) }} />
        </>
      )}
    </>
  )
}

function History({ path }) {
  const [rows, setRows] = useState(null)
  const [error, setError] = useState(null)
  useEffect(() => { api(path).then(setRows).catch((e) => setError(e.message)) }, [path])
  if (error) return <p className="pp-warn">{error}</p>
  if (!rows) return <p className="sub">불러오는 중…</p>
  return (
    <Table className="ad-in" head={['일시', '변경', '수량', '남은 재고', '처리', '내용']} rows={rows} empty="재고가 바뀐 기록이 없습니다.">
      {rows.map((h, i) => (
        <tr key={i}>
          <td>{at(h.at)}</td><td>{h.changeName}</td><td>{h.changeQty > 0 ? '+' : '−'}{won(Math.abs(h.changeQty))}</td><td>{won(h.afterQty)}</td><td>{h.actorName}</td>
          <td className="ad-l">{h.orderNo && <Link className="lnk" to={`/admin/orders/${h.orderNo}`}>{h.orderNo}</Link>} {h.reason || (!h.orderNo && '-')}</td>
        </tr>
      ))}
    </Table>
  )
}
