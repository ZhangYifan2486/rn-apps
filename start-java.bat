@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0java-custom" || (pause & exit /b 1)
call mvn -q -s settings.xml -Dmaven.repo.local=repo spring-boot:run
set "result=%errorlevel%"
if not "%result%"=="0" pause
exit /b %result%
