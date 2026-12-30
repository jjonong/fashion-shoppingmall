import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { useApp, useTitle } from '../AppContext.jsx'
import PickGrid from '../components/PickGrid.jsx'

const GENDERS = [[null, '전체'], ['WOMEN', '여성'], ['MEN', '남성']]
const WISHES = ['출근할 때 입기 좋은 것', '20만 원 이하 선물', '가방이나 신발 위주로']
const same = (a, b) => a.length === b.length && a.every((x) => b.includes(x))

/** 취향 추천: 고른 스타일이 비슷한 고객들이 많이 찾는 상품. 회원은 저장해 둔 취향으로 바로, 비회원은 골라서 */
export default function Taste() {
  const { member } = useApp()
  const [form, setForm] = useState(null)
  const [styles, setStyles] = useState([])
  const [gender, setGender] = useState(null)
  const [wish, setWish] = useState('')
  const [result, setResult] = useState(null) // { ai, message, items, names }
  const [waiting, setWaiting] = useState(false)
  const [msg, setMsg] = useState(null)
  const turn = useRef(0)
  const memberId = member?.memberId
  const known = member !== undefined
  useTitle('취향 추천')

  const find = async (codes, g, request, list = form.styles) => {
    const n = ++turn.current
    setWaiting(true)
    setMsg(null)
    try {
      const r = await api('/taste', { method: 'POST', body: { styles: codes, gender: g, request } })
      if (n === turn.current) setResult({ ...r.data, names: list.filter((s) => codes.includes(s.code)).map((s) => s.name) })
    } catch (e) {
      if (n === turn.current) setMsg({ ok: false, text: e.message })
    } finally {
      if (n === turn.current) setWaiting(false)
    }
  }

  // 로그인 상태를 알고 나서 (로그인하면 저장해 둔 취향으로 바로 추천)
  useEffect(() => {
    if (!known) return undefined
    let alive = true
    api('/taste').then((f) => {
      if (!alive) return
      setForm(f)
      setStyles(f.mine)
      setResult(null)
      if (f.mine.length > 0) find(f.mine, null, null, f.styles)
    }).catch((e) => alive && setMsg({ ok: false, text: e.message }))
    return () => { alive = false; turn.current++ }
  }, [known, memberId]) // eslint-disable-line react-hooks/exhaustive-deps

  const toggle = (code) => {
    setMsg(null)
    if (styles.includes(code)) setStyles(styles.filter((s) => s !== code))
    else if (styles.length >= form.max) setMsg({ ok: false, text: `스타일은 최대 ${form.max}개까지 선택할 수 있습니다. 다른 스타일을 선택하려면 기존 선택을 해제해 주세요.` })
    else setStyles([...styles, code])
  }
  const save = async () => {
    try {
      const r = await api('/my/styles', { method: 'POST', body: { styles } })
      setForm({ ...form, mine: r.mine })
      setMsg({ ok: true, text: r.mine.length > 0 ? '내 취향으로 저장했습니다.' : '저장한 취향을 지웠습니다.' })
    } catch (e) {
      setMsg({ ok: false, text: e.message })
    }
  }

  return (
    <div className="wrap ts">
      <h2 className="pt">취향 추천</h2>
      <p className="ts-lead">좋아하는 스타일을 선택해 주세요.<br />취향이 비슷한 고객이 많이 찜하거나 구매한 상품을 추천해 드려요.</p>
      {form && (
        <form className="ts-form" onSubmit={(e) => { e.preventDefault(); if (styles.length > 0 && !waiting) find(styles, gender, wish.trim() || null) }}>
          <div className="ts-l"><b>스타일 <small>{styles.length} / {form.max}</small></b>
            <div className="ts-chips">{form.styles.map((s) => <button key={s.code} type="button" className={'chip' + (styles.includes(s.code) ? ' on' : '')} aria-pressed={styles.includes(s.code)} onClick={() => toggle(s.code)}>{s.name}</button>)}
              {member && !same(styles, form.mine) && <button type="button" className="ts-save" onClick={save}>{styles.length > 0 ? '내 취향으로 저장' : '저장한 취향 삭제'}</button>}
            </div>
          </div>
          <div className="ts-l"><b>성별</b>
            <div className="ts-chips">{GENDERS.map(([code, name]) => <button key={name} type="button" className={'chip' + (gender === code ? ' on' : '')} aria-pressed={gender === code} onClick={() => setGender(code)}>{name}</button>)}</div>
          </div>
          {form.ai && <div className="ts-l"><b>추천 조건</b>
            <div className="ts-wish">
              <input className="in" value={wish} maxLength={form.maxRequest} onChange={(e) => setWish(e.target.value)} placeholder="선택 · 예: 겨울 출근룩, 30만 원 이하" aria-label="추천 조건" />
              <div className="ts-chips">{WISHES.map((w) => <button key={w} type="button" className="ts-ex" onClick={() => setWish(w)}>{w}</button>)}</div>
            </div>
          </div>}
          <div className="ts-go"><button type="submit" className="btn blk" disabled={styles.length === 0 || waiting}>{waiting ? '찾는 중…' : '추천받기'}</button>
            {form.ai && <small>선택한 스타일과 추천 조건은 외부 AI 서비스(Anthropic)에 전달됩니다.<br />개인정보는 입력하지 마세요.</small>}</div>
        </form>
      )}
      {msg && <p className={'ts-msg' + (msg.ok ? '' : ' err')} role="status">{msg.text}</p>}
      {form && !member && <p className="ts-note"><Link to="/login?redirect=/taste">로그인</Link>하면 선택한 스타일을 저장하고 다음에도 바로 확인할 수 있습니다.</p>}

      {(waiting || result) && (
        <section className="ts-res" aria-live="polite">
          {!waiting && <div className="ts-hd">
            <h3>{result.names.join(' · ')} 취향 고객이 많이 찾는 상품{result.ai && <small>AI 추천 상품</small>}</h3>
            {result.message && <p>{result.message}</p>}
          </div>}
          {waiting && <div className="ts-hd"><h3>취향에 맞는 상품을 찾고 있어요</h3></div>}
          {!waiting && result.items.length === 0
            ? <p className="pk-none">조건에 맞는 상품이 없습니다.<br />스타일이나 추천 조건을 변경해 보세요.</p>
            : <PickGrid items={waiting ? null : result.items} wait={8} />}
        </section>
      )}
    </div>
  )
}
