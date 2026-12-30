@echo off
rem 쇼핑몰 실행: 서버(스프링 부트 API, 8080)는 새 창에서, 화면(React, Vite 5173)은 이 창에서
cd /d "%~dp0backend"
start "Fashion Mall API (8080)" cmd /k ".\mvnw.cmd spring-boot:run"
cd /d "%~dp0frontend"
if not exist node_modules call npm install
echo Fashion Mall: http://localhost:5173  (API server starts in the other window, stop with Ctrl+C)
start "" http://localhost:5173
call npm run dev
pause
