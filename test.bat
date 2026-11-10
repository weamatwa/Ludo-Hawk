@echo off
rem Compiles src + test and runs all tests. Needs JDK 19 or newer on PATH.
setlocal
cd /d "%~dp0"

if exist out-test rmdir /s /q out-test
mkdir out-test

dir /s /b src\*.java test\*.java > out-test\sources.txt
javac --release 19 -encoding UTF-8 -d out-test @out-test\sources.txt
if errorlevel 1 (
    echo Test build failed.
    exit /b 1
)

java -cp out-test RunTests
