#!/bin/sh
# Compiles src + test and runs all tests: the TestKit checks, then the JUnit 5 tests.
# Needs JDK 19 or newer on PATH. JUnit comes from lib/ and is only used here, not in LudoHawk.jar.
cd "$(dirname "$0")" || exit 1
JUNIT=lib/junit-platform-console-standalone-1.10.2.jar
# The Skybound screens need JavaFX (lib/javafx). Without it they are left out; everything else is still tested.
FXLIB=lib/javafx
FX=""
if [ -f "$FXLIB/javafx.controls.jar" ]; then
    SEP=":"; case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";";; esac
    FX="$SEP$FXLIB/javafx.base.jar$SEP$FXLIB/javafx.graphics.jar$SEP$FXLIB/javafx.controls.jar"
    # what JavaFX has for Linux and Mac; the game's jar has it too
    FX="$FX$SEP$FXLIB/javafx.other-systems.jar"
fi

rm -rf out-test
mkdir out-test
if [ -n "$FX" ]; then
    find src test -name "*.java" > out-test/sources.txt
else
    find src test -name "*.java" -not -path "*/skybound/*" > out-test/sources.txt
fi
javac --release 19 -encoding UTF-8 -cp "$JUNIT$FX" -d out-test @out-test/sources.txt || { echo "Test build failed."; exit 1; }

java -cp out-test RunTests
checks=$?

echo
echo "== JUnit tests"
# The suites in test/junit/Suites hold the same tests, so they are left out here: each test runs once.
java -jar "$JUNIT" execute --class-path "out-test$FX" --scan-class-path --exclude-engine=junit-platform-suite --disable-banner --details=summary
junit=$?

[ "$checks" -eq 0 ] && [ "$junit" -eq 0 ] || exit 1
echo
echo "All tests passed."
