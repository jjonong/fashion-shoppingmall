import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import gsap from 'gsap'
import { ScrollTrigger } from 'gsap/ScrollTrigger'
import { scrollToNextPage } from '../smoothScroll.js'
import { HERO, photoUrl } from './mainPhotos.js'

gsap.registerPlugin(ScrollTrigger)

const WORD = [...'H MALL']

/** 글자마다 용수철을 달아 통통 튀게 함. 글자 모양은 반듯한 채로 세로로 늘고 가로로 조금 줄어듦.
 *  늘어나는 정도는 마우스와 글자 가운데의 거리로 정해져서, 한 글자 안에서도 마우스가 움직이는 대로 옆 글자와 주고받음 */
function bouncy(word, letters, ready) {
  const springs = letters.map(() => ({ s: 0, v: 0, to: 0 }))
  let on = false
  const tick = (time, ms) => {
    const dt = Math.min(ms / 1000, 0.032)
    let rest = true
    springs.forEach((p, i) => {
      p.v += ((p.to - p.s) * 300 - p.v * 10) * dt // 뒤의 수가 작을수록 여러 번 튐
      p.s += p.v * dt
      if (Math.abs(p.to - p.s) > 0.0005 || Math.abs(p.v) > 0.005) rest = false
      else { p.s = p.to; p.v = 0 }
      gsap.set(letters[i], { scaleY: 1 + p.s, scaleX: 1 - p.s * 0.3 })
    })
    if (rest) { gsap.ticker.remove(tick); on = false }
  }
  const wake = () => { if (!on) { on = true; gsap.ticker.add(tick) } }
  const move = (e) => {
    if (!ready() || e.pointerType !== 'mouse') return
    const b = word.getBoundingClientRect()
    const x = e.clientX - b.left, reach = b.height * 0.75
    letters.forEach((l, i) => {
      const d = (x - (l.offsetLeft - word.offsetLeft) - l.offsetWidth / 2) / reach
      springs[i].to = 0.24 * Math.exp(-d * d)
    })
    wake()
  }
  const leave = () => { springs.forEach((p) => { p.to = 0 }); wake() }
  word.addEventListener('pointermove', move)
  word.addEventListener('pointerleave', leave)
  return () => {
    word.removeEventListener('pointermove', move)
    word.removeEventListener('pointerleave', leave)
    gsap.ticker.remove(tick)
  }
}

// 첫 화면 영상 (짙은 회색 천이 천천히 움직임, 14.6초, 소리 없음, 1920×1080, 원본 image/video/main_visual02.mp4, Pexels 4870526 Kaboompics: 작가 표기는 Footer). 맨 첫 장면만 검은 화면이라 처음 틀 때도, 끝나고 다시 돌 때도(loop 대신 onEnded) 그다음부터
const VIDEO = '/video/main-visual02.mp4'
const VIDEO_START = 0.3

/** 메인 첫 화면 (화면 높이에 꼭 맞음). 배경은 영상('동작 줄이기'·데이터 절약이면 흑백 사진). GSAP: 배경이 가운데서 화면 끝까지 펼쳐짐 → 글자가 하나씩 말랑하게 튀어 오름
 *  → 글자에 마우스를 대면 마우스에 가까운 글자일수록 크게 통통 튀며 늘어났다 돌아옴(bouncy) (사진은 가만히: 화면이 움직이면 어지러움) → 내리면 사진과 글자가 다른 속도로.
 *  '동작 줄이기'를 켠 기기에서는 움직임 없이 그대로 보임 */
