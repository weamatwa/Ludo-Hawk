@echo off
rem Double-click to play. The same as double-clicking LudoHawk-Skybound.jar, but it also works in a folder whose name
rem the Java launcher can't read (see run.bat), and it says so when Java is missing or too old.
setlocal
cd /d "%~dp0"

where javaw >nul 2>nul
if errorlevel 1 (
    echo Java was not found. Install Java 19 or newer, for example from https://adoptium.net,
    echo then run this file again.
    pause
    exit /b 1
)
set MAJOR=0
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i /c:" version "') do (
    for /f "delims=.-" %%m in ("%%~v") do set MAJOR=%%m
)
if %MAJOR% LSS 19 (
    echo This computer has Java %MAJOR%. HAWK needs Java 19 or newer, for example from https://adoptium.net.
    pause
    exit /b 1
)
if not exist LudoHawk-Skybound.jar (
    echo The game is not built yet. Building it now, this takes about a minute...
    call .\build_skybound.bat
)
if not exist LudoHawk-Skybound.jar (
    echo The game could not be built. Building needs a JDK, version 19 or newer.
    pause
    exit /b 1
)
start "" javaw -jar LudoHawk-Skybound.jar %*
exit /b 0
