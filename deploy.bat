@echo off
rem ============================================================================
rem  AgentHub - сборка и развёртывание курсовой работы.
rem
rem  Что делает:
rem    1) компилирует Java-исходники (src) в build\AgentHub\WEB-INF\classes
rem    2) копирует JSP, CSS и web.xml в build\AgentHub
rem    3) копирует JDBC/JSTL библиотеки в WEB-INF\lib
rem    4) разворачивает приложение в Tomcat
rem
rem  Запуск:  deploy.bat            (в C:\Users\mayor\tomcat9\webapps\AgentHub)
rem           deploy.bat D:\path    (в указанную папку)
rem ============================================================================
setlocal
set ROOT=%~dp0
set SRC=%ROOT%src
set WEB=%ROOT%web
set LIB=%ROOT%..\lib
set TOMCAT=C:\Users\mayor\tomcat9
set BUILD=%ROOT%build\AgentHub

if "%~1"=="" (set APP=%TOMCAT%\webapps\AgentHub) else (set APP=%~1)

echo Building into: %BUILD%
if exist "%BUILD%" rmdir /S /Q "%BUILD%"
mkdir "%BUILD%\WEB-INF\classes"
mkdir "%BUILD%\WEB-INF\lib"

echo.
echo [1/4] Compiling Java sources...
dir /s /b "%SRC%\*.java" > "%ROOT%build\sources.txt"
javac --release 8 -encoding UTF-8 -Xlint:-options ^
  -cp "%TOMCAT%\lib\servlet-api.jar;%LIB%\mysql-connector-j-8.4.0.jar;%LIB%\jstl-1.2.jar" ^
  -d "%BUILD%\WEB-INF\classes" @"%ROOT%build\sources.txt"
if errorlevel 1 (
    echo.
    echo BUILD FAILED. Check that JDK is installed and javac is available.
    pause
    exit /b 1
)

echo.
echo [2/4] Copying web resources...
xcopy "%WEB%" "%BUILD%" /E /Y /I /Q >nul

echo.
echo [3/4] Copying JDBC and JSTL libraries...
copy /Y "%LIB%\mysql-connector-j-8.4.0.jar" "%BUILD%\WEB-INF\lib\" >nul
copy /Y "%LIB%\jstl-1.2.jar" "%BUILD%\WEB-INF\lib\" >nul

echo.
echo [4/4] Deploying to: %APP%
if not exist "%APP%" mkdir "%APP%"
xcopy "%BUILD%" "%APP%" /E /Y /I /Q >nul

echo.
echo DONE.
echo   1. If Tomcat is running, restart it:
echo        %TOMCAT%\bin\shutdown.bat  then  %TOMCAT%\bin\startup.bat
echo   2. Open:  http://localhost:8080/AgentHub/
echo   3. Database: create schema first (see README, sql\schema.sql)
echo.
pause
