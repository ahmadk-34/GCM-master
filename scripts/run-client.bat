@echo off
setlocal
cd /d "%~dp0\.."
if not exist "target\GCM-1.0-SNAPSHOT-client.jar" (
  echo Client JAR missing. Run: scripts\build.bat
  exit /b 1
)
set HOST=%1
set PORT=%2
if "%HOST%"=="" set HOST=localhost
if "%PORT%"=="" set PORT=5555
echo Starting GCM client -^> %HOST%:%PORT%...
java --module-path target\jfx --add-modules javafx.controls,javafx.fxml -jar target\GCM-1.0-SNAPSHOT-client.jar %HOST% %PORT%
