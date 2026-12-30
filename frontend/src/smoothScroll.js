import gsap from 'gsap'
import { ScrollToPlugin } from 'gsap/ScrollToPlugin'

// 부드러운 스크롤 (GSAP ScrollTo): 휠을 굴리면 목표 자리까지 미끄러지듯 따라감.
// 진짜 스크롤 위치를 움직이므로 고정 헤더·필터 리모컨(sticky)이 그대로 동작함 (ScrollSmoother는 화면을 transform으로 옮겨 sticky가 풀려서 쓰지 않음)
gsap.registerPlugin(ScrollToPlugin)

const root = document.documentElement
const calm = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches
/** 뒤를 막는 팝업(<dialog> showModal)이 열려 있는지: 코드로 옮기는 스크롤은 overflow:hidden으로 막히지 않음 */
const popup = () => !!document.querySelector('dialog:modal')
let tween = null
let wheelTarget = null // 휠로 가는 중일 때만 목표 자리

// 페이지 단위 스크롤 (메인, 사용자 요청 2026-12-27): 휠 한 번에 다음 구역으로 넘어감.
// 화면보다 긴 구역은 안에서는 휠대로 내려가다가 구역 끝에서 한 번 멈추고, 그다음 휠에 다음 구역으로
let pagesOf = null // 구역 목록 [{ start, end }]을 돌려주는 함수 (start = 구역을 보여 줄 자리, end = 긴 구역의 끝이 보이는 자리)
let snapping = false // 다음 구역으로 넘어가는 중
let hold = false // 넘어간 뒤·구역 끝에 닿은 뒤: 휠이 잠깐 멈출 때까지(트랙패드 관성·계속 굴리는 휠) 더 넘어가지 않음
let lastWheel = 0
const HOLD_GAP = 200 // 휠 사이가 이만큼(ms) 비면 새로 굴린 것으로 봄

/** 이 화면을 페이지 단위로 스크롤함. 돌려주는 함수를 부르면 뗌 */
export function setWheelPages(get) {
  pagesOf = get
  return () => { if (pagesOf === get) { pagesOf = null; hold = false } }
}

export function stopScroll() {
  if (snapping) hold = true
  snapping = false
  tween?.kill()
  tween = null
  wheelTarget = null
  root.style.scrollBehavior = ''
}

function go(y, duration, ease, done) {
  tween?.kill()
  root.style.scrollBehavior = 'auto' // style.css의 scroll-behavior:smooth와 겹치지 않게 움직이는 동안만
  // autoKill: 스크롤바·키보드·화면 이동으로 위치가 바뀌면 바로 멈춤
  tween = gsap.to(window, { duration, ease, scrollTo: { y, autoKill: true, onAutoKill: stopScroll }, onComplete: () => { stopScroll(); done?.() } })
}

/** 정한 자리로 */
export function scrollToY(y) {
  wheelTarget = null
  if (calm()) { stopScroll(); window.scrollTo({ top: y, behavior: 'instant' }); return }
  go(y, 1, 'power3.inOut')
}

/** 요소가 보이는 자리로 (CSS scroll-margin-top만큼 띄움). 가는 동안 사진이 늦게 떠서 자리가 밀렸으면 도착해서 한 번 더 맞춤 */
export function scrollToElement(el) {
  const spot = () => {
    const y = el.getBoundingClientRect().top + window.scrollY - (parseFloat(getComputedStyle(el).scrollMarginTop) || 0)
    return Math.round(Math.min(root.scrollHeight - window.innerHeight, Math.max(0, y)))
  }
  wheelTarget = null
  if (calm()) { stopScroll(); window.scrollTo({ top: spot(), behavior: 'instant' }); return }
  go(spot(), 0.9, 'power3.inOut', () => { if (Math.abs(spot() - window.scrollY) > 4) go(spot(), 0.3, 'power2.out') })
}

/** 맨 위로 (리모컨 TOP 버튼) */
export const scrollToTop = () => scrollToY(0)

/** 화면 끝 안으로 맞추고, 겹치는 구역은 하나로 */
function pagesNow() {
  const max = root.scrollHeight - window.innerHeight
  const fit = (v) => Math.round(Math.min(max, Math.max(0, v)))
  const list = []
  for (const p of pagesOf()) {
    const start = fit(p.start), end = Math.max(start, fit(p.end))
    const last = list[list.length - 1]
    if (last && start <= last.end + 4) last.end = Math.max(last.end, end)
    else list.push({ start, end, label: p.label })
  }
  return list
}

function snapTo(y) {
  if (calm()) { stopScroll(); window.scrollTo({ top: y, behavior: 'instant' }); return }
  wheelTarget = null
  go(y, 1, 'power3.inOut')
  snapping = true
}

/** 지금 구역 (오른쪽 구역 표시): { pages, at } 또는 페이지 단위가 아니면 null */
export function pageState() {
  if (!pagesOf) return null
  const pages = pagesNow()
  const y = window.scrollY
  let at = pages.findIndex((p) => y >= p.start - 4 && y <= p.end + 4)
  if (at < 0) at = Math.max(0, pages.findLastIndex((p) => p.start <= y))
  return { pages, at }
}

