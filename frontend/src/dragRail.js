// 마우스로 끌어서 옆으로 넘기는 줄 (메인 COLLECTION, 사용자 요청 2026-12-27).
// 터치·트랙패드는 브라우저 기본 가로 스크롤 그대로. 놓으면 끌던 속도로 조금 미끄러지다 멈추고, 끈 뒤에는 링크가 눌리지 않음

/** el(가로로 넘치는 칸)에 끌기를 붙임. 돌려주는 함수를 부르면 뗌 */
export function dragRail(el) {
  let start = null // 누른 자리
  let moved = false // 6px 넘게 끌었음
  let v = 0 // 끄는 속도 (px/ms)
  let lastX = 0, lastT = 0, raf = 0

  const stopGlide = () => { cancelAnimationFrame(raf); raf = 0 }
  const down = (e) => {
    if (e.pointerType !== 'mouse' || e.button !== 0) return
    stopGlide()
    start = { x: e.clientX, left: el.scrollLeft }
    moved = false
    v = 0
    lastX = e.clientX
    lastT = e.timeStamp
  }
  const move = (e) => {
    if (!start) return
    const dx = e.clientX - start.x
    if (!moved) {
      if (Math.abs(dx) < 6) return
      moved = true
      el.setPointerCapture(e.pointerId)
      el.classList.add('dragging')
    }
    el.scrollLeft = start.left - dx
    const dt = e.timeStamp - lastT
    if (dt > 0) v = 0.8 * ((lastX - e.clientX) / dt) + 0.2 * v
    lastX = e.clientX
    lastT = e.timeStamp
  }
  const up = (e) => {
    if (!start) return
    start = null
    el.classList.remove('dragging')
    if (!moved || e.timeStamp - lastT > 80) return // 멈췄다가 놓으면 미끄러지지 않음
    let prev = performance.now()
    const glide = (now) => {
      const dt = Math.min(now - prev, 32)
      prev = now
      el.scrollLeft += v * dt
      v *= 0.995 ** dt
      raf = Math.abs(v) > 0.02 ? requestAnimationFrame(glide) : 0
    }
    raf = requestAnimationFrame(glide)
  }
  // 끌고 놓았을 때 생기는 클릭은 막음 (상품으로 넘어가지 않게)
  const click = (e) => { if (moved) { e.preventDefault(); e.stopPropagation(); moved = false } }
  const noDrag = (e) => e.preventDefault() // 사진·링크를 끌어 옮기는 브라우저 기본 동작

  el.addEventListener('pointerdown', down)
  el.addEventListener('pointermove', move)
  el.addEventListener('pointerup', up)
  el.addEventListener('pointercancel', up)
  el.addEventListener('click', click, true)
  el.addEventListener('dragstart', noDrag)
  el.addEventListener('wheel', stopGlide, { passive: true })
  return () => {
    stopGlide()
    el.removeEventListener('pointerdown', down)
    el.removeEventListener('pointermove', move)
    el.removeEventListener('pointerup', up)
    el.removeEventListener('pointercancel', up)
    el.removeEventListener('click', click, true)
    el.removeEventListener('dragstart', noDrag)
    el.removeEventListener('wheel', stopGlide)
  }
}
