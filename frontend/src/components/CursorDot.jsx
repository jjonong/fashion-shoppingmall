import { useEffect, useRef } from 'react'
import { useLocation } from 'react-router-dom'

const CLICK = 'a,button,label,summary,select,[role=button],input[type=checkbox],input[type=radio],input[type=range],input[type=file],input[type=submit],input[type=button]'
const TEXT = 'textarea,[contenteditable=true],input:not([type=checkbox],[type=radio],[type=range],[type=file],[type=button],[type=submit])'
const SMALL = 10 / 24 // 요소는 24px, 평소에는 10px로 줄여서 보여 줌
const BIG = 1

/**
 * 점 모양 마우스 포인터: 누를 수 있는 곳에서 탄력 있게 커지고, 누르면 살짝 줄고, 빨리 움직이면 조금 늘어남.
 * data-cursor가 붙은 곳에서는 점 대신 원형 커서를 표시한다. 브랜드 로고가 없으면 이니셜을 보여 준다.
 * data-cursor-tone="dark"면 검은 동그라미(흰 바탕 위에서도 보이게), data-cursor-arrows가 있으면 글자 양옆에 좌우 꺾쇠(누르면 벌어짐). 그 안의 버튼(찜 하트 등) 위에서는 원래 점.
 * 마우스가 있는 기기에서만. '동작 줄이기'를 켠 사람과 관리자 화면(업무용)은 원래 포인터 그대로.
 */
export default function CursorDot() {
  const { pathname } = useLocation()
  const off = /^\/(partner|admin)(\/|$)/.test(pathname)
  const ref = useRef(null)
  const tagRef = useRef(null)

  useEffect(() => {
    if (off || !window.matchMedia('(hover:hover) and (pointer:fine) and (prefers-reduced-motion:no-preference)').matches) return undefined
    const el = ref.current
    const tag = tagRef.current
    const logo = new Image()
    logo.alt = ''
    logo.onerror = () => logo.remove()
    let activeHost = null
    let ts = 0, tv = 0, tagGoal = 0 // 글자 동그라미 크기(0~1)
    const root = document.documentElement
    let tx = 0, ty = 0, x = 0, y = 0 // 마우스 자리, 점 자리
    let s = SMALL, vs = 0, goal = SMALL, down = false
    let shown = false, raf = 0, last = 0

    const draw = (now) => {
      const dt = Math.min((now - last) / 1000, 0.032)
      last = now
      const k = 1 - Math.exp(-dt * 32)
      x += (tx - x) * k
      y += (ty - y) * k
      const to = goal * (down ? 0.75 : 1)
      vs += ((to - s) * 320 - vs * 18) * dt
      s += vs * dt
      const dx = tx - x, dy = ty - y, dist = Math.hypot(dx, dy)
      const st = Math.min(dist / 140, 0.3)
      el.style.transform = `translate(${x}px,${y}px) rotate(${Math.atan2(dy, dx)}rad) scale(${s * (1 + st)},${s * (1 - st * 0.6)})`
      tv += ((tagGoal * (down ? 0.88 : 1) - ts) * 260 - tv * 17) * dt
      ts = Math.max(0, ts + tv * dt)
      tag.style.transform = `translate(${x}px,${y}px) scale(${ts})`
      const tagRest = Math.abs(tagGoal * (down ? 0.88 : 1) - ts) < 0.002 && Math.abs(tv) < 0.01
      const rest = tagRest && dist < 0.1 && Math.abs(to - s) < 0.002 && Math.abs(vs) < 0.01
      raf = rest ? 0 : requestAnimationFrame(draw)
    }
    const wake = () => { if (!raf) { last = performance.now(); raf = requestAnimationFrame(draw) } }
    const hide = () => { shown = false; el.classList.remove('show'); if (tagGoal) { tagGoal = 0; wake() } }

    const look = (t) => {
      if (!(t instanceof Element)) return
      const hit = t.closest(CLICK)
      const no = !!hit?.matches(':disabled')
      const big = !!hit && !no
      goal = big ? BIG : SMALL
      el.classList.toggle('big', big)
      el.classList.toggle('no', no)
      // 입력 칸은 입력 커서, 결제창 같은 iframe은 안쪽 포인터가 보이므로 점을 숨김
      if (t.closest(TEXT) || t.tagName === 'IFRAME') hide()
      else {
        shown = true
        const host = t.closest('[data-cursor]')
        const word = host && !(hit && hit !== host && hit.tagName === 'BUTTON' && host.contains(hit)) ? host.dataset.cursor : null
        if (word && (host !== activeHost || host.dataset.cursorLogo !== tag.dataset.logo)) {
          activeHost = host
          const { cursorLogo, cursorTone } = host.dataset
          tag.textContent = word
          tag.classList.toggle('dark', cursorTone === 'dark')
          tag.classList.toggle('arrows', 'cursorArrows' in host.dataset)
          if (cursorLogo) {
            tag.dataset.logo = cursorLogo
            logo.src = cursorLogo
            tag.append(logo)
          } else {
            delete tag.dataset.logo
          }
        }
        tagGoal = word ? 1 : 0
        el.classList.toggle('show', !word)
      }
    }
    const move = (e) => {
      if (e.pointerType !== 'mouse') { hide(); root.classList.remove('dot-on'); return }
      tx = e.clientX
      ty = e.clientY
      root.classList.add('dot-on')
      if (!shown) { x = tx; y = ty }
      look(e.target)
      wake()
    }
    const press = (e) => { down = e.type === 'pointerdown'; tag.classList.toggle('down', down); wake() }

    window.addEventListener('pointermove', move, { passive: true })
    window.addEventListener('pointerover', move, { passive: true })
    window.addEventListener('pointerdown', press)
    window.addEventListener('pointerup', press)
    window.addEventListener('pointercancel', press)
    root.addEventListener('pointerleave', hide)
    return () => {
      window.removeEventListener('pointermove', move)
      window.removeEventListener('pointerover', move)
      window.removeEventListener('pointerdown', press)
      window.removeEventListener('pointerup', press)
      window.removeEventListener('pointercancel', press)
      root.removeEventListener('pointerleave', hide)
      hide()
      cancelAnimationFrame(raf)
      tag.style.transform = 'scale(0)'
      root.classList.remove('dot-on')
    }
  }, [off])

  return <><div ref={ref} className="cursor-dot" aria-hidden="true" /><div ref={tagRef} className="cursor-tag" aria-hidden="true" /></>
}
