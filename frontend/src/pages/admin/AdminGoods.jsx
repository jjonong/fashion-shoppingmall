import { Link } from 'react-router-dom'
import { won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'
import { State, ListBar, Pick, Table, Tabs, Thumb, useList } from './AdminUi.jsx'
import CategoryPick from '../../components/CategoryPick.jsx'
import Info from '../../components/Info.jsx'

const STATE = { ON_SALE: '판매중', SOLD_OUT: '품절', PAUSED: '판매 중지', ENDED: '판매 종료', INSPECT: '검수 전' }

/** 모든 브랜드의 상품 목록 (조회만: 상품을 고치는 것은 브랜드 관리자 센터에서) */
export default function AdminGoods() {
  const { data, error, f, go } = useList('/admin/goods', ['state', 'q', 'brand', 'category'])
  return (
    <>
      <h1 className="pt">상품 목록 <Info>상품 정보, 가격 및 재고는 브랜드가 관리합니다. 상세 화면에서 승인을 취소하면 상품이 즉시 비공개로 전환됩니다.</Info></h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <Tabs label="판매 상태" value={f.state} onChange={(state) => go({ state })} items={[['', '전체', data.counts.ALL], ...Object.entries(STATE).map(([v, l]) => [v, l, data.counts[v]])]} />
          <ListBar total={data.total} q={f.q} onSearch={(q) => go({ q })} placeholder="상품 이름·코드·품번·브랜드">
            <CategoryPick className="cat-line" first="모든 카테고리" items={data.categories} value={f.category} onChange={(category) => go({ category })} />
            <Pick label="브랜드" all="모든 브랜드" value={f.brand} onChange={(brand) => go({ brand })} items={data.brands} />
          </ListBar>
          <Table cols={['pic', 0, 130, 96, 68, 54, 82, 82, 102, 156]} head={['', '상품', '브랜드', '판매 상태', '전시', '재고', '정가', '판매가', '등록일', '']} rows={data.rows} empty="조건에 맞는 상품이 없습니다.">
            {data.rows.map(({ row: r, imageUrl }) => (
              <tr key={r.productCode}>
                <td><Thumb src={imageUrl} /></td>
                <td className="ad-l">{r.productName}<br /><small>{r.productCode} · {r.categoryName}</small></td>
                <td>{r.brandNameEn}</td>
                <td><State code={r.state}>{STATE[r.state]}</State></td>
                <td>{r.visible ? '전시 중' : <span className="pp-off">미노출</span>}</td>
                <td>{won(r.stock)}</td>
                <td>{won(r.listPrice)}</td>
                <td>{won(r.salePrice)}</td>
                <td>{at(r.createdAt).slice(0, 10)}</td>
                <td className="ad-acts">
                  <Link className="btn sm" to={`/admin/products/${r.productCode}`}>상세</Link>
                  {r.visible && <a className="btn sm" href={`/products/${r.productCode}`} target="_blank" rel="noreferrer">쇼핑몰 ↗</a>}
                </td>
              </tr>
            ))}
          </Table>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
