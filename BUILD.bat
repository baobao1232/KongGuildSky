@echo off
cd /d "%~dp0"
where mvn >nul 2>nul || (echo Maven not found. Install Maven and JDK 25. & pause & exit /b 1)
call mvn -version
call mvn -B clean package
if errorlevel 1 (echo BUILD FAILED. Do not deploy. & pause & exit /b 1)
explorer target
pause
