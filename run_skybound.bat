@echo off
rem Starts HAWK Skybound. Add --classic to open the original screens instead.
rem Uses a relative path to the jar, from the folder this file is in (see run.bat for why).
rem Needs Java 21 or newer: JavaFX 23 doesn't load on an older one. javaw would show nothing at all then,
rem so the version is checked here first.
setlocal
cd /d "%~dp0"
if not exist LudoHawk-Skybound.jar (
    echo LudoHawk-Skybound.jar is not in this folder. Run build_skybound.bat first.
    pause
    exit /b 1
)
if not exist lib\javafx-sdk\lib\javafx.controls.jar (
    echo JavaFX was not found in lib\javafx-sdk\lib.
    pause
    exit /b 1
)

where javaw >nul 2>nul
if errorlevel 1 (
    echo Java was not found. Install Java 21 or newer, for example from https://adoptium.net,
    echo then run this file again.
    pause
    exit /b 1
)

rem The first line is like: java version "23.0.2", openjdk version "21" or java version "1.8.0_401".
set FOUND=
set MAJOR=
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /c:" version "') do if not defined FOUND set FOUND=%%~v
for /f "delims=.-+_" %%m in ("%FOUND%") do set MAJOR=%%m
if not defined MAJOR (
    echo Java is installed but doesn't start. Install Java 21 or newer, for example from https://adoptium.net,
    echo then run this file again.
    pause
    exit /b 1
)
if %MAJOR% LSS 21 (
    echo Skybound needs Java 21 or newer, and this computer runs Java %FOUND%.
    echo Install a newer one, for example from https://adoptium.net, then run this file again.
    echo The classic game, run.bat, needs only Java 19.
    pause
    exit /b 1
)

start "" javaw --module-path lib\javafx-sdk\lib --add-modules javafx.controls,javafx.media -jar LudoHawk-Skybound.jar %*