/** i번째 구역으로 (오른쪽 구역 표시를 눌렀을 때) */
export function scrollToPage(i) {
  if (!pagesOf) return
  const p = pagesNow()[i]
  if (p) snapTo(p.start)
}

/** 다음 구역으로 (첫 화면 SCROLL DOWN) */
export function scrollToNextPage() {
  if (!pagesOf) return
  const next = pagesNow().find((p) => p.start > window.scrollY + 4)
  if (next) snapTo(next.start)
}

/** dy만큼 움직이려 할 때 갈 곳. 긴 구역 안이면 그 구역 끝까지만(inside, 끝에 막히면 edge), 구역 끝이면 다음·이전 구역 */
function pageTarget(dy) {
  const pages = pagesNow()
  const y = wheelTarget ?? window.scrollY
  const down = dy > 0
  const at = pages.find((p) => y >= p.start - 4 && y <= p.end + 4)
  if (at) {
    const edge = down ? at.end : at.start
    if (Math.abs(y - edge) > 4) {
      const to = y + dy
      // 끝에서 4px 안에 닿아도 끝으로 맞추고 멈춤 (아니면 다음 휠이 끝에 있는 것으로 보고 바로 넘어감)
      return (down ? to < edge - 4 : to > edge + 4) ? { y: to, inside: true } : { y: edge, inside: true, edge: true }
    }
  }
  const next = down ? pages.find((p) => p.start > y + 4) : pages.findLast((p) => p.end < y - 4)
  return next ? { y: down ? next.start : next.end } : null
}

function pageWheel(e, dy) {
  const now = performance.now()
  const gap = now - lastWheel
  lastWheel = now
  if (snapping || (hold && gap < HOLD_GAP)) { e.preventDefault(); return }
  hold = false
  const t = pageTarget(dy)
  e.preventDefault()
  if (!t) return
  if (!t.inside) { snapTo(t.y); return }
  if (t.edge) hold = true
  // 트랙패드(잘게 여러 번)는 그대로 옮김: 브라우저에 맡기면 스크롤이 늦게 따라와 구역 끝을 지나침
  if (Math.abs(dy) < 40) { stopScroll(); window.scrollTo({ top: t.y, behavior: 'instant' }); return }
  wheelTarget = t.y
  go(t.y, 0.9, 'power3.out')
}

/** Page Down·Page Up·스페이스도 구역 단위로 */
function pageKey(e) {
  if (!pagesOf || popup() || calm() || e.defaultPrevented || e.altKey || e.ctrlKey || e.metaKey) return
  const dir = e.key === 'PageDown' || (e.key === ' ' && !e.shiftKey) ? 1 : e.key === 'PageUp' || (e.key === ' ' && e.shiftKey) ? -1 : 0
  if (!dir || document.body.style.overflow === 'hidden') return
  if (e.target instanceof Element && e.target.closest('input, textarea, select, button, [contenteditable]:not([contenteditable="false"])')) return
  e.preventDefault()
  if (snapping) return
  const t = pageTarget(dir * window.innerHeight * 0.8)
  if (!t) return
  if (!t.inside) { snapTo(t.y); return }
  wheelTarget = t.y
  go(t.y, 0.9, 'power3.out')
}

/** 휠이 놓인 자리에 따로 스크롤되는 칸(리모컨 안쪽·입력 칸 등)이 있고 그 방향으로 더 갈 수 있으면 true */
function insideScroller(el, dy) {
  for (let n = el; n instanceof Element && n !== document.body && n !== root; n = n.parentElement) {
    if (n.scrollHeight <= n.clientHeight + 1 || !/auto|scroll/.test(getComputedStyle(n).overflowY)) continue
    if (dy > 0 ? n.scrollTop + n.clientHeight < n.scrollHeight - 1 : n.scrollTop > 0) return true
  }
  return false
}

/** 휠에 부드러운 스크롤을 붙임. 돌려주는 함수를 부르면 뗌 */
export function startSmoothWheel() {
  const onWheel = (e) => {
    if (popup()) return // 팝업 안만 구르고 뒤 화면은 멈춤
    if (e.defaultPrevented || calm() || e.ctrlKey || e.metaKey || e.shiftKey || Math.abs(e.deltaX) > Math.abs(e.deltaY)) return
    const dy = e.deltaY * (e.deltaMode === 1 ? 33 : e.deltaMode === 2 ? window.innerHeight : 1)
    if (document.body.style.overflow === 'hidden' || insideScroller(e.target, dy)) return
    if (pagesOf) { pageWheel(e, dy); return }
    // 트랙패드는 이미 부드러우므로(잘게 여러 번) 브라우저에 맡김
    if (Math.abs(dy) < 40) { if (tween) stopScroll(); return }
    e.preventDefault()
    const max = root.scrollHeight - window.innerHeight
    wheelTarget = Math.min(max, Math.max(0, (wheelTarget ?? window.scrollY) + dy))
    go(wheelTarget, 0.9, 'power3.out')
  }
  window.addEventListener('wheel', onWheel, { passive: false })
  window.addEventListener('keydown', pageKey)
  return () => { window.removeEventListener('wheel', onWheel); window.removeEventListener('keydown', pageKey); stopScroll() }
}
