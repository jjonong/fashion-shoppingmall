// 스크롤 중에는 마지막 그림을 유지하고, 멈추면 같은 시점부터 재생한다.
export function chartFrames(draw, fps) {
  let frame = 0, timer = 0, last, elapsed = 0
  const tick = (now) => {
    frame = requestAnimationFrame(tick)
    const delta = last == null ? 0 : now - last
    if (last != null && delta < 1000 / fps - 1) return
    last = now
    elapsed += Math.min(delta, 100)
    draw(elapsed)
  }
  const pause = () => {
    cancelAnimationFrame(frame)
    clearTimeout(timer)
    last = undefined
  }
  const resume = () => {
    pause()
    if (!document.hidden) frame = requestAnimationFrame(tick)
  }
  const scroll = () => {
    pause()
    timer = setTimeout(resume, 140)
  }
  window.addEventListener('scroll', scroll, { passive: true })
  document.addEventListener('visibilitychange', resume)
  resume()
  return () => {
    pause()
    window.removeEventListener('scroll', scroll)
    document.removeEventListener('visibilitychange', resume)
  }
}
