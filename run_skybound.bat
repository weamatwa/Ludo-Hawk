@echo off
rem Starts HAWK Skybound. Add --classic to open the original screens instead.
rem Uses a relative path to the jar, from the folder this file is in (see run.bat for why).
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
start "" javaw --module-path lib\javafx-sdk\lib --add-modules javafx.controls,javafx.media -jar LudoHawk-Skybound.jar %*
