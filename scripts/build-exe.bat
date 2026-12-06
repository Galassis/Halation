@echo off
setlocal
pushd "%~dp0.."
set OUT=out
set CLASSES=%OUT%\classes
set INPUT=%OUT%\package-input
set DIST=dist
set FX_VERSION=26
set CC_VERSION=1.0.3
set LIB=lib
set "JAVAC=javac"
set "JAR=jar"
set "JPACKAGE=jpackage"

for /d %%D in ("C:\Program Files\Java\latest\jdk-*") do if exist "%%~fD\bin\jpackage.exe" set "JPACKAGE=%%~fD\bin\jpackage.exe"
for /d %%D in ("C:\Program Files\Java\latest\jdk-*") do if exist "%%~fD\bin\javac.exe" set "JAVAC=%%~fD\bin\javac.exe"
for /d %%D in ("C:\Program Files\Java\latest\jdk-*") do if exist "%%~fD\bin\jar.exe" set "JAR=%%~fD\bin\jar.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\jpackage.exe" set "JPACKAGE=%JAVA_HOME%\bin\jpackage.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC=%JAVA_HOME%\bin\javac.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\jar.exe" set "JAR=%JAVA_HOME%\bin\jar.exe"

if not exist "%LIB%\javafx-controls-%FX_VERSION%-win.jar" powershell -NoProfile -ExecutionPolicy Bypass -File scripts\fetch-deps.ps1
if not exist "%LIB%\javafx-customcaption-%CC_VERSION%.jar" powershell -NoProfile -ExecutionPolicy Bypass -File scripts\fetch-deps.ps1

if exist "%OUT%" rmdir /s /q "%OUT%"
if exist "%DIST%\Halation" rmdir /s /q "%DIST%\Halation"
mkdir "%CLASSES%"
mkdir "%INPUT%"
mkdir "%INPUT%\lib"
if not exist "%DIST%" mkdir "%DIST%"

set "CLASSPATH=%LIB%\javafx-base-%FX_VERSION%-win.jar;%LIB%\javafx-graphics-%FX_VERSION%-win.jar;%LIB%\javafx-controls-%FX_VERSION%-win.jar;%LIB%\javafx-media-%FX_VERSION%-win.jar;%LIB%\javafx-customcaption-%CC_VERSION%.jar"

powershell -NoProfile -Command "Get-ChildItem -Recurse -Filter *.java src\main\java | ForEach-Object { '\"' + ($_.FullName -replace '\\','/') + '\"' } | Set-Content -LiteralPath '%OUT%\sources.txt'"
"%JAVAC%" --release 26 -encoding UTF-8 -cp "%CLASSPATH%" -d "%CLASSES%" @"%OUT%\sources.txt"
if errorlevel 1 exit /b %errorlevel%

"%JAR%" --create --file "%INPUT%\Halation.jar" --main-class it.galassio.HalationLauncher -C "%CLASSES%" .
if errorlevel 1 exit /b %errorlevel%

"%JAR%" --update --file "%INPUT%\Halation.jar" -C Logo "Halation Logo.png"
if errorlevel 1 exit /b %errorlevel%

copy "%LIB%\javafx-base-%FX_VERSION%-win.jar" "%INPUT%\lib\" >nul
copy "%LIB%\javafx-graphics-%FX_VERSION%-win.jar" "%INPUT%\lib\" >nul
copy "%LIB%\javafx-controls-%FX_VERSION%-win.jar" "%INPUT%\lib\" >nul
copy "%LIB%\javafx-media-%FX_VERSION%-win.jar" "%INPUT%\lib\" >nul
copy "%LIB%\javafx-customcaption-%CC_VERSION%.jar" "%INPUT%\lib\" >nul

"%JPACKAGE%" --type app-image --name Halation --input "%INPUT%" --main-jar Halation.jar --main-class it.galassio.HalationLauncher --dest "%DIST%" --vendor Galassio --app-version 0.1.0 --icon "Logo\Halation.ico" --file-associations "packaging\hproj.properties" --java-options "--enable-native-access=ALL-UNNAMED" --java-options "-Xmx4g"
if errorlevel 1 exit /b %errorlevel%

echo.
echo Build completed: %DIST%\Halation\Halation.exe
popd
