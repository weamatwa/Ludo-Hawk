@echo off
rem Builds both jars and puts together the folder to submit: release\SQAproject_HAWK.
rem Needs JDK 21 or newer on PATH and the JavaFX SDK in lib\javafx-sdk (see README).
rem Every run replaces the folder of the run before. Don't play or edit in it; copy it somewhere else first.
setlocal
cd /d "%~dp0"
set RELEASE=release
set OUT=%RELEASE%\SQAproject_HAWK
rem This file marks a folder this script made. Without it nothing is deleted.
set MARK=%RELEASE%\made_by_package_release.txt
set FX=lib\javafx-sdk

rem An old run must not be taken for this one, so it goes first.
if not exist "%OUT%" goto :build
if not exist "%MARK%" (
    echo %OUT% exists but wasn't made by this script. Move it away, then run this file again.
    exit /b 1
)
rmdir /s /q "%OUT%"
if exist "%OUT%" (
    echo %OUT% couldn't be deleted. Close the game and the windows that use it, then run this file again.
    exit /b 1
)

:build
call .\build.bat
if errorlevel 1 goto :failed
call .\build_skybound.bat
if errorlevel 1 goto :failed

if not exist "%RELEASE%" mkdir "%RELEASE%"
> "%MARK%" echo package_release.bat made the folder next to this file and replaces it on every run.
if not exist "%MARK%" goto :failed
mkdir "%OUT%"
if errorlevel 1 goto :failed

for %%d in (src test docs server supabase) do (
    call :copyFolder %%d
    if errorlevel 1 goto :failed
)
call :copyFolder %FX%
if errorlevel 1 goto :failed

for %%f in (LudoHawk.jar LudoHawk-Skybound.jar README.md hawk.ico ludo-hawk.ico supabase.properties.example
    build.bat build.sh build_skybound.bat run.bat run_skybound.bat test.bat test.sh package_release.bat) do (
    copy /y "%%f" "%OUT%\" >nul
    if errorlevel 1 goto :failed
)
copy /y "lib\junit-platform-console-standalone-*.jar" "%OUT%\lib\" >nul
if errorlevel 1 goto :failed

set SETTINGS=missing
if exist supabase.properties (
    copy /y supabase.properties "%OUT%\" >nul
    if errorlevel 1 goto :failed
    set SETTINGS=ok
    findstr /c:"REPLACE_ME" supabase.properties >nul && set SETTINGS=unfinished
)

echo.
echo Done: %OUT%
if %SETTINGS%==ok exit /b 0
echo.
echo ************************************************************************
if %SETTINGS%==missing echo WARNING: supabase.properties is missing, so it is NOT in the folder.
if %SETTINGS%==unfinished echo WARNING: supabase.properties still has REPLACE_ME in it.
echo Without it medium and hard games can't start and the admin can't log in.
echo Put the finished file next to this script and run it again before you
echo submit. supabase.properties.example shows what goes into it.
echo ************************************************************************
exit /b 0

rem Copies a folder to the same place in the package, without build output, tool folders, players' files
rem and private settings. robocopy returns 8 or more when something failed.
:copyFolder
robocopy "%~1" "%OUT%\%~1" /e /r:1 /w:1 /njh /njs /ndl /nfl /np ^
    /xd .git .github .wrangler .temp .branches node_modules "out*" ^
    /xf *.class src.zip .env .dev.vars supabase.properties "skybound_*" "history.csv*" "questions.csv*" admin.txt "hawk_hunt_*.png" >nul
if errorlevel 8 (
    echo %~1 couldn't be copied.
    exit /b 1
)
exit /b 0

:failed
echo.
echo Packaging failed. The folder %OUT% is missing or not complete: don't submit it.
exit /b 1
