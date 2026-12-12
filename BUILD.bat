@echo off
cd /d "%~dp0"
call mvn clean package
if errorlevel 1 (pause & exit /b 1)
explorer target
pause
