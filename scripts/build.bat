@echo off
setlocal
cd /d "%~dp0\.."
echo Building GCM for Windows...
call mvn clean package -DskipTests %*
if errorlevel 1 exit /b 1
echo.
echo Done. JARs:
echo   target\GCM-1.0-SNAPSHOT-server.jar
echo   target\GCM-1.0-SNAPSHOT-client.jar
echo   target\jfx\
