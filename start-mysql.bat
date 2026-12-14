@echo off
chcp 65001 >nul
echo Dang khoi dong XAMPP MySQL (MariaDB) tren cong 3307...
if not exist "C:\xampp\mysql\bin\mysqld.exe" (
    echo Khong tim thay C:\xampp\mysql\bin\mysqld.exe. Hay bat MySQL trong XAMPP Control Panel hoac MySQL Server cua ban.
    pause
    exit /b 1
)
netstat -ano | findstr ":3307 " | findstr "LISTENING" >nul
if %errorlevel%==0 (
    echo MySQL tren cong 3307 da dang chay san!
    exit /b 0
)
start "XAMPP-MySQL-3307" /MIN "C:\xampp\mysql\bin\mysqld.exe" --defaults-file="C:\xampp\mysql\bin\my.ini" --port=3307
timeout /t 2 /nobreak >nul
echo Da bat MySQL thanh cong tren 127.0.0.1:3307 (DB: mayanh_vietnam, user: root, pass rong).
