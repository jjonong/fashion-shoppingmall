import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// 화면 CSP (보안 기준서 5.2·5.6): 우리 스크립트와 토스 결제위젯·카카오 우편번호만 실행, 사진은 Unsplash만.
// 빌드할 때만 넣음: 개발 서버(npm run dev)는 화면 새로 고침용 인라인 스크립트를 쓰기 때문
const CSP = [
  "default-src 'self'",
  "script-src 'self' https://js.tosspayments.com https://t1.kakaocdn.net https://t1.daumcdn.net",
  "frame-src https://*.tosspayments.com https://*.kakao.com https://*.daum.net",
  "connect-src 'self' https://*.tosspayments.com",
  "img-src 'self' data: blob: https://images.unsplash.com https://*.tosspayments.com https://*.kakaocdn.net https://*.daumcdn.net",
  "style-src 'self' 'unsafe-inline'",
  "font-src 'self' data:",
  "object-src 'none'",
  "base-uri 'self'",
  "form-action 'self'",
].join('; ')

const cspMeta = {
  name: 'csp-meta',
  apply: 'build',
  transformIndexHtml: (html) => html.replace('<head>', `<head>\n    <meta http-equiv="Content-Security-Policy" content="${CSP}" />`),
}

// 개발 중: 화면은 Vite(5173), /api 요청은 스프링 부트(8080)로 넘김 → 브라우저에는 한 주소라 세션 쿠키가 그대로 붙음
export default defineConfig({
  plugins: [react(), cspMeta],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
})
