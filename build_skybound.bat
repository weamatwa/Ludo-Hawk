@echo off
rem Builds LudoHawk-Skybound.jar: the classic game plus the Skybound screens (JavaFX).
rem Needs JDK 21 or newer on PATH (an older one can't read JavaFX 23) and the JavaFX SDK in lib\javafx-sdk
rem (lib\javafx-sdk\lib\javafx.controls.jar).
setlocal
cd /d "%~dp0"
set FXLIB=lib\javafx-sdk\lib
if not exist "%FXLIB%\javafx.controls.jar" (
    echo JavaFX was not found in %FXLIB%. Put the JavaFX SDK there, see README.
    exit /b 1
)

if exist out-sky rmdir /s /q out-sky
mkdir out-sky
type nul > out-sky\sources.txt
call :listSources src
javac --release 19 -encoding UTF-8 --module-path "%FXLIB%" --add-modules javafx.controls -d out-sky @out-sky\sources.txt
if errorlevel 1 (
    echo Build failed. Skybound needs JDK 21 or newer.
    exit /b 1
)
del out-sky\sources.txt
rem The logo and the icons go into the jar too.
xcopy /q /y /i "src\View\skybound\art\logo" "out-sky\View\skybound\art\logo" >nul
if errorlevel 1 exit /b 1
rem The manifest lists the JavaFX jars next to the jar, so "java -jar LudoHawk-Skybound.jar" runs it too.
> out-sky-manifest.txt echo Main-Class: Controller.skybound.SkyboundMain
>> out-sky-manifest.txt echo Class-Path: lib/javafx-sdk/lib/javafx.base.jar lib/javafx-sdk/lib/javafx.graphics.jar lib/javafx-sdk/lib/javafx.controls.jar lib/javafx-sdk/lib/javafx.media.jar
java -m jdk.jartool/sun.tools.jar.Main --create --file LudoHawk-Skybound.jar --manifest out-sky-manifest.txt -C out-sky .
if errorlevel 1 exit /b 1
del out-sky-manifest.txt
echo Done: LudoHawk-Skybound.jar
echo Run with: run_skybound.bat  (or: java -jar LudoHawk-Skybound.jar)
exit /b 0

:listSources
for %%f in ("%~1\*.java") do echo %%~f>> out-sky\sources.txt
for /d %%d in ("%~1\*") do call :listSources "%%~d"
exit /b 0
