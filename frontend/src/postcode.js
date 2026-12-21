// 우편번호 찾기: 카카오(다음) 우편번호 서비스 (무료, 키 없음). 고르면 { zipcode, address1 }
const SRC = 'https://t1.daumcdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js'
let loading = null

function load() {
  if (window.daum?.Postcode) return Promise.resolve()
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
    new window.daum.Postcode({
      oncomplete: (d) => resolve({ zipcode: d.zonecode, address1: d.roadAddress || d.jibunAddress || d.address }),
      onclose: (state) => { if (state === 'FORCE_CLOSE') resolve(null) },
    }).open()
  })
}
