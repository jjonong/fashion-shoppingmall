import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api } from '../../api.js'
import Info from '../../components/Info.jsx'
import StayProducts, { STAY_SORT, stayNote } from '../../components/StayProducts.jsx'
import { ListBar, Pick, Tabs } from '../admin/AdminUi.jsx'
import { useBrandQuery } from './PartnerApp.jsx'

const DAYS = [['7', '7일'], ['30', '30일'], ['90', '90일']].map(([code, name]) => ({ code, name: '최근 ' + name }))

/** 상품 관심도: 맡은 브랜드 상품에 고객이 머문 시간. 오래 본 상품 / 관심은 높지만 판매가 적은 상품 */
export default function PartnerInterest() {
  const query = useBrandQuery()
  const [params, setParams] = useSearchParams()
  const f = { group: params.get('group') || '', days: params.get('days') || '', sort: params.get('sort') || '' }
  const path = query('/partner/stay', f)
  const [{ data, error }, setState] = useState({ data: null, error: null })
  useEffect(() => {
    let alive = true
    api(path).then((d) => alive && setState({ data: d, error: null })).catch((e) => alive && setState({ data: null, error: e.message }))
    return () => { alive = false }
  }, [path])
  const go = (n) => setParams(Object.fromEntries(Object.entries({ ...f, ...n }).filter(([, v]) => v)))
  return (
    <>
      <h1 className="pt">상품 관심도 {data && <Info>{stayNote(data)}</Info>}</h1>
      <Tabs label="상품 관심도 선택" value={f.group} onChange={(group) => go({ group })} items={[['', '오래 본 상품'], ['MISS', '관심 대비 판매가 적은 상품']]} />
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <ListBar>
            <Pick label="기간" value={f.days || '30'} onChange={(days) => go({ days })} items={DAYS} />
            {data.group === 'STAY' && <Pick label="정렬" value={f.sort} onChange={(sort) => go({ sort })} items={STAY_SORT} />}
          </ListBar>
          <StayProducts data={data} link={(code, name) => <Link to={'/partner/products/' + code}>{name}</Link>} />
        </>
      )}
    </>
  )
}
