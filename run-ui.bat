@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"

set "MYSQL_JAR="
for %%f in (lib\mysql-connector-j-*.jar) do set "MYSQL_JAR=%%f"
if not defined MYSQL_JAR (
    echo Missing MySQL Connector/J jar in lib\ ^(e.g. lib\mysql-connector-j-8.4.0.jar^).
    pause
    exit /b 1
)

if exist out rmdir /s /q out
mkdir out

if exist sources.txt del sources.txt
for /f "delims=" %%f in ('dir /s /b src\main\java\*.java src\test\java\*.java') do (
    set "p=%%f"
    set "p=!p:\=/!"
    echo "!p!">> sources.txt
)
javac -encoding UTF-8 -d out -cp "%MYSQL_JAR%" @sources.txt
set "ERR=%ERRORLEVEL%"
del sources.txt
if not "%ERR%"=="0" (
    pause
    exit /b %ERR%
)

xcopy /s /e /y /q src\main\resources\* out\ > nul

set "MAIN_CLASS=%~1"
if not defined MAIN_CLASS set "MAIN_CLASS=tournament.ui.ArbiterApp"
java -cp "out;%MYSQL_JAR%" %MAIN_CLASS%
