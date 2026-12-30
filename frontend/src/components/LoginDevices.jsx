import { useCallback, useEffect, useState } from 'react'
import { api } from '../api.js'
import Info from './Info.jsx'

const time = (s) => s.slice(0, 16).replace('T', ' ')

/** 자동 로그인 기기 표. onRevoke가 없으면 끊기 버튼도 없음 */
export function DeviceTable({ rows, onRevoke, busy }) {
  if (!rows.length) return <p className="sub">자동 로그인을 켠 기기가 없습니다.</p>
  return (
    <div className="tb-scroll"><table className="tb">
      <thead><tr><th>기기</th><th>접속 IP</th><th>처음 로그인</th><th>마지막 사용</th><th>자동 로그인 기한</th><th></th></tr></thead>
      <tbody>{rows.map((d) => (
        <tr key={d.sessionNo}>
          <td>{d.deviceName || '알 수 없는 기기'}{d.current && <> <b className="pp-on">현재 기기</b></>}</td><td>{d.ipAddress}</td><td>{time(d.createdAt)}</td><td>{time(d.lastUsedAt)}</td><td>{time(d.expiresAt)}</td>
          <td>{!d.current && onRevoke && <button type="button" className="btn sm" disabled={busy} onClick={() => onRevoke(d.sessionNo)}>로그아웃</button>}</td>
        </tr>
      ))}</tbody>
    </table></div>
  )
}

/** 비밀번호 화면 아래의 로그인 기기 상자. base = '/admin' | '/partner' (대표 관리자는 담당자의 기기도), again = 값이 바뀌면 다시 받음 */
export default function LoginDevices({ base, again }) {
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const load = useCallback(() => api(base + '/devices').then((d) => setData(Array.isArray(d) ? { mine: d, staff: [] } : d)).catch((e) => setMsg({ err: true, text: e.message })), [base])
  useEffect(() => { load() }, [load, again])
  const send = async (path, text) => {
    setBusy(true)
    setMsg(null)
    try {
      await api(base + path, { method: 'POST', body: {} })
      setMsg({ text })
      await load()
    } catch (e) {
      setMsg({ err: true, text: e.message })
    } finally {
      setBusy(false)
    }
  }
  if (!data) return msg && <div className="msg err">{msg.text}</div>
  return (
    <>
      <section className="box">
        <h3>로그인 기기 <Info>자동 로그인 설정이 활성화된 기기만 표시됩니다.</Info></h3>
        {msg && <div className={'msg' + (msg.err ? ' err' : '')}>{msg.text}</div>}
        <DeviceTable rows={data.mine} busy={busy} onRevoke={(no) => send(`/devices/${no}/revoke`, '그 기기를 로그아웃했습니다.')} />
        {data.mine.some((d) => !d.current) && <div className="p-acts"><button type="button" className="btn sm" disabled={busy} onClick={() => send('/devices/revoke-others', '다른 기기를 모두 로그아웃했습니다.')}>다른 기기 모두 로그아웃</button></div>}
      </section>
      {data.staff.length > 0 && (
        <section className="box">
          <h3>담당자의 로그인 기기 <small>같은 입점사</small></h3>
          {data.staff.map((s) => <div key={s.brandUserId} className="ld-staff"><p><b>{s.name}</b> {s.brandUserId}</p><DeviceTable rows={s.devices} busy={busy} onRevoke={(no) => send(`/staff/${s.brandUserId}/devices/${no}/revoke`, s.name + '님의 기기를 로그아웃했습니다.')} /></div>)}
        </section>
      )}
    </>
  )
}
