import { createContext, useContext, useEffect, useState } from 'react'
import { api } from './api.js'

// 화면 전체가 같이 쓰는 값: 로그인한 회원(세션), 꼬리말에 쓸 사진 작가 목록
const AppContext = createContext(null)

export function AppProvider({ children }) {
  const [member, setMember] = useState(undefined) // undefined = 아직 모름, null = 로그인 안 함
  const [credits, setCredits] = useState([])

  useEffect(() => {
    api('/me').then((r) => setMember(r.member)).catch(() => setMember(null))
  }, [])

  return (
    <AppContext.Provider value={{ member, setMember, credits, setCredits }}>
      {children}
    </AppContext.Provider>
  )
}

export const useApp = () => useContext(AppContext)

/** 브라우저 탭 제목 */
export function useTitle(title) {
  useEffect(() => {
    document.title = title ? `${title} · FASHION MALL` : 'FASHION MALL'
  }, [title])
}
