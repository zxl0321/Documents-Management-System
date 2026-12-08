@echo off
setlocal
cd /d "%~dp0"
if exist "%~dp0target\document-catalog.jar" goto run
echo Building Document Catalog...
call "%~dp0mvnw.cmd" -B package
if errorlevel 1 goto failed
:run
java -jar "%~dp0target\document-catalog.jar"
if errorlevel 1 goto failed
exit /b 0
:failed
echo Document Catalog could not start. See the messages above.
pause
exit /b 1
