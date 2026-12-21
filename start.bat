@echo off
setlocal EnableDelayedExpansion
title VideoFetch Dev Server
cd /d "%~dp0"

where node >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Node.js is not installed or not in PATH.
    pause
    exit /b 1
)

where npm >nul 2>nul
if errorlevel 1 (
    echo [ERROR] npm is not installed or not in PATH.
    pause
    exit /b 1
)

if not exist "node_modules" (
    echo [INFO] Dependencies missing. Running npm run install-all...
    call npm run install-all
    if errorlevel 1 goto :error
) else if not exist "server\node_modules" (
    echo [INFO] Server dependencies missing. Running npm install --prefix server...
    call npm install --prefix server
    if errorlevel 1 goto :error
) else if not exist "client\node_modules" (
    echo [INFO] Client dependencies missing. Running npm install --prefix client...
    call npm install --prefix client
    if errorlevel 1 goto :error
)

if not exist "server\.env" (
    if exist "server\.env.example" (
        echo [INFO] Creating server\.env from server\.env.example...
        copy /Y "server\.env.example" "server\.env" >nul
    )
)

:: Pick a free backend port (prefers 3001)
for /f %%P in ('powershell -NoProfile -Command "$p=3001; while($p -lt 3020){ try{ $l=[System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback,$p); $l.Start(); $l.Stop(); Write-Output $p; break }catch{ $p++ } }"') do set "SERVER_PORT=%%P"
if not defined SERVER_PORT set "SERVER_PORT=3001"

:: Pick a free frontend port (prefers 5173, falls back to 3001 if free, then 5174+)
for /f %%P in ('powershell -NoProfile -Command "$candidates=@(5173,3001)+(5174..5190); foreach($p in $candidates){ if($p -eq %SERVER_PORT%){ continue }; try{ $l=[System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback,$p); $l.Start(); $l.Stop(); Write-Output $p; break }catch{} }"') do set "CLIENT_PORT=%%P"
if not defined CLIENT_PORT set "CLIENT_PORT=5173"

set "PORT=%SERVER_PORT%"
set "API_TARGET=http://localhost:%SERVER_PORT%"
set "APP_URL=http://localhost:%CLIENT_PORT%"

if not "%CLIENT_PORT%"=="5173" (
    echo [INFO] Port 5173 is occupied. Switching frontend to %CLIENT_PORT%.
)
if not "%SERVER_PORT%"=="3001" (
    echo [INFO] Port 3001 is occupied. Switching backend to %SERVER_PORT%.
)

echo.
echo Starting VideoFetch in development mode...
echo   Frontend: %APP_URL%
echo   Backend:  %API_TARGET%
echo.

:: Wait until the frontend is ready in the background, then open Chrome
start "" /min powershell -NoProfile -WindowStyle Hidden -Command "$url='%APP_URL%'; for($i=0; $i -lt 60; $i++){ try{ $null=Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 2 -ErrorAction Stop; break }catch{ Start-Sleep -Milliseconds 500 } }; $chrome=@((Get-Command chrome.exe -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source),'C:\Program Files\Google\Chrome\Application\chrome.exe','C:\Program Files (x86)\Google\Chrome\Application\chrome.exe',(Join-Path $env:LOCALAPPDATA 'Google\Chrome\Application\chrome.exe')) | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1; if($chrome){ Start-Process $chrome $url } else { Start-Process $url }"

call npx concurrently "npm run dev --prefix server" "npm run dev --prefix client -- --port %CLIENT_PORT% --strictPort"
if errorlevel 1 goto :error

goto :end

:error
echo.
echo [ERROR] Failed to start VideoFetch. Check the output above.
pause
exit /b 1

:end
pause
