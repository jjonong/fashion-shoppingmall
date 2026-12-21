// 우편번호 찾기: 카카오 우편번호 서비스 (무료, 키 없음). 고르면 { zipcode, address1 }
// 스크립트 주소는 2026-12 카카오 안내대로 t1.kakaocdn.net (예전 t1.daumcdn.net은 바꾸라는 안내가 뜸)
const postcodeApi = () => (window.kakao || window.daum)?.Postcode
const SRC = 'https://t1.kakaocdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js'
let loading = null

function load() {
  if (postcodeApi()) return Promise.resolve()
  if (!loading) {
    loading = new Promise((resolve, reject) => {
      const s = document.createElement('script')
      s.src = SRC
      s.onload = () => resolve()
      s.onerror = () => { loading = null; reject(new Error('주소 찾기를 불러오지 못했습니다.')) }
      document.head.appendChild(s)
    })
  }
  return loading
}

export async function findAddress() {
  await load()
  return new Promise((resolve) => {
    const Postcode = postcodeApi()
    new Postcode({
      oncomplete: (d) => resolve({ zipcode: d.zonecode, address1: d.roadAddress || d.jibunAddress || d.address }),
      onclose: (state) => { if (state === 'FORCE_CLOSE') resolve(null) },
    }).open()
  })
}
