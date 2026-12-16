@echo off
chcp 65001 >nul
echo.
cd /d "%~dp0mysql-8.0.46-winx64\bin"
mysqld --console
pause
