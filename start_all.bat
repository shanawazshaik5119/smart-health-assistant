@echo off
setlocal
echo ========================================================
echo   Starting Smart Health Companion (SHC)
echo ========================================================

if "%APP_JWT_SECRET%"=="" (
    echo [ERROR] APP_JWT_SECRET environment variable is not set.
    echo Set a random secret ^(at least 32 bytes^) before running:
    echo   PowerShell: $env:APP_JWT_SECRET = [Convert]::ToBase64String^(^(1..48 ^| ForEach-Object { Get-Random -Minimum 0 -Maximum 256 }^)^)
    echo   CMD:        set APP_JWT_SECRET=your-random-secret-at-least-32-characters-long
    echo See .env.example for all optional variables ^(DB, Ollama, OpenAI^).
    exit /b 1
)

echo [1/3] Starting MySQL / MariaDB Server (if installed at default path)...
if exist "C:\Program Files\MariaDB 13.0\bin\mysqld.exe" (
    start "" "C:\Program Files\MariaDB 13.0\bin\mysqld.exe" --defaults-file="C:\Program Files\MariaDB 13.0\data\my.ini" --console
    timeout /t 3 /nobreak >nul
) else (
    echo [INFO] MariaDB default binary not found; ensure MySQL/MariaDB is already running on 127.0.0.1:3306.
)

echo [2/3] Starting Spring Boot Backend (Port 8080)...
cd /d "%~dp0backend"
start cmd /k "mvn spring-boot:run"

timeout /t 6 /nobreak >nul

echo [3/3] Starting React Frontend (Port 3000)...
cd /d "%~dp0frontend"
start cmd /k "npm run dev"

echo.
echo ========================================================
echo   Smart Health Companion is starting!
echo   Frontend: http://localhost:3000
echo   Backend:  http://localhost:8080/api/health
echo ========================================================
