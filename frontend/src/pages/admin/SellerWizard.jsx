import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api.js'
import { BRAND, BrandFields, Bad, MASTER, PolicyFields, SELLER, SellerFields, Text } from './AdminSellerForm.jsx'
import { TempPassword } from './TempPassword.jsx'
import Info from '../../components/Info.jsx'
import { openDialog } from '../../components/openDialog.js'
import { useAdmin } from './AdminApp.jsx'
import { draftName, dropDraft, saveDraft, sellerDrafts } from './sellerDrafts.js'

const ID = /^[a-z0-9][a-z0-9-]{2,28}[a-z0-9]$/
const PHONE = /^[0-9][0-9-]{6,18}[0-9]$/
const MAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const day = (years) => { const d = new Date(); d.setFullYear(d.getFullYear() + years); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}` }

const need = (v) => !String(v).trim() && '입력해 주십시오.'
const id = (v) => need(v) || (!ID.test(v.trim()) && '영문 소문자·숫자·하이픈 4~30자로 입력해 주십시오.')
const phone = (v) => need(v) || (!PHONE.test(v.trim()) && '숫자와 하이픈으로 입력해 주십시오.')
const mail = (v) => need(v) || (!MAIL.test(v.trim()) && '이메일을 확인해 주십시오.')
const zip = (v) => !v && '주소를 검색해 주십시오.'
const fee = (v) => (v === '' || v > 100000) && '0원~100,000원으로 입력해 주십시오.'

/** 단계마다 볼 칸과 규칙. 서버(AdminSellerRegisterService)와 같은 규칙이고, 마지막 확인은 서버가 함 */
const STEPS = [
  { name: '입점사', rules: {
    sellerId: id, sellerName: need, ceoName: need, bizRegNo: (v) => need(v) || (!/^\d{10}$/.test(v.replace(/[\s-]/g, '')) && '숫자 10자리로 입력해 주십시오.'), bizZipcode: zip, csPhone: phone, csEmail: mail,
    contractStartDate: (v) => !v ? '날짜를 선택해 주십시오.' : (v < day(-1) || v > day(1)) && '오늘을 기준으로 전후 1년 이내로 지정해 주십시오.',
    rate: (v) => need(v) || (!(/^\d+(\.\d{1,2})?$/.test(v) && Number(v) <= 100) && '0~100, 소수 둘째 자리까지 입력해 주십시오.'),
  } },
  { name: '첫 브랜드', rules: { brandId: id, brandNameEn: (v) => need(v) || (!/^[\x20-\x7E]*[A-Za-z0-9][\x20-\x7E]*$/.test(v.trim()) && '영문·숫자로 입력해 주십시오.'), brandNameKo: need, asManagerName: need, asPhone: phone, qualityWarranty: need } },
  { name: '배송 정책', rules: {
    baseShippingFee: fee, freeShippingMinAmount: (v) => v !== '' && v > 10000000 && '10,000,000원까지 적을 수 있습니다.', jejuExtraFee: fee, remoteExtraFee: fee, returnShippingFee: fee, exchangeShippingFee: fee, returnZipcode: zip,
  } },
  { name: '대표 관리자', rules: { brandUserId: (v) => need(v) || (!/^[a-z][a-z0-9_]{3,19}$/.test(v.trim().toLowerCase()) && '영문 소문자로 시작하는 영문 소문자·숫자·밑줄 4~20자로 입력해 주십시오.'), name: need, email: mail, phone: (v) => need(v) || (!/^01[016789]\d{7,8}$/.test(v.replace(/\D/g, '')) && '휴대폰 번호를 확인해 주십시오.') } },
]
// 서버만 아는 것(이미 쓰는 값)은 등록할 때 알게 되므로, 그 칸이 있는 단계로 데려감
const SERVER = [['사업자등록번호', 'bizRegNo'], ['입점사 아이디', 'sellerId'], ['브랜드 영문명', 'brandNameEn'], ['브랜드 아이디', 'brandId'], ['대표 관리자 이메일', 'email'], ['대표 관리자 아이디', 'brandUserId'], ['계약 시작일', 'contractStartDate']]

// 임시저장 (sellerDrafts.js). 대표 관리자 휴대폰 번호는 DB에도 암호화해 두는 값이라 남기지 않음
const only = (o, v) => Object.fromEntries(Object.keys(o).map((k) => [k, typeof v?.[k] === typeof o[k] || (typeof o[k] === 'number' && v?.[k] === '') ? v[k] : o[k]]))
const read = (d) => ({ ...d, step: Math.min(STEPS.length - 1, Math.max(0, Math.trunc(d.step) || 0)), s: only(SELLER, d.s), b: only(BRAND, d.b), m: { ...only(MASTER, d.m), phone: '' }, rate: typeof d.rate === 'string' ? d.rate : '' })
const clock = (at) => new Date(at).toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit', hour12: false })

const check = (step, all) => Object.fromEntries(Object.entries(STEPS[step].rules).map(([k, f]) => [k, f(all[k] ?? '')]).filter(([, m]) => m))

/**
 * 신규 입점 등록 팝업 (입점사 조회 위에). 네 단계로 나눠 적고 마지막에 한 번에 등록.
 * 쓰던 것이 있으면 바깥을 눌러도 닫히지 않고 X·Esc는 한 번 물어봄. 임시 비밀번호는 한 번만 나오므로 그 화면은 버튼으로만 닫힘.
 * 적는 대로 임시저장되고, 임시저장 목록에서 골라 이어서 씀. 등록하거나 지우면 없어짐.
 * @param list 임시저장 목록을 연 채로
 * @param onDone 등록된 입점사 아이디를 알림 (목록을 새로 부름)
 */
export default function SellerWizard({ list, onClose, onDone }) {
  const { adminId } = useAdmin().user
  const [drafts, setDrafts] = useState(() => sellerDrafts(adminId))
  const [picking, setPicking] = useState(!!list && drafts.length > 0) // 임시저장 목록이 열려 있는지
  const [sure, setSure] = useState(null) // 한 번 더 누르면 지울 임시저장
  const cur = useRef(null) // 지금 쓰는 것의 임시저장 번호
  const [kept, setKept] = useState(null) // 마지막으로 임시저장한 때 (false = 저장소를 못 씀)
  const [s, setS] = useState(SELLER)
  const [b, setB] = useState(BRAND)
  const [m, setM] = useState(MASTER)
  const [rate, setRate] = useState('')
  const [step, setStep] = useState(0)
  const [far, setFar] = useState(0) // 가 본 단계까지는 눌러서 오갈 수 있음
  const [bad, setBad] = useState({})
  const [msg, setMsg] = useState(null)
  const [busy, setBusy] = useState(false)
  const [asking, setAsking] = useState(false)
  const [issued, setIssued] = useState(null)
  const box = useRef(null)
  const main = useRef(null)
  const last = useRef(null) // 그만둘지 질문하기 전에 있던 칸
  const down = useRef(false) // 칸에서 글자를 끌어 고르다 바깥에서 놓은 것은 바깥을 누른 것이 아님
  const all = { ...s, ...b, ...m, rate }
  const dirty = [[s, SELLER], [b, BRAND], [m, MASTER]].some(([v, o]) => Object.keys(o).some((k) => v[k] !== o[k])) || rate !== ''
  const hold = !issued && dirty
  const others = drafts.filter((d) => d.id !== cur.current).map(read)

  useEffect(() => openDialog(box.current), [])
  // 단계가 바뀌면 맨 위부터, 첫 칸에 커서 (틀린 칸이 있으면 그 칸)
  useEffect(() => {
    if (picking) box.current.querySelector('.nsw-dl li button')?.focus()
    if (issued || asking || picking) return
    main.current.scrollTop = 0
    const wrong = main.current.querySelector('[aria-invalid=true]')
    const el = wrong || (matchMedia('(pointer:fine)').matches && main.current.querySelector('input,select'))
    if (el) el.focus()
  }, [step, issued, picking]) // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => {
    if (!issued) return undefined
    const stay = (e) => e.preventDefault()
    window.addEventListener('beforeunload', stay)
    return () => window.removeEventListener('beforeunload', stay)
  }, [issued])
  const save = () => {
    cur.current ||= crypto.randomUUID()
    const ok = saveDraft(adminId, { id: cur.current, at: Date.now(), step, s, b, m: { ...m, phone: '' }, rate })
    setKept(ok ? Date.now() : false)
    setDrafts(sellerDrafts(adminId))
  }
  useEffect(() => { if (hold) save() }, [s, b, m, rate, step]) // eslint-disable-line react-hooks/exhaustive-deps
  const resume = (d) => { cur.current = d.id; setS(d.s); setB(d.b); setM(d.m); setRate(d.rate); setStep(d.step); setFar(d.step); setBad({}); setMsg(null); setKept(d.at); setPicking(false) }
  const erase = (id) => {
    if (sure !== id) { setSure(id); return }
    dropDraft(adminId, id)
    const rest = sellerDrafts(adminId)
    setDrafts(rest)
    setSure(null)
    if (!rest.some((d) => d.id !== cur.current)) setPicking(false)
  }

  useEffect(() => { if (!asking && last.current) { last.current.focus(); last.current = null } }, [asking])

  const nudge = () => { if (!matchMedia('(prefers-reduced-motion:reduce)').matches) box.current.animate([{ scale: 1 }, { scale: 1.012 }, { scale: 1 }], { duration: 260, easing: 'ease-out' }) }
  const ask = () => {
    if (busy) return
    if (issued) nudge()
    else if (picking) { setPicking(false); setSure(null) }
    else if (dirty) { last.current = document.activeElement; setAsking(true) }
    else onClose()
  }
  const now = useRef(null)
  useEffect(() => { now.current = () => (asking ? setAsking(false) : ask()) })
  useEffect(() => {
    // 브라우저가 Esc로 바로 닫지 않게 먼저 받음. 설명 창(Info)이 열려 있으면 그것만 닫힘
    const key = (e) => {
      if (e.key !== 'Escape' || e.isComposing) return
      const tip = box.current.querySelector('.inf-tip')
      e.preventDefault()
      if (!tip) now.current()
    }
    window.addEventListener('keydown', key, true)
    return () => window.removeEventListener('keydown', key, true)
  }, [])

  const show = (n, wrong = {}, text = null) => { setBad(wrong); setMsg(text); setStep(n); setFar((f) => Math.max(f, n)) }
  const point = (wrong) => { setBad(wrong); setMsg(null); requestAnimationFrame(() => main.current?.querySelector('[aria-invalid=true]')?.focus()) }
  const submit = async (e) => {
    e.preventDefault()
    if (busy) return
    const wrong = check(step, all)
    if (Object.keys(wrong).length) return point(wrong)
    if (step < STEPS.length - 1) {
      api('/admin/me').catch(() => {}) // 적는 동안은 서버가 쓰지 않는 것으로 쳐서, 넘길 때마다 자동 로그아웃 시간을 되돌림
      return show(step + 1)
    }
    const first = STEPS.findIndex((_, n) => Object.keys(check(n, all)).length)
    if (first >= 0) return show(first, check(first, all))
    setBusy(true)
    setMsg(null)
    try {
      const d = await api('/admin/sellers', { method: 'POST', body: { seller: s, commissionRate: rate, brand: { ...b, freeShippingMinAmount: b.freeShippingMinAmount || null }, master: m } })
      if (cur.current) dropDraft(adminId, cur.current)
      setIssued(d)
      onDone(s.sellerId.trim())
    } catch (err) {
      const k = SERVER.find(([t]) => err.message.includes(t))?.[1]
      const at = k ? STEPS.findIndex((x) => k in x.rules) : -1
      if (at < 0) setMsg(err.message)
      else if (at === step) point({ [k]: err.message })
      else show(at, { [k]: err.message })
    } finally { setBusy(false) }
    return undefined
  }
  // 고친 칸의 안내는 바로 지움
  const edit = (set) => (v) => { set(v); setMsg(null); if (Object.keys(bad).length) setBad((x) => { const next = typeof v === 'function' ? v(all) : v; return Object.fromEntries(Object.entries(x).filter(([k]) => !(k in next) || next[k] === all[k])) }) }
  const jump = (n) => { if (n < step) show(n); else { const wrong = check(step, all); if (Object.keys(wrong).length) point(wrong); else show(n) } }

  return (
    <dialog ref={box} className="nsw" aria-labelledby="nsw-t" closedby="none" onCancel={(e) => e.preventDefault()}
      onPointerDown={(e) => { down.current = e.target === e.currentTarget }} onClick={(e) => { if (e.target === e.currentTarget && down.current && !asking && !picking && !busy) { if (hold || issued) nudge(); else onClose() } }}>
      {issued ? (
        <div className="nsw-in nsw-ok">
          <svg viewBox="0 0 48 48" aria-hidden="true"><circle cx="24" cy="24" r="22" /><path d="M15 25l6 6 12-13" /></svg>
          <h2 id="nsw-t">{s.sellerName.trim()} 입점 등록 완료</h2>
          <TempPassword issued={issued} />
          <p className="sub">브랜드는 현재 비공개 상태입니다. 상품 등록 및 검수 완료 후 입점사 화면에서 운영을 시작해 주십시오. 정산 계좌도 입점사 화면에서 등록합니다.</p>
          <div className="nsw-f"><Link className="btn" to={`/admin/sellers/${s.sellerId.trim()}`}>입점사 보기</Link><button type="button" className="btn blk" onClick={onClose} autoFocus>확인</button></div>
        </div>
      ) : (
        <form className="nsw-in p-form ad-reg" onSubmit={submit} noValidate inert={asking || picking}>
          <header>
            <h2 id="nsw-t">신규 입점 등록</h2>
            <button type="button" className="nsw-x" onClick={ask} aria-label="닫기"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg></button>
            <ol style={{ '--n': step / (STEPS.length - 1) }}>
              {STEPS.map((x, n) => (
                <li key={x.name} className={n === step ? 'on' : n < step || n <= far ? 'past' : ''} aria-current={n === step ? 'step' : undefined}>
                  <button type="button" disabled={n === step || n > far || busy} onClick={() => jump(n)}>
                    <i>{n < step ? <svg viewBox="0 0 16 16" aria-hidden="true"><path d="M3.5 8.5l3 3 6-7" /></svg> : n + 1}</i><span>{x.name}</span>
                  </button>
                </li>
              ))}
            </ol>
          </header>
          <main ref={main}>
            <Bad.Provider value={bad}>
              <table key={step} className="tb kv"><tbody>
                {step === 0 && <SellerFields s={s} setS={edit(setS)} onError={setMsg} rate={rate} setRate={(v) => { setRate(v); setBad(({ rate: _, ...x }) => x) }} isNew />}
                {step === 1 && <BrandFields b={b} setB={edit(setB)} isNew />}
                {step === 2 && <PolicyFields b={b} setB={edit(setB)} onError={setMsg} />}
                {step === 3 && <MasterFields m={m} setM={edit(setM)} />}
              </tbody></table>
            </Bad.Provider>
            {step === 3 && <p className="nsw-note">브랜드 관리자 센터에 로그인할 계정 <Info>등록 완료 시 임시 비밀번호가 한 번만 표시됩니다.</Info></p>}
          </main>
          <div className="nsw-f">
            {!msg && (hold || others.length > 0) && <p className="nsw-kept">{hold && <button type="button" className="btn" onClick={save}>임시저장</button>}{others.length > 0 && <button type="button" className="btn" onClick={() => setPicking(true)} disabled={busy}>임시저장 목록 <b>{others.length}</b></button>}<span role="status">{kept ? `${clock(kept)} 저장됨` : kept === false ? '이 브라우저에는 저장할 수 없습니다.' : ''}</span></p>}
            {msg && <p className="pp-warn" role="alert">{msg}</p>}
            {step > 0 && <button type="button" className="btn" onClick={() => show(step - 1)} disabled={busy}>이전</button>}
            <button type="submit" className="btn blk" disabled={busy}>{step < STEPS.length - 1 ? '다음' : busy ? '등록하는 중' : '입점 등록'}</button>
          </div>
        </form>
      )}
      {asking && (
        <div className="nsw-ask" role="alertdialog" aria-labelledby="nsw-a">
          <div><p id="nsw-a"><b>등록을 중단하시겠습니까?</b>{kept ? <>임시 저장 후 7일 이내에 작성을 재개할 수 있습니다.<br />대표 관리자 휴대폰 번호는 저장하지 않습니다.</> : '입력한 내용이 삭제됩니다.'}</p>
            <div className="nsw-f"><button type="button" className="btn" onClick={() => { if (cur.current) dropDraft(adminId, cur.current); onClose() }}>삭제 후 닫기</button>{kept && <button type="button" className="btn" onClick={() => { save(); onClose() }}>임시저장하고 닫기</button>}<button type="button" className="btn blk" onClick={() => setAsking(false)} autoFocus>작성 계속</button></div></div>
        </div>
      )}
      {picking && (
        <div className="nsw-ask" role="dialog" aria-labelledby="nsw-d">
          <div className="nsw-dl">
            <h3 id="nsw-d">임시저장 목록 <Info>현재 브라우저에만 저장되며 마지막 작성일로부터 7일 후 삭제됩니다. 대표 관리자 휴대폰 번호는 저장하지 않습니다.</Info></h3>
            <ul>
              {others.map((d) => (
                <li key={d.id}>
                  <div><b>{draftName(d)}</b><small>{d.step + 1}/{STEPS.length} {STEPS[d.step].name} · {new Date(d.at).toLocaleDateString('ko-KR', { month: 'long', day: 'numeric' })} {clock(d.at)}</small></div>
                  <button type="button" className="btn sm" onClick={() => resume(d)}>작성 재개</button>
                  <button type="button" className={'btn sm' + (sure === d.id ? ' sure' : '')} onClick={() => erase(d.id)} onBlur={() => setSure(null)}>{sure === d.id ? '삭제 확인' : '삭제'}</button>
                </li>
              ))}
            </ul>
            <div className="nsw-f"><button type="button" className="btn blk" onClick={() => { setPicking(false); setSure(null) }}>{hold ? '작성 계속' : '새로 작성'}</button></div>
          </div>
        </div>
      )}
    </dialog>
  )
}

function MasterFields({ m, setM }) {
  return (
    <>
      <Text l="아이디" v={m} k="brandUserId" set={setM} max={20} hint="영문 소문자로 시작, 영문 소문자·숫자·밑줄 4~20자" must />
      <Text l="이름" v={m} k="name" set={setM} max={50} must />
      <Text l="이메일" v={m} k="email" set={setM} max={100} must />
      <Text l="휴대폰 번호" v={m} k="phone" set={setM} max={13} hint="로그인할 때 인증번호를 받을 번호" must />
    </>
  )
}
