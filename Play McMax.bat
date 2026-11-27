@echo off
cd /d "%~dp0"
if /i "%~1"=="--cli" goto cli
if exist "launcher\bin\Release\net10.0-windows\McMax2Launcher.exe" (
    start "" "launcher\bin\Release\net10.0-windows\McMax2Launcher.exe"
    exit /b 0
)
:cli
call gradlew.bat --offline -Pplaytest playMcMax
if errorlevel 1 pause
