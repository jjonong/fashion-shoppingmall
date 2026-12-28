import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, won } from '../api.js'
import { useApp } from '../AppContext.jsx'
import { RECENT_EVENT, clearRecent, recentCodes, removeRecent } from '../recent.js'

const SHOW = 6 // 보여 주는 최근 본 상품 수
const WIDE = '(min-width:1200px)' // 오른쪽 여백이 있는 폭 (list.css와 같음)

// 같은 상품들이면 다시 묻지 않음 (목록 안에서 옮겨 다닐 때)
const answers = new Map()
function ask(path, codes) {
  const key = path + codes
  if (!answers.has(key)) {
    answers.set(key, api(path, { method: 'POST', body: { codes } }).catch((e) => { answers.delete(key); throw e }))
    setTimeout(() => answers.delete(key), 10 * 60 * 1000)
  }
  return answers.get(key)
}

const Pic = ({ p }) => <span className="rc-im" style={{ background: p.bgColor }}><img src={p.imageUrl} alt="" loading="lazy" /></span>

/** 오른쪽 리모컨 (상품 목록·검색 결과): 최근 본 상품 + 그 상품들로 고른 추천. 여백이 없는 1200px 미만에서는 부르지도 않음 */
export default function RecentPanel() {
  const { setSideCredits } = useApp()
  const [wide, setWide] = useState(() => window.matchMedia(WIDE).matches)
  const [codes, setCodes] = useState(recentCodes)
  const [recent, setRecent] = useState([])
  const [picks, setPicks] = useState(null) // null = 고르는 중
  const [credits, setCredits] = useState([[], []])
  const key = codes.join()

  useEffect(() => {
    const m = window.matchMedia(WIDE)
    const onWide = () => setWide(m.matches)
    const sync = () => setCodes(recentCodes())
    m.addEventListener('change', onWide)
    window.addEventListener(RECENT_EVENT, sync)
    window.addEventListener('storage', sync) // 다른 탭
    return () => { m.removeEventListener('change', onWide); window.removeEventListener(RECENT_EVENT, sync); window.removeEventListener('storage', sync) }
  }, [])

  useEffect(() => {
    if (!wide) return undefined
    let live = true
    const list = key ? key.split(',') : []
    setPicks(null)
    if (list.length === 0) setRecent([])
    else ask('/recent', list).then((r) => { if (live) { setRecent(r.data.slice(0, SHOW)); setCredits((c) => [r.photoCredits, c[1]]) } }).catch(() => live && setRecent([]))
    ask('/recent/picks', list).then((r) => { if (live) { setPicks(r.data); setCredits((c) => [c[0], r.photoCredits]) } }).catch(() => live && setPicks({ ai: false, items: [] }))
    return () => { live = false }
  }, [wide, key])

  // 꼬리말 사진 작가
  useEffect(() => { setSideCredits(credits.flat()) }, [credits, setSideCredits])
  useEffect(() => () => setSideCredits([]), [setSideCredits])

  if (!wide || (recent.length === 0 && picks?.items.length === 0)) return null
  return (
    <aside className="rc" aria-label="최근 본 상품과 추천">
      <div className="rc-box">
        {recent.length > 0 && (
          <section>
            <div className="rc-h"><b>최근 본 상품</b><button type="button" className="pl-reset" onClick={clearRecent}>전체 삭제</button></div>
            <ul className="rc-seen">{recent.map((p) => (
              <li key={p.productCode}>
                <Link to={`/products/${p.productCode}`} title={p.productName} aria-label={p.productName}><Pic p={p} /></Link>
                <button type="button" onClick={() => removeRecent(p.productCode)} aria-label={`${p.productName} 최근 본 상품에서 삭제`}>✕</button>
              </li>
            ))}</ul>
          </section>
        )}
        {picks?.items.length !== 0 && (
          <section aria-busy={!picks}>
            <div className="rc-h"><b>{recent.length === 0 ? '인기 상품' : picks && !picks.ai ? '추천 상품' : <><i>AI</i> 추천</>}</b></div>
            {picks
              ? <ul className="rc-picks">{picks.items.map(({ product: p, reason }) => (
                <li key={p.productCode}><Link to={`/products/${p.productCode}`}>
                  <Pic p={p} />
                  <span className="rc-t">
                    <small>{p.brandNameEn}</small>
                    <span className="rc-n">{p.productName}</span>
                    <b>{won(p.salePrice)}</b>
                  </span>
                  {reason && <em>{reason}</em>}
                </Link></li>
              ))}</ul>
              : <ul className="rc-picks rc-wait" aria-label="추천을 고르고 있습니다">{[1, 2, 3].map((n) => <li key={n}><span className="rc-im" /><span className="rc-t"><i /><i /><i /></span></li>)}</ul>}
          </section>
        )}
      </div>
    </aside>
  )
}
