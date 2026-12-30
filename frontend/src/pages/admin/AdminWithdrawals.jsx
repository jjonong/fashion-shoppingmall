import { Link } from 'react-router-dom'
import { won } from '../../api.js'
import { at, Pager } from './AdminApp.jsx'
import { ListBar, Table, useList } from './AdminUi.jsx'
import Info from '../../components/Info.jsx'

/** 탈퇴 회원: 개인정보는 탈퇴할 때 파기해서 아이디·날짜·사유만 남음 */
export default function AdminWithdrawals() {
  const { data, error, f, go } = useList('/admin/members/withdrawals', ['reason'])
  const all = data?.reasons.reduce((a, r) => a + r.count, 0) || 0
  return (
    <>
      <h1 className="pt">탈퇴 회원 <Info>탈퇴한 회원의 아이디는 재사용할 수 없습니다. 탈퇴 의견은 탈퇴일로부터 1년 후 삭제됩니다.</Info></h1>
      {error && <div className="msg err">{error}</div>}
      {data && (
        <>
          <section className="box">
            <h3>탈퇴 사유</h3>
            <ul className="ad-bars">
              {data.reasons.map((r) => (
                <li key={r.code}><button type="button" className={f.reason === r.code ? 'on' : undefined} aria-pressed={f.reason === r.code} onClick={() => go({ reason: f.reason === r.code ? '' : r.code })}>
                  <span>{r.name}</span><i style={{ '--w': all ? r.count / all : 0 }} /><b>{won(r.count)}명</b>
                </button></li>
              ))}
            </ul>
          </section>
          <ListBar total={data.total} unit="명" />
          <Table cols={[120, 150, 120, 200, 0]} head={['아이디', '탈퇴일시', '가입일', '사유', '의견']} rows={data.rows} empty="탈퇴한 회원이 없습니다.">
            {data.rows.map((m) => (
              <tr key={m.memberId}>
                <td><Link className="lnk" to={'/admin/members/' + m.memberId}>{m.memberId}</Link></td>
                <td>{at(m.withdrawnAt)}</td>
                <td>{at(m.joinedAt).slice(0, 10)}</td>
                <td>{m.reasonName}</td>
                <td className="ad-l">{m.opinion || '-'}</td>
              </tr>
            ))}
          </Table>
          <Pager page={data.page} pages={data.pages} go={(n) => go({ page: String(n) })} />
        </>
      )}
    </>
  )
}
