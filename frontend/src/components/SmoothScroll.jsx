import { useEffect } from 'react'
import { useLocation } from 'react-router-dom'
import { startSmoothWheel, stopScroll } from '../smoothScroll.js'

/** 부드러운 휠 스크롤 (GSAP). 쇼핑몰·운영자 페이지·브랜드 관리자 센터 모두 (관리자 두 곳은 사용자 요청 2026-12-29에 켬) */
export default function SmoothScroll() {
  const { pathname } = useLocation()
  useEffect(() => startSmoothWheel(), [])
  useEffect(() => stopScroll, [pathname]) // 다른 화면으로 가면 가던 스크롤을 멈춤
  return null
}
