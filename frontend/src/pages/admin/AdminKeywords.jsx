import { won } from '../../api.js'
import { ListBar, Pick, Table, useList } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'

const DAYS = [['7', '7일'], ['30', '30일'], ['90', '90일']].map(([code, name]) => ({ code, name: '최근 ' + name }))

/** 검색어 통계: 많이 찾은 말과 결과가 없던 말 */
export default function AdminKeywords() {
  const { data, error, f, go } = useList('/admin/stats/keywords', ['days'])
  const list = (title, rows, empty) => (
    <section className="box">
      <h3>{title}</h3>
      <Table className="ad-in" head={['순위', '검색어', '찾은 사람', '검색 횟수', '찾은 상품']} rows={rows} empty={empty}>
        {rows.map((r, i) => <tr key={r.keyword}><td>{i + 1}</td><td className="ad-l"><a className="lnk" href={'/search?q=' + encodeURIComponent(r.keyword)} target="_blank" rel="noreferrer">{r.keyword}</a></td><td>{won(r.visitors)}명</td><td>{won(r.searches)}</td><td>{r.results ? won(r.results) + '개' : <b className="pp-warn">없음</b>}</td></tr>)}
      </Table>
    </section>
  )
  return (
    <>
      <h1 className="pt">검색어 <Info>2명 이상이 검색한 키워드만 표시합니다.<br />검색 기록은 90일간 보관됩니다.</Info></h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <ListBar><Pick label="기간" value={f.days || '30'} onChange={(days) => go({ days })} items={DAYS} /></ListBar>
          <div className="ad-two">
            {list('많이 찾은 검색어', data.popular, '이 기간의 검색 기록이 없습니다.')}
            {list('결과가 없던 검색어', data.noResult, '결과가 없던 검색어가 없습니다.')}
          </div>
        </>
      )}
    </>
  )
}
