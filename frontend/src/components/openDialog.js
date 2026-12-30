import { stopScroll } from '../smoothScroll.js'

/** 뒤를 어둡게 하고 팝업(<dialog class="nsw">)을 엶. 돌려주는 함수로 닫음. 뒤 화면의 스크롤바가 사라지는 폭(--sb)을 재 두어 밀리지 않게 (admin.css) */
export function openDialog(d) {
  const root = document.documentElement
  root.style.setProperty('--sb', innerWidth - root.clientWidth + 'px')
  stopScroll() // 미끄러지던 중이면 멈춤
  d.showModal()
  return () => d.close()
}
