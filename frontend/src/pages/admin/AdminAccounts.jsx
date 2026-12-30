import { useCallback, useEffect, useState } from 'react'
import { api } from '../../api.js'
import { DeviceTable } from '../../components/LoginDevices.jsx'
import { at, useAdmin } from './AdminApp.jsx'
import { State } from './AdminUi.jsx'
import Cols from '../../components/Cols.jsx'

const STATUS = { ACTIVE: '사용 중', SUSPENDED: '이용 정지', RETIRED: '퇴사' }
const ACTION = { GRANT: '부여', CHANGE: '변경', REVOKE: '말소' }
const NEW = { adminId: '', name: '', email: '', roleCode: '', reason: '' }

/** 운영자 계정: 발급·역할 변경·정지·퇴사·잠금 해제·초기화 (최고관리자) */
export default function AdminAccounts() {
  const { user } = useAdmin()
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)
  const [issued, setIssued] = useState(null) // 임시 비밀번호는 이 화면에서 한 번만
  const [open, setOpen] = useState(null) // 'new' 또는 { id, kind }
  const [f, setF] = useState(NEW)
  const [busy, setBusy] = useState(false)

  const load = useCallback(() => api('/admin/accounts').then(setData).catch((e) => setMsg({ err: true, text: e.message })), [])
  useEffect(() => { load() }, [load])

  const start = (next, values) => { setOpen(next); setF({ ...NEW, ...values }); setMsg(null) }
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const send = async (path, body, done) => {
    setBusy(true)
    setMsg(null)
    try {
      const r = await api('/admin/accounts' + path, { method: 'POST', body })
      setIssued(r?.tempPassword ? r : null)
      setOpen(null)
      setMsg({ text: r?.message || done })
      await load()
    } catch (e) {
      setMsg({ err: true, text: e.message })
    } finally {
      setBusy(false)
    }
  }
  const roleSelect = data && (
    <select className="p-brand" value={f.roleCode} onChange={set('roleCode')} aria-label="역할">
      <option value="">역할 선택</option>
      {data.roles.map((r) => <option key={r.roleCode} value={r.roleCode}>{r.roleName}</option>)}
    </select>
  )
  const reason = <input className="in sm" value={f.reason} maxLength={200} onChange={set('reason')} placeholder="사유 (필수)" aria-label="사유" />

  const panel = (a) => {
    const base = '/' + a.adminId
    const buttons = (label, ok, action) => (
      <div className="p-acts">
        <button type="button" className="btn sm blk" disabled={busy || !ok} onClick={action}>{label}</button>
        <button type="button" className="btn sm" onClick={() => setOpen(null)}>닫기</button>
      </div>
    )
    switch (open.kind) {
      case 'edit': return <><input className="in sm" value={f.name} onChange={set('name')} aria-label="이름" /><input className="in sm" value={f.email} onChange={set('email')} aria-label="이메일" />{buttons('저장', f.name.trim() && f.email.trim(), () => send(base, { name: f.name, email: f.email }, '저장했습니다.'))}</>
      case 'role': return <>{roleSelect}{reason}{buttons('역할 변경', f.roleCode && f.roleCode !== a.roleCode && f.reason.trim(), () => send(base + '/role', { roleCode: f.roleCode, reason: f.reason }, '역할을 변경했습니다. 로그인 중인 계정에도 즉시 적용됩니다.'))}</>
      case 'devices': return <><Devices id={a.adminId} /><div className="p-acts"><button type="button" className="btn sm" onClick={() => setOpen(null)}>닫기</button></div></>
      case 'reset': return <><p className="sub">임시 비밀번호를 재발급하고 OTP 등록을 초기화합니다. 기존 로그인 세션은 종료됩니다.</p>{buttons('초기화', true, () => send(base + '/reset'))}</>
      default: {
        const label = { ACTIVE: '정지 해제', SUSPENDED: '이용 정지', RETIRED: '퇴사 처리' }[open.kind]
        return <>{open.kind === 'RETIRED' && <p className="p-warn">퇴사 처리는 취소할 수 없으며 해당 아이디는 재사용할 수 없습니다.</p>}{reason}{buttons(label, f.reason.trim(), () => send(base + '/status', { status: open.kind, reason: f.reason }, label + '했습니다.'))}</>
      }
    }
  }

  return (
    <>
      <h1 className="pt">운영자 계정</h1>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')}>{msg.text}</div>}
      {issued && (
        <div className="msg ad-temp">
          <b>{issued.adminId}</b> 임시 비밀번호 <code>{issued.tempPassword}</code>
          <br />임시 비밀번호는 이 화면에서만 확인할 수 있습니다. 계정 소유자에게 직접 전달해 주십시오. 최초 로그인 시 OTP를 등록하고 비밀번호를 변경해야 합니다. <button type="button" className="lnk" onClick={() => setIssued(null)}>닫기</button>
        </div>
      )}
      <div className="flt"><button type="button" className="btn blk pp-new" onClick={() => start('new')}>+ 계정 발급</button></div>
      {open === 'new' && data && (
        <form className="box ad-new" onSubmit={(e) => { e.preventDefault(); send('', f) }}>
          <h3>계정 발급</h3>
          <input className="in" value={f.adminId} onChange={set('adminId')} placeholder="아이디 (변경 불가)" aria-label="아이디" />
          <input className="in" value={f.name} onChange={set('name')} placeholder="이름" aria-label="이름" />
          <input className="in" value={f.email} onChange={set('email')} placeholder="이메일" aria-label="이메일" />
          {roleSelect}
          <input className="in" value={f.reason} maxLength={200} onChange={set('reason')} placeholder="발급 사유" aria-label="발급 사유" />
          <div className="p-acts">
            <button type="submit" className="btn sm blk" disabled={busy || Object.values(f).some((v) => !v.trim())}>발급</button>
            <button type="button" className="btn sm" onClick={() => setOpen(null)}>닫기</button>
          </div>
        </form>
      )}
      {data && (
        <>
          <div className="tb-scroll">
            <table className="tb p-tb ad-acc">
              <Cols w={[110, 190, 110, 90, 70, 150, 0]} />
              <thead><tr><th>운영자</th><th>이메일</th><th>역할</th><th>상태</th><th>OTP</th><th>마지막 로그인</th><th>처리</th></tr></thead>
              <tbody>
                {data.accounts.map((a) => (
                  <tr key={a.adminId}>
                    <td>{a.adminName}<br /><small>{a.adminId}</small></td>
                    <td>{a.email}</td>
                    <td>{a.roleName}</td>
                    <td><State code={a.status}>{STATUS[a.status]}</State>{a.lockedAt && a.status !== 'RETIRED' && <><br /><b className="pp-warn">잠김</b></>}</td>
                    <td>{a.otpRegistered ? '등록' : '미등록'}</td>
                    <td>{at(a.lastLoginAt)}</td>
                    <td className="ad-l">
                      {a.status === 'RETIRED' ? '-' : (
                        <div className="p-acts">
                          <button type="button" className="btn sm" onClick={() => start({ id: a.adminId, kind: 'edit' }, { name: a.adminName, email: a.email })}>정보</button>
                          {a.adminId !== user.adminId && (
                            <>
                              {a.lockedAt && <button type="button" className="btn sm blk" disabled={busy} onClick={() => send(`/${a.adminId}/unlock`, undefined, '잠금을 해제했습니다.')}>잠금 해제</button>}
                              <button type="button" className="btn sm" onClick={() => start({ id: a.adminId, kind: 'devices' })}>기기</button>
                              {a.status === 'ACTIVE' && <button type="button" className="btn sm" onClick={() => start({ id: a.adminId, kind: 'role' }, { roleCode: a.roleCode })}>역할</button>}
                              <button type="button" className="btn sm" onClick={() => start({ id: a.adminId, kind: a.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE' })}>{a.status === 'ACTIVE' ? '정지' : '정지 해제'}</button>
                              <button type="button" className="btn sm" onClick={() => start({ id: a.adminId, kind: 'reset' })}>초기화</button>
                              <button type="button" className="btn sm" onClick={() => start({ id: a.adminId, kind: 'RETIRED' })}>퇴사</button>
                            </>
                          )}
                        </div>
                      )}
                      {open?.id === a.adminId && <div className="p-reject ad-panel">{panel(a)}</div>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <section className="box">
            <h3>권한 이력 <small>최근 50건 · 3년 보관</small></h3>
            <div className="tb-scroll"><table className="tb">
              <thead><tr><th>일시</th><th>운영자</th><th>처리</th><th>역할</th><th>사유</th><th>처리자</th></tr></thead>
              <tbody>{data.histories.map((h) => <tr key={h.adminId + h.historyNo}><td>{at(h.createdAt)}</td><td>{h.adminId}</td><td>{ACTION[h.actionType]}</td><td>{h.prevRoleName && h.roleName && h.prevRoleName !== h.roleName ? `${h.prevRoleName} → ${h.roleName}` : h.roleName || h.prevRoleName}</td><td className="ad-l">{h.reason}</td><td>{h.createdBy}</td></tr>)}</tbody>
            </table></div>
          </section>
        </>
      )}
    </>
  )
}

/** 다른 운영자의 자동 로그인 기기를 보고 끊기 */
function Devices({ id }) {
  const [rows, setRows] = useState(null)
  const [error, setError] = useState(null)
  const path = `/admin/accounts/${id}/devices`
  const load = useCallback(() => api(path).then(setRows).catch((e) => setError(e.message)), [path])
  useEffect(() => { load() }, [load])
  if (error) return <p className="p-warn">{error}</p>
  return rows && <DeviceTable rows={rows} onRevoke={(no) => api(`${path}/${no}/revoke`, { method: 'POST', body: {} }).then(load).catch((e) => setError(e.message))} />
}
