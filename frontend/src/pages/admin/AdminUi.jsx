import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api, won } from '../../api.js'
import Cols from '../../components/Cols.jsx'

/** 상태 탭 (개수 포함). items = [[값, 이름, 개수]] 개수가 없으면 이름만 */
export function Tabs({ items, value, onChange, label }) {
  return (
    <div className="ad-tabs" role="group" aria-label={label}>
      {items.map(([v, name, n]) => (
        <button key={v} type="button" className={value === v ? 'on' : undefined} aria-pressed={value === v} onClick={() => onChange(v)}>{name}{n !== undefined && <b>{won(n)}</b>}</button>
      ))}
    </div>
  )
}

/** 표 위 한 줄: 왼쪽 "검색 N건", 오른쪽 거르기와 찾기 */
export function ListBar({ total, unit = '건', q, onSearch, placeholder, maxLength = 50, children }) {
  const [text, setText] = useState(q || '')
  useEffect(() => { setText(q || '') }, [q])
  return (
    <div className="ad-lb">
      <p>{total === undefined ? '' : <>검색 <b>{won(total)}</b>{unit}</>}</p>
      <div className="ad-lb-r">
        {children}
        {onSearch && (
          <form className="p-search ad-find" role="search" onSubmit={(e) => { e.preventDefault(); onSearch(text.trim()) }}>
            <input className="in sm" value={text} maxLength={maxLength} onChange={(e) => setText(e.target.value)} placeholder={placeholder} aria-label={placeholder} autoComplete="off" />
            <button type="submit" className="btn sm">찾기</button>
          </form>
        )}
      </div>
    </div>
  )
}

export function Pick({ value, onChange, label, all, items }) {
  return (
    <select className="p-brand" value={value} onChange={(e) => onChange(e.target.value)} aria-label={label}>
      {all && <option value="">{all}</option>}
      {items?.map((x) => <option key={x.code} value={x.code}>{x.name}</option>)}
    </select>
  )
}

/** 주소의 거르기 값과 그 조건으로 받은 목록. 거르기를 바꾸면 첫 쪽부터 */
export function useList(path, keys) {
  const [params, setParams] = useSearchParams()
  const f = Object.fromEntries([...keys, 'page'].map((k) => [k, params.get(k) || '']))
  const query = new URLSearchParams(Object.entries(f).filter(([, v]) => v)).toString()
  const [state, setState] = useState({ data: null, error: null })
  const [again, setAgain] = useState(0)
  useEffect(() => {
    let alive = true
    api(path + (query ? '?' + query : '')).then((data) => alive && setState({ data, error: null })).catch((e) => alive && setState((s) => ({ ...s, error: e.message })))
    return () => { alive = false }
  }, [path, query, again])
  const go = (n) => setParams(Object.fromEntries(Object.entries({ ...f, page: '', ...n }).filter(([, v]) => v)))
  return { ...state, f, go, reload: () => setAgain((n) => n + 1) }
}

export const Thumb = ({ src }) => <div className="thumb sm"><div className="im"><img src={src} alt="" loading="lazy" /></div></div>

/** 표. head = 열 이름들, cols = 칸 너비(Cols.jsx), 행이 없으면 empty 문장 */
export function Table({ head, cols, rows, empty, className = '', children }) {
  return (
    <div className="tb-scroll">
      <table className={'tb p-tb ' + className}>
        {cols && <Cols w={cols} />}
        <thead><tr>{head.map((h, i) => <th key={i}>{h}</th>)}</tr></thead>
        <tbody>{rows.length === 0 ? <tr><td colSpan={head.length} className="sub">{empty}</td></tr> : children}</tbody>
      </table>
    </div>
  )
}

/** 목록의 상태 표시: 점 색은 상태 코드로 (admin-theme.css .st-코드) */
export const State = ({ code, children }) => <span className={'st st-' + code}>{children}</span>
