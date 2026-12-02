@echo off
rem ============================================================================
rem  Сквозной тест всех бизнес-процессов на реальной базе.
rem  Перед запуском: база agenthub должна существовать (sql\schema.sql),
rem  приложение уже должно быть скомпилировано (deploy.bat или build).
rem
rem  Запуск:  smoke-test.bat
rem           smoke-test.bat "jdbc:mysql://127.0.0.1:3307/agenthub?..." root ""
rem ============================================================================
setlocal
set ROOT=%~dp0
set LIB=%ROOT%..\lib
set CLASSES=%ROOT%build\classes

if not exist "%CLASSES%" (
    echo Classes not found. Run deploy.bat first.
    pause
    exit /b 1
)

set DB_URL=%~1
set DB_USER=%~2
set DB_PASSWORD=%~3
if "%DB_URL%"=="" set DB_URL=jdbc:mysql://127.0.0.1:3306/agenthub?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Europe/Moscow&useSSL=false&allowPublicKeyRetrieval=true
if "%DB_USER%"=="" set DB_USER=root

java "-Dstdout.encoding=UTF-8" "-Dagenthub.db.url=%DB_URL%" "-Dagenthub.db.user=%DB_USER%" "-Dagenthub.db.password=%DB_PASSWORD%" ^
  -cp "%CLASSES%;%LIB%\mysql-connector-j-8.4.0.jar" ru.agenthub.tools.SmokeTest

if errorlevel 1 (
    echo.
    echo TEST FAILED
) else (
    echo.
    echo TEST PASSED
)
pause
