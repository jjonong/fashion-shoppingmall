import { useState } from 'react'
import '../styles/category-pick.css'

const split = (c) => (c.path ?? c.name).split(' > ')

/**
 * 카테고리를 1단부터 차례로 고르기. 위를 바꾸면 아래는 비움.
 * items = 코드와 '의류 > 상의 > 니트' 경로(path 또는 name), 메뉴 순서대로.
 * 끝 카테고리만 들어 있으면 끝까지 골라야 onChange(code)에 값이 오고, 모든 단이 들어 있으면 어느 단에서 멈춰도 됨(first = 1단을 고르기 전 문구)
 * 3단까지는 칸을 늘 두고 아직 고를 수 없으면 흐리게(고를 때 옆 칸이 밀리지 않게), 4단은 고를 것이 있을 때만 보임 (사용자 요청 2026-12-30)
 */
export default function CategoryPick({ items, value, onChange, first, className = '', label = '카테고리' }) {
  const [half, setHalf] = useState([]) // 끝까지 고르기 전에 고른 데까지
  const paths = items.map(split)
  const own = value ? items.findIndex((c) => c.code === value) : -1
  const at = own >= 0 ? paths[own] : value ? [] : half
  const count = Math.max(1, ...paths.map((p) => p.length))
  const pick = (i, name) => {
    const next = [...at.slice(0, i), ...(name ? [name] : [])]
    const code = items[paths.findIndex((p) => p.length === next.length && p.every((n, k) => n === next[k]))]?.code || ''
    setHalf(code ? [] : next)
    onChange(code)
  }
  return (
    <div className={'cat-pick ' + className} style={{ '--n': count }} data-n={count} role="group" aria-label={label}>
      <div>
        {Array.from({ length: count }, (_, i) => {
          const names = i > at.length ? [] : [...new Set(paths.filter((p) => p.length > i && at.slice(0, i).every((n, k) => n === p[k])).map((p) => p[i]))]
          if (i > 2 && !names.length) return null
          const empty = !names.length ? (i === at.length && own >= 0 ? `${i + 1}단 없음` : `${i + 1}단`) : !first ? `${i + 1}단 선택` : i ? `${at[i - 1]} 전체` : first
          return (
            <select key={i} className="p-brand" value={at[i] ?? ''} disabled={!names.length} onChange={(e) => pick(i, e.target.value)} aria-label={`${label} ${i + 1}단`}>
              <option value="">{empty}</option>
              {names.map((n) => <option key={n} value={n}>{n}</option>)}
            </select>
          )
        })}
      </div>
    </div>
  )
}
