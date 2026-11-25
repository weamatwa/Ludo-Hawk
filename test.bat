@echo off
rem Compiles src + test and runs all tests: the TestKit checks, then the JUnit 5 tests.
rem Needs JDK 19 or newer on PATH. JUnit comes from lib\ and is only used here, not in LudoHawk.jar.
setlocal
cd /d "%~dp0"
set JUNIT=lib\junit-platform-console-standalone-1.10.2.jar

if exist out-test rmdir /s /q out-test
mkdir out-test

dir /s /b src\*.java test\*.java > out-test\sources.txt
javac --release 19 -encoding UTF-8 -cp "%JUNIT%" -d out-test @out-test\sources.txt
if errorlevel 1 (
    echo Test build failed.
    exit /b 1
)

java -cp out-test RunTests
set CHECKS=%errorlevel%

echo.
echo == JUnit tests
java -jar "%JUNIT%" execute --class-path out-test --scan-class-path --disable-banner --details=summary
set JUNIT_RESULT=%errorlevel%

if not %CHECKS%==0 exit /b 1
if not %JUNIT_RESULT%==0 exit /b 1
echo.
echo All tests passed.
