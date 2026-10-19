@echo off
echo ========================================================
echo   Starting DocuSphere AI Full-Stack Platform
echo ========================================================

echo [1/3] Starting MySQL / MariaDB Server...
start "" "C:\Program Files\MariaDB 13.0\bin\mysqld.exe" --defaults-file="C:\Program Files\MariaDB 13.0\data\my.ini" --console

timeout /t 3 /nobreak >nul

echo [2/3] Starting Spring Boot Backend (Port 8080)...
cd /d "%~dp0backend"
start cmd /k "set PATH=%PATH%;C:\Program Files\nodejs;C:\Users\gamer\AppData\Local\Programs\Maven\apache-maven-3.9.9\bin;C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot\bin && mvn spring-boot:run"

timeout /t 6 /nobreak >nul

echo [3/3] Starting React Frontend (Port 3000)...
cd /d "%~dp0frontend"
start cmd /k "set PATH=%PATH%;C:\Program Files\nodejs && npm run dev"

echo.
echo ========================================================
echo   DocuSphere AI is starting!
echo   Frontend: http://localhost:3000
echo   Backend:  http://localhost:8080/api/health
echo ========================================================