export default function MainHero() {
  const root = useRef(null)
  const [still] = useState(() => window.matchMedia('(prefers-reduced-motion: reduce)').matches || !!navigator.connection?.saveData)

  // 첫 화면을 지나 내려가면 영상을 멈춰 두고, 돌아오면 이어서 재생
  useEffect(() => {
    const v = root.current.querySelector('.mn-hero-pic video')
    if (!v) return undefined
    const io = new IntersectionObserver(([e]) => { if (e.isIntersecting) v.play().catch(() => {}); else v.pause() })
    io.observe(root.current)
    return () => io.disconnect()
  }, [])

  useLayoutEffect(() => {
    const mm = gsap.matchMedia(root.current)
    mm.add('(prefers-reduced-motion: no-preference)', () => {
      const letters = gsap.utils.toArray('.mn-hero h1 i')
      const img = root.current.querySelector('.mn-hero-pic > *')
      let ready = false

      gsap.timeline({ onComplete: () => { ready = true } })
        .fromTo('.mn-hero-pic', { clipPath: 'inset(24% 32% 24% 32%)' }, { clipPath: 'inset(0% 0% 0% 0%)', duration: 1.3, ease: 'power4.inOut' }, 0)
        .fromTo(img, { scale: 1.35 }, { scale: 1, duration: 1.7, ease: 'power3.out' }, 0.1)
        .fromTo(letters, { yPercent: 115 }, { yPercent: 0, duration: 0.7, ease: 'back.out(1.5)', stagger: 0.07 }, 0.85)
        .fromTo(letters, { scaleY: 1.45, scaleX: 0.86 }, { scaleY: 1, scaleX: 1, duration: 1.3, ease: 'elastic.out(1, .42)', stagger: 0.07 }, 1)
        .fromTo('.mn-hero-sub > *', { autoAlpha: 0, y: 28 }, { autoAlpha: 1, y: 0, duration: 0.8, ease: 'back.out(1.6)', stagger: 0.1 }, 1.45)
        .fromTo('.mn-down', { autoAlpha: 0, y: -16 }, { autoAlpha: 1, y: 0, duration: 0.8, ease: 'back.out(1.6)' }, 1.75)

      // 내릴 때: 사진은 천천히, 글자는 뒤쪽 글자일수록 먼저 올라감
      const scrollTrigger = { trigger: root.current, start: 'top top', end: 'bottom top', scrub: 0.6 }
      gsap.to('.mn-hero-pic', { yPercent: 16, ease: 'none', scrollTrigger })
      gsap.to(letters, { y: (i) => -24 - i * 22, ease: 'none', scrollTrigger: { ...scrollTrigger } })

      // 마우스 (터치 기기는 뺌)
      if (!window.matchMedia('(hover: hover) and (pointer: fine)').matches) return undefined
      return bouncy(root.current.querySelector('h1'), letters, () => ready)
    })
    return () => mm.revert()
  }, [])

  return (
    <section className="mn-hero" ref={root}>
      <div className="mn-hero-pic">
        {still
          ? <img src={photoUrl(HERO, 1920, 1200)} srcSet={`${photoUrl(HERO, 900, 1500)} 900w, ${photoUrl(HERO, 1920, 1200)} 1920w, ${photoUrl(HERO, 2880, 1800)} 2880w`} sizes="100vw" alt="" fetchPriority="high" />
          : <video src={VIDEO} autoPlay muted playsInline preload="auto" aria-hidden="true" onLoadedMetadata={(e) => { e.currentTarget.currentTime = VIDEO_START }} onEnded={(e) => { e.currentTarget.currentTime = VIDEO_START; e.currentTarget.play().catch(() => {}) }} />}
      </div>
      <div className="wrap mn-hero-tx">
        <h1 aria-label="H MALL">{WORD.map((c, i) => (c === ' ' ? <span key={i} aria-hidden="true"> </span> : <i key={i} aria-hidden="true">{c}</i>))}</h1>
        <div className="mn-hero-sub">
          <p>디자이너 브랜드를 한곳에서 만나는 <br />패션 편집숍</p>
          <Link className="mn-btn" to="/products">신상품 보기<svg className="mn-arr" viewBox="0 0 28 10" width="28" height="10" aria-hidden="true"><path d="M0 5h26M22 1l4 4-4 4" fill="none" stroke="currentColor" strokeWidth="1.4" /></svg></Link>
        </div>
      </div>
      <button type="button" className="mn-down" onClick={scrollToNextPage}>SCROLL DOWN<i aria-hidden="true" /></button>
    </section>
  )
}
