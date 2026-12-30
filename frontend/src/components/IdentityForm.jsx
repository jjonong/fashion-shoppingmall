import { useEffect, useRef, useState } from 'react'
import { api } from '../api.js'

const left = (n) => `${Math.floor(n / 60)}:${String(n % 60).padStart(2, '0')}`

/**
 * 연습용 휴대폰 본인인증 칸 (이름·생년월일·성별·통신사·휴대폰 → 인증번호). 인증번호는 문자 대신 화면에.
 * @param base API 주소 앞부분 (예: /find → GET /find/identity, POST /find/identity/send)
 * @param onSubmit 인증번호까지 넣은 값(f)을 받아 처리
 */
export default function IdentityForm({ base, submitLabel, onSubmit, busy, note }) {
  const [info, setInfo] = useState(null)
  const [f, setF] = useState({ name: '', birthDate: '', gender: '', carrier: '', phone1: '010', phone2: '', phone3: '', smsCode: '' })
  const [sms, setSms] = useState(null)
  const [n, setN] = useState(0)
  const [error, setError] = useState(null)
  const refs = [useRef(null), useRef(null), useRef(null)]
  useEffect(() => { api(base + '/identity').then((r) => { setInfo(r); if (r.sms) setSms(r.sms) }) }, [base])
  useEffect(() => setN(sms?.leftSeconds ?? 0), [sms])
  useEffect(() => {
    if (n <= 0) return
    const t = setTimeout(() => setN(n - 1), 1000)
    return () => clearTimeout(t)
  }, [n])
  if (!info) return null

  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })
  const digits = (k, max, next) => (e) => {
    const v = e.target.value.replace(/\D/g, '').slice(0, max)
    setF({ ...f, [k]: v })
    if (v.length >= max && next) next.current?.focus()
  }
  const send = async () => {
    setError(null)
    try {
      setSms(await api(base + '/identity/send', { method: 'POST', body: f }))
      setF({ ...f, smsCode: '' })
    } catch (e) {
      setError(e.message)
    }
  }
  const submit = async (e) => {
    e.preventDefault()
    setError(null)
    try {
      await onSubmit(f)
    } catch (err) {
      setError(err.message)
    }
  }
  return (
    <form className="idt-in" onSubmit={submit}>
      {note && <p className="demo-note">{note}</p>}
      {error && <div className="msg err" role="alert">{error}</div>}
      <label className="fl">이름<input className="in" value={f.name} onChange={set('name')} maxLength={20} autoComplete="name" /></label>
      <label className="fl">생년월일<input className="in" type="date" value={f.birthDate} onChange={set('birthDate')} min={info.birthMin} max={info.today} /></label>
      <div className="fl">성별<div className="gender">
        <label><input type="radio" name="idt-gender" value="F" checked={f.gender === 'F'} onChange={set('gender')} /> 여</label>
        <label><input type="radio" name="idt-gender" value="M" checked={f.gender === 'M'} onChange={set('gender')} /> 남</label>
      </div></div>
      <div className="fl">휴대폰 번호<div className="ph">
        <select className="in carrier" value={f.carrier} onChange={set('carrier')} aria-label="통신사"><option value="">통신사</option>
          {info.carriers.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}</select>
        <input ref={refs[0]} className="in num" value={f.phone1} onChange={digits('phone1', 3, refs[1])} inputMode="numeric" aria-label="휴대폰 번호 앞 3자리" /><span>-</span>
        <input ref={refs[1]} className="in num" value={f.phone2} onChange={digits('phone2', 4, refs[2])} inputMode="numeric" aria-label="휴대폰 번호 가운데 4자리" /><span>-</span>
        <input ref={refs[2]} className="in num" value={f.phone3} onChange={digits('phone3', 4)} inputMode="numeric" aria-label="휴대폰 번호 끝 4자리" />
        <button type="button" className="btn sm" onClick={send}>{sms ? '다시 받기' : '인증번호 받기'}</button>
      </div></div>
      {sms && (
        <div className="fl">인증번호<div className="ph">
          <input className="in num code" value={f.smsCode} onChange={digits('smsCode', 6)} inputMode="numeric" placeholder="6자리" autoComplete="one-time-code" />
          <span className="timer">{n > 0 ? left(n) : '시간 초과'}</span></div>
          <small className="demo-code">테스트용 인증번호 <b>{sms.demoCode}</b></small></div>
      )}
      <button type="submit" className="btn blk full" disabled={busy || !sms || f.smsCode.length !== 6}>{submitLabel}</button>
    </form>
  )
}
