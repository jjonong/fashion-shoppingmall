import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// 개발 중: 화면은 Vite(5173), /api 요청은 스프링 부트(8080)로 넘김 → 브라우저에는 한 주소라 세션 쿠키가 그대로 붙음
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
})
