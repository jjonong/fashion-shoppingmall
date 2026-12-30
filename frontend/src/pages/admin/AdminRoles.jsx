import { useCallback, useEffect, useState } from 'react'
import { api } from '../../api.js'

/** 역할마다 할 수 있는 일. 최고관리자의 권한과 '운영자 계정 관리'는 변경 불가 */
export default function AdminRoles() {
  const [data, setData] = useState(null)
  const [edit, setEdit] = useState(null) // { roleCode, permissions: Set }
  const [reason, setReason] = useState('')
  const [msg, setMsg] = useState(null)
  const load = useCallback(() => api('/admin/accounts').then(setData).catch((e) => setMsg({ err: true, text: e.message })), [])
  useEffect(() => { load() }, [load])

  const start = (r) => { setEdit({ roleCode: r.roleCode, permissions: new Set(r.permissions) }); setReason(''); setMsg(null) }
  const toggle = (p) => setEdit((e) => { const s = new Set(e.permissions); if (!s.delete(p)) s.add(p); return { ...e, permissions: s } })
  const save = async () => {
    try {
      await api(`/admin/roles/${edit.roleCode}/permissions`, { method: 'POST', body: { permissions: [...edit.permissions], reason } })
      setEdit(null)
      setMsg({ text: '권한을 변경했습니다. 해당 역할의 운영자에게 즉시 적용되며 변경 내역은 권한 이력에 기록됩니다.' })
      await load()
    } catch (e) {
      setMsg({ err: true, text: e.message })
    }
  }
  const editing = data?.roles.find((r) => r.roleCode === edit?.roleCode)
  return (
    <>
      <h1 className="pt">역할 · 권한</h1>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')}>{msg.text}</div>}
      {data && (
        <>
          <div className="tb-scroll">
            <table className="tb p-tb ad-roles">
              <thead>
                <tr><th>할 수 있는 일</th>{data.roles.map((r) => <th key={r.roleCode} title={r.description}>{r.roleName}<br /><small>{r.count}명</small></th>)}</tr>
              </thead>
              <tbody>
                {data.permissions.map((p) => (
                  <tr key={p.code}>
                    <th>{p.name}</th>
                    {data.roles.map((r) => (
                      <td key={r.roleCode}>
                        {edit?.roleCode === r.roleCode && p.code !== 'ADMIN_MANAGE'
                          ? <input type="checkbox" checked={edit.permissions.has(p.code)} onChange={() => toggle(p.code)} aria-label={`${r.roleName} ${p.name}`} />
                          : r.permissions.includes(p.code) ? '✓' : <span className="sub">-</span>}
                      </td>
                    ))}
                  </tr>
                ))}
                <tr><th></th>{data.roles.map((r) => <td key={r.roleCode}>{r.roleCode === 'SUPER' ? <small className="sub">고정</small> : <button type="button" className="btn sm" onClick={() => start(r)}>변경</button>}</td>)}</tr>
              </tbody>
            </table>
          </div>
          {editing && (
            <div className="box ad-narrow">
              <h3>{editing.roleName} 권한 변경</h3>
              <p className="sub">표에서 권한을 변경한 후 변경 사유를 입력하고 저장해 주십시오.</p>
              <input className="in" value={reason} maxLength={60} onChange={(e) => setReason(e.target.value)} placeholder="변경 사유 (필수)" aria-label="변경 사유" />
              <div className="p-acts">
                <button type="button" className="btn sm blk" disabled={!reason.trim()} onClick={save}>저장</button>
                <button type="button" className="btn sm" onClick={() => setEdit(null)}>닫기</button>
              </div>
            </div>
          )}
        </>
      )}
    </>
  )
}
