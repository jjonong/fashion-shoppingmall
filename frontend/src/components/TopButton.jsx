import { useEffect, useState } from 'react'
import { scrollToTop } from '../smoothScroll.js'

/** 맨 위로 버튼 (상품 목록·메인): 조금이라도 내려간 뒤부터 오른쪽 아래에. 쇼핑 도우미 버튼은 이 버튼 위로 올라감 (chat.css) */
export default function TopButton() {
  const [on, setOn] = useState(null) // null = 아직 나온 적 없음 (사라지는 움직임을 하지 않음)
  useEffect(() => {
    const onScroll = () => setOn((old) => (window.scrollY > 0 ? true : old === null ? null : false))
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])
  return (
    <button type="button" className={'pl-top' + (on ? ' on' : on === false ? ' off' : '')} tabIndex={on ? undefined : -1} onClick={scrollToTop} aria-label="맨 위로" title="맨 위로">
      <svg width="18" height="18" viewBox="0 0 12 12" fill="none" stroke="currentColor" strokeWidth="1.25" aria-hidden="true"><path d="M6 11V1.5M1.5 6 6 1.5 10.5 6" /></svg>
    </button>
  )
}
