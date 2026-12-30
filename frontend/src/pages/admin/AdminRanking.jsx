import { Link } from 'react-router-dom'
import { won } from '../../api.js'
import { useAdmin } from './AdminApp.jsx'
import { ListBar, Pick, Table, Tabs, Thumb, useList } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'
import CategoryRank from './CategoryRank.jsx'

const GROUPS = [['', '많이 팔린 상품'], ['BRAND', '브랜드별 판매'], ['CATEGORY', '카테고리별 판매'], ['CART', '장바구니에 많이 담긴 상품'], ['LIKE', '찜이 많은 상품']]
const DAYS = [['7', '7일'], ['30', '30일'], ['90', '90일']].map(([code, name]) => ({ code, name: '최근 ' + name }))
const SORT = [{ code: '', name: '판매 수량 순' }, { code: 'AMOUNT', name: '판매 금액 순' }]

/** 판매 순위와 장바구니·찜 순위 (50위까지) */
export default function AdminRanking() {
  const { user } = useAdmin()
  const { data, error, f, go } = useList('/admin/stats/ranking', ['group', 'days', 'sort'])
  const now = data && ['CART', 'LIKE'].includes(data.group)
  const product = (code, name, brand) => <>{user.permissions.includes('PRODUCT_INSPECT') ? <Link to={'/admin/products/' + code}>{name}</Link> : name}<br /><small>{brand} · {code}</small></>
  return (
    <>
      <h1 className="pt">상품 순위 {data && <Info>{now ? '지금 담겨 있는 것만 셉니다. 비회원의 장바구니는 브라우저에만 있어 들어가지 않습니다.' : `${data.from} ~ ${data.to}, 결제한 날 기준이고 할인 전 상품 금액입니다. 나중에 취소·반품해도 줄지 않습니다.`}</Info>}</h1>
      <Tabs label="순위 고르기" value={f.group} onChange={(group) => go({ group })} items={GROUPS} />
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          {!now && (
            <ListBar>
              <Pick label="기간" value={f.days || '30'} onChange={(days) => go({ days })} items={DAYS} />
              <Pick label="정렬" value={f.sort} onChange={(sort) => go({ sort })} items={SORT} />
            </ListBar>
          )}
          {now ? (
            <Table head={['순위', '', '상품', '담은 회원', ...(data.group === 'CART' ? ['담긴 수량'] : []), '판매가', '재고']} rows={data.items} empty="담긴 상품이 없습니다.">
              {data.items.map(({ interest: r, imageUrl }, i) => (
                <tr key={r.productCode}><td>{i + 1}</td><td><Thumb src={imageUrl} /></td><td className="ad-l">{product(r.productCode, r.productName, r.brandNameEn)}</td><td><b>{won(r.members)}명</b></td>{data.group === 'CART' && <td>{won(r.quantity)}</td>}<td>{won(r.salePrice)}</td><td>{r.stock ? won(r.stock) : <b className="pp-warn">품절</b>}</td></tr>
              ))}
            </Table>
          ) : data.group === 'CATEGORY' ? (
            <CategoryRank cats={data.cats} days={Number(f.days) || 30} byAmount={f.sort === 'AMOUNT'} />
          ) : (
            <Table head={['순위', ...(data.group === 'PRODUCT' ? ['', '상품'] : ['브랜드']), '주문', '판매 수량', '판매 금액']} rows={data.items} empty="이 기간에 팔린 상품이 없습니다.">
              {data.items.map(({ rank: r, imageUrl }, i) => (
                <tr key={r.code}><td>{i + 1}</td>{data.group === 'PRODUCT' ? <><td><Thumb src={imageUrl} /></td><td className="ad-l">{product(r.code, r.name, r.brandNameEn)}</td></> : <td>{r.name}</td>}<td>{won(r.orders)}건</td><td>{won(r.quantity)}</td><td>{won(r.amount)}원</td></tr>
              ))}
            </Table>
          )}
        </>
      )}
    </>
  )
}
