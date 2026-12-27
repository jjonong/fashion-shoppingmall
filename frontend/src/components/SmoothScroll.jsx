import { useEffect } from 'react'
import { useLocation } from 'react-router-dom'
import { startSmoothWheel, stopScroll } from '../smoothScroll.js'

/** 쇼핑몰 화면의 부드러운 휠 스크롤 (브랜드 관리자 센터·운영자 페이지는 일하는 화면이라 뺌) */
export default function SmoothScroll() {
  const { pathname } = useLocation()
  const on = !/^\/(partner|admin)(\/|$)/.test(pathname)
  useEffect(() => (on ? startSmoothWheel() : undefined), [on])
  useEffect(() => stopScroll, [pathname]) // 다른 화면으로 가면 가던 스크롤을 멈춤
  return null
}
