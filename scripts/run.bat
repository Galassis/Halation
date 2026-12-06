@echo off
setlocal
pushd "%~dp0.."
set OUT=out\classes
set "JAVAC=javac"
set FX_VERSION=26
set CC_VERSION=1.0.3
set LIB=lib
for /d %%D in ("C:\Program Files\Java\latest\jdk-*") do if exist "%%~fD\bin\javac.exe" set "JAVAC=%%~fD\bin\javac.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC=%JAVA_HOME%\bin\javac.exe"
if not exist "%LIB%\javafx-controls-%FX_VERSION%-win.jar" powershell -NoProfile -ExecutionPolicy Bypass -File scripts\fetch-deps.ps1
if not exist "%LIB%\javafx-customcaption-%CC_VERSION%.jar" powershell -NoProfile -ExecutionPolicy Bypass -File scripts\fetch-deps.ps1
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"

set "CLASSPATH=%OUT%;%LIB%\javafx-base-%FX_VERSION%-win.jar;%LIB%\javafx-graphics-%FX_VERSION%-win.jar;%LIB%\javafx-controls-%FX_VERSION%-win.jar;%LIB%\javafx-media-%FX_VERSION%-win.jar;%LIB%\javafx-customcaption-%CC_VERSION%.jar"

powershell -NoProfile -Command "Get-ChildItem -Recurse -Filter *.java src\main\java | ForEach-Object { '\"' + ($_.FullName -replace '\\','/') + '\"' } | Set-Content -LiteralPath '%OUT%\sources.txt'"
"%JAVAC%" --release 26 -encoding UTF-8 -cp "%CLASSPATH%" -d "%OUT%" @"%OUT%\sources.txt"
if errorlevel 1 exit /b %errorlevel%

java -Xmx4g --enable-native-access=ALL-UNNAMED -cp "%CLASSPATH%" it.galassio.HalationLauncher
popd
