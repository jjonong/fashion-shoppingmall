import { Link, useSearchParams } from 'react-router-dom'
import { won } from '../../api.js'
import { useAdmin } from './AdminApp.jsx'
import { ListBar, Pick, Table, Tabs, Thumb, useList } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'
import CategoryRank from './CategoryRank.jsx'
import StayProducts, { STAY_SORT, stayNote } from '../../components/StayProducts.jsx'

const GROUPS = [['', '판매 상위 상품'], ['BRAND', '브랜드별 판매'], ['CATEGORY', '카테고리별 판매'], ['CART', '장바구니 등록 상위 상품'], ['LIKE', '찜 수 상위 상품'], ['STAY', '오래 본 상품'], ['MISS', '관심 대비 판매가 적은 상품']]
const STAY = ['STAY', 'MISS']
const DAYS = [['7', '7일'], ['30', '30일'], ['90', '90일']].map(([code, name]) => ({ code, name: '최근 ' + name }))
const SORT = [{ code: '', name: '판매 수량 순' }, { code: 'AMOUNT', name: '판매 금액 순' }]

/** 판매 순위, 장바구니·찜 순위, 머문 시간 순위 (50위까지) */
export default function AdminRanking() {
  const { user } = useAdmin()
  const [params] = useSearchParams()
  const { data: got, error, f, go } = useList(STAY.includes(params.get('group')) ? '/admin/stats/stay' : '/admin/stats/ranking', ['group', 'days', 'sort'])
  // 탭을 바꾼 직후에는 앞 탭의 자료가 남아 있음
  const data = got && got.group === (f.group || 'PRODUCT') ? got : null
  const stay = data && STAY.includes(data.group)
  const now = data && ['CART', 'LIKE'].includes(data.group)
  const product = (code, name, brand) => <>{user.permissions.includes('PRODUCT_INSPECT') ? <Link to={'/admin/products/' + code}>{name}</Link> : name}<br /><small>{brand} · {code}</small></>
  return (
    <>
      <h1 className="pt">상품 순위 {data && <Info>{stay ? stayNote(data) : now ? '회원의 현재 장바구니 내역만 집계합니다. 브라우저에만 저장되는 비회원 내역은 제외됩니다.' : `${data.from} ~ ${data.to}, 결제일 기준 할인 전 상품 금액을 집계합니다. 이후 취소 및 반품은 반영하지 않습니다.`}</Info>}</h1>
      <Tabs label="순위 선택" value={f.group} onChange={(group) => go({ group, sort: '' })} items={GROUPS} />
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          {now ? <div className="ad-lb"><p>지금 {data.group === 'CART' ? '담겨 있는' : '찜한'} 상품 {data.items.length}개</p></div> : (
            <ListBar>
              <Pick label="기간" value={f.days || '30'} onChange={(days) => go({ days })} items={DAYS} />
              {data.group !== 'MISS' && <Pick label="정렬" value={f.sort} onChange={(sort) => go({ sort })} items={stay ? STAY_SORT : SORT} />}
            </ListBar>
          )}
          {stay ? (
            <StayProducts data={data} link={(code, name) => (user.permissions.includes('PRODUCT_INSPECT') ? <Link to={'/admin/products/' + code}>{name}</Link> : name)} />
          ) : now ? (
            <Table cols={[60, 'pic', 0, ...(data.group === 'CART' ? [110] : []), 110, 110, 140]} head={['순위', '', '상품', '담은 회원', ...(data.group === 'CART' ? ['담긴 수량'] : []), '판매가', '재고']} rows={data.items} empty="담긴 상품이 없습니다.">
              {data.items.map(({ interest: r, imageUrl }, i) => (
                <tr key={r.productCode}><td>{i + 1}</td><td><Thumb src={imageUrl} /></td><td className="ad-l">{product(r.productCode, r.productName, r.brandNameEn)}</td><td><b>{won(r.members)}명</b></td>{data.group === 'CART' && <td>{won(r.quantity)}</td>}<td>{won(r.salePrice)}</td><td>{r.stock ? won(r.stock) : <b className="pp-warn">품절</b>}</td></tr>
              ))}
            </Table>
          ) : data.group === 'CATEGORY' ? (
            <CategoryRank cats={data.cats} days={Number(f.days) || 30} byAmount={f.sort === 'AMOUNT'} />
          ) : (
            <Table cols={[60, ...(data.group === 'PRODUCT' ? ['pic'] : []), 0, 110, 110, 140]} head={['순위', ...(data.group === 'PRODUCT' ? ['', '상품'] : ['브랜드']), '주문', '판매 수량', '판매 금액']} rows={data.items} empty="이 기간에 팔린 상품이 없습니다.">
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
