@echo off
rem Compiles src + test and runs all tests: the TestKit checks, then the JUnit 5 tests.
rem Needs JDK 19 or newer on PATH. JUnit comes from lib\ and is only used here, not in LudoHawk.jar.
setlocal
cd /d "%~dp0"
set JUNIT=lib\junit-platform-console-standalone-1.10.2.jar
rem The Skybound screens need JavaFX (lib\javafx-sdk). Without it they are left out and everything else is still
rem built and tested.
set FXLIB=lib\javafx-sdk\lib
set FX=
if exist "%FXLIB%\javafx.controls.jar" set FX=;%FXLIB%\javafx.base.jar;%FXLIB%\javafx.graphics.jar;%FXLIB%\javafx.controls.jar

if exist out-test rmdir /s /q out-test
mkdir out-test

rem The list holds relative paths only: absolute ones break javac when the folder
rem name has a space (the argument file splits there) or non-ASCII letters
rem (cmd writes the file in the OEM code page, javac reads it as UTF-8).
type nul > out-test\sources.txt
call :listSources src
call :listSources test
javac --release 19 -encoding UTF-8 -cp "%JUNIT%%FX%" -d out-test @out-test\sources.txt
if errorlevel 1 (
    echo Test build failed.
    exit /b 1
)

java -cp out-test RunTests
set CHECKS=%errorlevel%

echo.
echo == JUnit tests
rem The suites in test\junit\Suites hold the same tests, so they are left out here: each test runs once.
java -jar "%JUNIT%" execute --class-path "out-test%FX%" --scan-class-path --exclude-engine=junit-platform-suite --disable-banner --details=summary
set JUNIT_RESULT=%errorlevel%

if not %CHECKS%==0 exit /b 1
if not %JUNIT_RESULT%==0 exit /b 1
echo.
echo All tests passed.
exit /b 0

rem Appends every .java file under the given folder to out-test\sources.txt, as a path relative to this folder.
:listSources
for %%f in ("%~1\*.java") do echo %%~f>> out-test\sources.txt
for /d %%d in ("%~1\*") do (
    if /i "%%~nxd"=="skybound" (
        if defined FX call :listSources "%%~d"
    ) else (
        call :listSources "%%~d"
    )
)
exit /b 0
