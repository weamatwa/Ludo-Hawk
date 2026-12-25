@echo off
rem Double-click to play. Opens the 3D screens, or the classic ones where Java or JavaFX can't run them.
rem Relative paths, from the folder this file is in (see run.bat for why).
setlocal
cd /d "%~dp0"

where javaw >nul 2>nul
if errorlevel 1 (
    echo Java was not found. Install Java 21 or newer, for example from https://adoptium.net,
    echo then run this file again.
    pause
    exit /b 1
)

if not exist LudoHawk-Skybound.jar if exist lib\javafx-sdk\lib\javafx.controls.jar (
    echo The game is not built yet. Building it now, this takes about a minute...
    call .\build_skybound.bat
)
if not exist LudoHawk-Skybound.jar goto classic

rem Java 19 and 20 can't read this JavaFX at all, so it is only put on the module path from 21 on.
set MAJOR=0
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i /c:" version "') do (
    for /f "delims=.-" %%m in ("%%~v") do set MAJOR=%%m
)
if %MAJOR% LSS 21 goto plain
if not exist lib\javafx-sdk\lib\javafx.controls.jar goto plain
start "" javaw --module-path lib\javafx-sdk\lib --add-modules javafx.controls,javafx.media -jar LudoHawk-Skybound.jar %*
exit /b 0

:plain
rem The game itself says what is missing and opens the classic screens.
start "" javaw -jar LudoHawk-Skybound.jar %*
exit /b 0

:classic
if not exist LudoHawk.jar call .\build.bat
if not exist LudoHawk.jar (
    echo The game could not be built. Install a JDK, version 21 or newer, then run this file again.
    pause
    exit /b 1
)
start "" javaw -jar LudoHawk.jar
exit /b 0
