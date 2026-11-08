@echo off
rem Builds LudoHawk.jar in the project folder. Needs JDK 19 or newer on PATH.
rem The jar tool is called through java because some installs only put java/javac on PATH.
setlocal
cd /d "%~dp0"

if exist out rmdir /s /q out
mkdir out

dir /s /b src\*.java > out\sources.txt
javac --release 19 -encoding UTF-8 -d out @out\sources.txt
if errorlevel 1 (
    echo Build failed.
    exit /b 1
)
del out\sources.txt

java -m jdk.jartool/sun.tools.jar.Main --create --file LudoHawk.jar --main-class Controller.Main -C out .
if errorlevel 1 exit /b 1

echo Done: LudoHawk.jar
echo Run with: java -jar LudoHawk.jar
