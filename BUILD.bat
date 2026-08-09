@echo off
chcp 65001 >nul
call gradlew.bat clean build
if exist build\libs\jaguar-wings-1.0.0.jar (
  echo.
  echo READY: build\libs\jaguar-wings-1.0.0.jar
)
pause
