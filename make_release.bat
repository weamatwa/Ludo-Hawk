@echo off
rem Makes release\HAWK-Ludo.zip: everything needed to play, nothing to install but Java.
rem Needs a JDK on PATH and the JavaFX SDK in lib\javafx-sdk. Players' own files (accounts, saves) never go in.
setlocal
cd /d "%~dp0"
call .\build.bat
if errorlevel 1 exit /b 1
call .\build_skybound.bat
if errorlevel 1 exit /b 1

set OUT=release\HAWK-Ludo
if exist release rmdir /s /q release
mkdir "%OUT%\lib\javafx-sdk\lib" "%OUT%\lib\javafx-sdk\bin" "%OUT%\docs"
for %%f in (LudoHawk.jar LudoHawk-Skybound.jar "Play HAWK.bat" run.bat README.md) do (
    copy /y %%f "%OUT%" >nul
    if errorlevel 1 exit /b 1
)
copy /y docs\REQUIREMENTS.md "%OUT%\docs" >nul
if errorlevel 1 exit /b 1
rem Only the JavaFX parts the game uses. The web browser part alone is 80 MB.
for %%f in (javafx.base.jar javafx.graphics.jar javafx.controls.jar javafx.media.jar javafx.properties) do (
    copy /y lib\javafx-sdk\lib\%%f "%OUT%\lib\javafx-sdk\lib" >nul
    if errorlevel 1 exit /b 1
)
copy /y lib\javafx-sdk\bin\*.dll "%OUT%\lib\javafx-sdk\bin" >nul
if errorlevel 1 exit /b 1
del "%OUT%\lib\javafx-sdk\bin\jfxwebkit.dll"

java -m jdk.jartool/sun.tools.jar.Main --create --no-manifest --file release\HAWK-Ludo.zip -C release HAWK-Ludo
if errorlevel 1 exit /b 1
echo Done: release\HAWK-Ludo.zip
