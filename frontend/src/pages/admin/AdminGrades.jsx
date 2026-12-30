import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../../api.js'
import { at, useAdmin } from './AdminApp.jsx'
import Info from '../../components/Info.jsx'

/** 회원 등급 기준: 최소 점수·적립률·소개 문구 (바꾸는 것은 회원 관리 권한) */
export default function AdminGrades() {
  const { user } = useAdmin()
  const [data, setData] = useState(null)
  const [msg, setMsg] = useState(null)
  const load = useCallback(() => api('/admin/members/grades').then(setData).catch((e) => setMsg({ err: true, text: e.message })), [])
  useEffect(() => { load() }, [load])
  const save = async (code, body) => {
    setMsg(null)
    try {
      setMsg({ text: (await api('/admin/members/grades/' + code, { method: 'POST', body })).message })
      await load()
    } catch (e) {
      setMsg({ err: true, text: e.message })
    }
  }
  return (
    <>
      <h1 className="pt">회원 등급 <Info>매월 1일, 최근 6개월간의 배송 완료 금액과 활동 포인트를 기준으로 회원 등급을 산정합니다.<br />변경한 최소 점수는 다음 달 등급 산정부터, 적립률은 저장 후 접수된 주문부터 적용됩니다.</Info></h1>
      {msg && <div className={'msg' + (msg.err ? ' err' : '')} role="status">{msg.text}</div>}
      {data && <div className="ad-grades">{data.grades.map((g) => (
        <Grade key={g.gradeCode + g.updatedAt} g={g} benefits={data.benefits.filter((b) => b.gradeCode === g.gradeCode)} save={user.permissions.includes('MEMBER_MANAGE') ? save : null} />
      ))}</div>}
    </>
  )
}

function Grade({ g, benefits, save }) {
  const [f, setF] = useState({ minScore: String(g.minScore), pointRate: String(g.pointRate), slogan: g.slogan || '' })
  const same = Number(f.minScore) === g.minScore && Number(f.pointRate) === g.pointRate && f.slogan === (g.slogan || '')
  return (
    <section className="box">
      <h3>{g.gradeName}<small><Link className="lnk" to={'/admin/members?grade=' + g.gradeCode}>{won(g.members)}명</Link></small></h3>
      <form onSubmit={(e) => { e.preventDefault(); save(g.gradeCode, { minScore: Number(f.minScore), pointRate: Number(f.pointRate), slogan: f.slogan }) }}>
        <label className="fl">최소 점수<input className="in" value={f.minScore && won(Number(f.minScore))} disabled={!save || g.gradeLevel === 1} inputMode="numeric" onChange={(e) => setF({ ...f, minScore: e.target.value.replace(/\D/g, '').slice(0, 9) })} /></label>
        <label className="fl">구매 적립률 (%)<input className="in" value={f.pointRate} disabled={!save} inputMode="decimal" onChange={(e) => setF({ ...f, pointRate: e.target.value.replace(/[^\d.]/g, '').slice(0, 5) })} /></label>
        <label className="fl">소개 문구<input className="in" value={f.slogan} disabled={!save} maxLength={100} onChange={(e) => setF({ ...f, slogan: e.target.value })} /></label>
        {save && <div className="p-acts"><button type="submit" className="btn sm blk" disabled={same || !f.minScore || f.pointRate === '' || Number.isNaN(Number(f.pointRate))}>저장</button></div>}
      </form>
      <h4 className="ad-h4">혜택</h4>
      <ul className="ad-bene">{benefits.map((b, i) => <li key={i}><span>{b.benefitName}</span>{b.title}{b.description && <small>{b.description}</small>}</li>)}</ul>
      <p className="sub">마지막 수정 {at(g.updatedAt)}</p>
    </section>
  )
}
