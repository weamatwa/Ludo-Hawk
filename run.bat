@echo off
rem Starts the game with a relative path to the jar, from the folder this file is in.
rem The Java launcher on Windows can fail on a full path with letters outside the PC's code page
rem (for example a Hebrew folder name on an English Windows); a relative path works there too.
cd /d "%~dp0"

if not exist LudoHawk.jar (
    echo LudoHawk.jar is not in this folder. Extract the whole zip, or run build.bat first.
    pause
    exit /b 1
)

where javaw >nul 2>nul
if errorlevel 1 (
    echo Java was not found. Install Java 19 or newer, for example from https://adoptium.net,
    echo then run this file again.
    pause
    exit /b 1
)

start "" javaw -jar LudoHawk.jar
