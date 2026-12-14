@echo off
chcp 65001 >nul
cd /d "%~dp0"
set MYSQL_BIN=C:\xampp\mysql\bin\mysql.exe
if not exist "%MYSQL_BIN%" set MYSQL_BIN=mysql
echo Dang nap database/01_schema.sql vao MySQL (127.0.0.1:3307)...
"%MYSQL_BIN%" --default-character-set=utf8mb4 -h 127.0.0.1 -P 3307 -u root < database\01_schema.sql
if %errorlevel% neq 0 (
    echo Loi khi nap 01_schema.sql! Hay dam bao da chay start-mysql.bat truoc.
    pause
    exit /b 1
)
echo Dang nap database/02_seed_data.sql (77 san pham, 73 may cu, don mau, tai khoan demo)...
"%MYSQL_BIN%" --default-character-set=utf8mb4 -h 127.0.0.1 -P 3307 -u root < database\02_seed_data.sql
if %errorlevel% neq 0 (
    echo Loi khi nap 02_seed_data.sql!
    pause
    exit /b 1
)
echo Nap thanh cong co so du lieu mayanh_vietnam!
pause
