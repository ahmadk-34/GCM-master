@echo off
setlocal
cd /d "%~dp0\.."
if not exist "target\GCM-1.0-SNAPSHOT-server.jar" (
  echo Server JAR missing. Run: scripts\build.bat
  exit /b 1
)
set PORT=%1
if "%PORT%"=="" set PORT=5555
echo Starting GCM server on port %PORT%...
java -jar target\GCM-1.0-SNAPSHOT-server.jar %PORT%
