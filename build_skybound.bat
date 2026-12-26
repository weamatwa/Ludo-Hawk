@echo off
rem Builds LudoHawk-Skybound.jar: the whole game, with the 3D screens, the classic ones, and JavaFX inside.
rem The one jar is all a player needs besides Java 19 or newer. Building needs a JDK, 19 or newer, on PATH.
setlocal
cd /d "%~dp0"
set FX=lib\javafx
for %%m in (other-systems base graphics controls media) do if not exist "%FX%\javafx.%%m.jar" (
    echo %FX%\javafx.%%m.jar is missing. It is part of the project, see lib\javafx\README.md.
    exit /b 1
)

if exist out-sky rmdir /s /q out-sky
mkdir out-sky
rem JavaFX 21 goes in first, with its parts for Linux and Mac. Without its module files it is a plain part of the jar.
pushd out-sky
for %%m in (other-systems base graphics controls media) do (
    java -m jdk.jartool/sun.tools.jar.Main --extract --file ..\%FX%\javafx.%%m.jar
    if errorlevel 1 (popd & exit /b 1)
)
if exist module-info.class del module-info.class
if exist META-INF rmdir /s /q META-INF
popd

type nul > out-sky\sources.txt
call :listSources src
javac --release 19 -encoding UTF-8 -cp "%FX%\javafx.base.jar;%FX%\javafx.graphics.jar;%FX%\javafx.controls.jar;%FX%\javafx.media.jar" -d out-sky @out-sky\sources.txt
if errorlevel 1 (
    echo Build failed. Building needs JDK 19 or newer.
    exit /b 1
)
del out-sky\sources.txt
rem The logo and the icons go into the jar too.
xcopy /q /y /i "src\View\skybound\art\logo" "out-sky\View\skybound\art\logo" >nul
if errorlevel 1 exit /b 1
java -m jdk.jartool/sun.tools.jar.Main --create --file LudoHawk-Skybound.jar --main-class Controller.skybound.SkyboundMain -C out-sky .
if errorlevel 1 exit /b 1
echo Done: LudoHawk-Skybound.jar
echo Run with: java -jar LudoHawk-Skybound.jar  (or double-click it, or "Play HAWK.bat")
exit /b 0

:listSources
for %%f in ("%~1\*.java") do echo %%~f>> out-sky\sources.txt
for /d %%d in ("%~1\*") do call :listSources "%%~d"
exit /b 0
