@echo off
setlocal
pushd "%~dp0.."
set OUT=out\test
set "JAVAC=javac"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC=%JAVA_HOME%\bin\javac.exe"
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"
"%JAVAC%" --release 26 -encoding UTF-8 -d "%OUT%" src\main\java\it\galassio\engine\*.java src\test\java\it\galassio\EngineTests.java
if errorlevel 1 exit /b %errorlevel%
java -cp "%OUT%" it.galassio.EngineTests
set RESULT=%errorlevel%
popd
exit /b %RESULT%
