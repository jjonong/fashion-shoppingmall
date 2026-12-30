import { useEffect, useRef, useState } from 'react'
import { api } from '../../api.js'
import Info from '../../components/Info.jsx'
import { show } from '../../components/showField.js'

/** 그 칸이 이 상품에 없을 때 대신 보여 줄 곳 */
const NEAR = { measures: 'stock', colors: 'stock', sizes: 'stock', gender: 'category', itemKind: 'notice', manufacturer: 'notice', madeIn: 'notice', manufacturedYm: 'notice' }

/**
 * 검수 리포트: 규칙으로 찾은 점(항상) + AI가 사진을 보고 찾은 점(검수 대기는 바로, 나머지는 눌러서). 누르면 그 칸으로 감.
 * @param checks 서버의 규칙 결과   @param reason 반려 사유   @param onPick 문장을 사유에 넣고 뺌 (없으면 고를 수 없음)
 */
export default function InspectReport({ code, checks, ai, waiting, reason, onPick }) {
  const [seen, setSeen] = useState(null) // AI의 답
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const asked = useRef(false)
  const alive = useRef(true)
  const ask = async () => {
    setBusy(true)
    setError('')
    try {
      const r = await api(`/admin/products/${code}/ai-check`, { method: 'POST' })
      if (alive.current) setSeen(r)
    } catch (e) {
      if (alive.current) setError(e.message)
    } finally {
      if (alive.current) setBusy(false)
    }
  }
  useEffect(() => {
    alive.current = true
    if (ai && waiting && !asked.current) { asked.current = true; ask() }
    return () => { alive.current = false }
  }, [])

  const real = seen && !seen.demo
  const all = [...checks, ...(real ? seen.checks : [])]
  const count = all.filter((c) => c.warn).length
  const looked = real && [seen.photos > 0 && `사진 ${seen.photos}장`, seen.labels > 0 && `라벨 ${seen.labels}장`].filter(Boolean).join(', ')
  const row = (c, i) => {
    const pick = onPick && c.fix
    return (
      <li key={i} className={c.warn ? undefined : 'ir-i'}>
        {pick ? <input type="checkbox" checked={reason.includes(c.fix)} onChange={(e) => onPick(c.fix, e.target.checked)} aria-label={`반려 사유에 넣기: ${c.title}`} /> : <i aria-hidden="true" />}
        <button type="button" onClick={() => show([c.area, NEAR[c.area]], true)}><b>{c.title}{c.ai && <em>AI</em>}</b>{c.detail && <small>{c.detail}</small>}</button>
      </li>
    )
  }
  return (
    <div className="ir">
      <h3>확인 항목 <strong>{count}</strong> <Info>검증 규칙으로 상품 정보의 일관성을 확인하고 AI로 사진과 라벨을 대조합니다. 항목을 선택하면 해당 위치로 이동하며 체크박스를 선택하면 반려 사유에 내용이 추가됩니다. 분석에서 누락된 사항이 있을 수 있으므로 운영자가 직접 사진을 확인한 후 승인 또는 반려를 결정해 주십시오. 분석에 사용되는 사진과 상품 정보는 외부 AI 서비스(Anthropic)에 전송됩니다.</Info></h3>
      {count === 0 && !busy && <p className="ir-0">{real ? '상품 정보와 사진에서 이상이 감지되지 않았습니다.' : '상품 정보에서 이상이 감지되지 않았습니다.'}</p>}
      <ul>{all.filter((c) => c.warn).map(row)}{all.filter((c) => !c.warn).map(row)}</ul>
      {busy && <p className="ir-w" role="status">AI 사진 분석 중</p>}
      {real && <p className="ir-s">{seen.seen && <>사진에 보이는 상품: <b>{seen.seen}</b><br /></>}{looked ? `AI가 ${looked}을 확인했습니다.` : '분석 가능한 사진이 없어 AI가 텍스트만 검토했습니다.'}</p>}
      {seen?.demo && <div className="ir-d"><p>AI 연습용 예시이며 실제 사진 분석 결과가 아닙니다.</p><ul>{seen.checks.map(row)}</ul></div>}
      {error && <p className="ir-s" role="alert">{error}</p>}
      {ai && !busy && !real && !seen?.demo && <button type="button" className="btn sm" onClick={ask}>{error ? 'AI 재검토' : 'AI 사진 분석'}</button>}
    </div>
  )
}
