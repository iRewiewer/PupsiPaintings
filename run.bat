@echo off
call "%~dp0gradlew.bat" -p "%~dp0." runClient %*
exit /b %errorlevel%
