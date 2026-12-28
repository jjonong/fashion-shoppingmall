import { useEffect, useState } from 'react'
import { api } from '../api.js'

/** AI 리뷰 요약 (리뷰가 적거나 AI가 꺼져 있으면 아무것도 보이지 않음). 리뷰 칸이 화면에 가까워질 때 부름 */
export default function ReviewSummary({ productCode, reviewCount }) {
  const [data, setData] = useState(null)
  const [box, setBox] = useState(null)

  useEffect(() => {
    setData(null)
    if (!box || reviewCount < 3) return undefined
    let alive = true
    const io = new IntersectionObserver((es) => {
      if (!es.some((e) => e.isIntersecting)) return
      io.disconnect()
      api(`/products/${productCode}/review-summary`).then((r) => alive && setData(r.summary)).catch(() => {})
    }, { rootMargin: '600px' })
    io.observe(box)
    return () => { alive = false; io.disconnect() }
  }, [productCode, reviewCount, box])

  return (
    <div ref={setBox}>
      {data && (
        <div className="rs-box">
          <p className="rs-h"><b>AI 리뷰 요약</b><span>리뷰 {data.count}개를 읽고 정리했습니다</span></p>
          <p className="rs-tx">{data.summary}</p>
          <dl className="rs-li">
            {data.good.length > 0 && <div><dt>좋았던 점</dt><dd>{data.good.join(' · ')}</dd></div>}
            {data.care.length > 0 && <div><dt>참고할 점</dt><dd>{data.care.join(' · ')}</dd></div>}
          </dl>
        </div>
      )}
    </div>
  )
}
