import '../styles/inspect.css'

export const calm = () => matchMedia('(prefers-reduced-motion:reduce)').matches

/** 이름표(data-f)가 붙은 칸으로 데려가 잠깐 비춤. 여러 이름을 주면 화면에 있는 첫 칸으로 */
export function show(names, scroll) {
  const el = [names].flat().map((n) => document.querySelector(`[data-f="${n}"]`)).find(Boolean)
  if (!el) return
  if (scroll) el.scrollIntoView({ block: 'center', behavior: calm() ? 'auto' : 'smooth' })
  el.classList.remove('pf-lit')
  void el.offsetWidth
  el.classList.add('pf-lit')
}
