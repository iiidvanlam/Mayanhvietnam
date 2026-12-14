@echo off
chcp 65001 >nul
cd /d "%~dp0"
if exist "C:\xampp\mysql\bin\mysqld.exe" (
    netstat -ano | findstr ":3307 " | findstr "LISTENING" >nul
    if not %errorlevel%==0 (
        echo Dang khoi dong XAMPP MySQL tren cong 3307...
        start "XAMPP-MySQL-3307" /MIN "C:\xampp\mysql\bin\mysqld.exe" --defaults-file="C:\xampp\mysql\bin\my.ini" --port=3307
        timeout /t 2 /nobreak >nul
    )
)
if exist "desktop-app\build\install\mayanh-desktop\bin\mayanh-desktop.bat" (
    call "desktop-app\build\install\mayanh-desktop\bin\mayanh-desktop.bat"
) else (
    call gradlew.bat run --no-daemon
)
