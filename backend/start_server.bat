@echo off
setlocal
cd /d "%~dp0"

set "PYTHON_EXE="
where python >nul 2>nul
if %errorlevel%==0 (
    for /f "delims=" %%I in ('where python') do (
        echo "%%I" | findstr /i "WindowsApps" >nul
        if errorlevel 1 (
            if not defined PYTHON_EXE set "PYTHON_EXE=%%I"
        )
    )
)

if not defined PYTHON_EXE (
    for /d %%D in ("%LOCALAPPDATA%\Programs\Python\Python3*") do (
        if exist "%%~fD\python.exe" set "PYTHON_EXE=%%~fD\python.exe"
    )
)

if not defined PYTHON_EXE set "PYTHON_EXE=python"

echo ============================================================
echo   FoodVision Flask AI Server
echo   Using Python: %PYTHON_EXE%
echo   Starting on http://0.0.0.0:5000 (keep this window open)
echo ============================================================
"%PYTHON_EXE%" -u app.py
if errorlevel 1 (
    echo.
    echo [ERROR] Server exited with code %errorlevel%.
    pause
)
