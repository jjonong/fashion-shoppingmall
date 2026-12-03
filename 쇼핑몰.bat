@echo off
cd /d "%~dp0app"
echo Fashion Mall: http://localhost:8080  (first run downloads Maven, stop with Ctrl+C)
call .\mvnw.cmd spring-boot:run
pause
