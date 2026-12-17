#!/bin/sh
# Compiles src + test and runs all tests: the TestKit checks, then the JUnit 5 tests.
# Needs JDK 19 or newer on PATH. JUnit comes from lib/ and is only used here, not in LudoHawk.jar.
cd "$(dirname "$0")" || exit 1
JUNIT=lib/junit-platform-console-standalone-1.10.2.jar

rm -rf out-test
mkdir out-test
find src test -name "*.java" > out-test/sources.txt
javac --release 19 -encoding UTF-8 -cp "$JUNIT" -d out-test @out-test/sources.txt || { echo "Test build failed."; exit 1; }

java -cp out-test RunTests
checks=$?

echo
echo "== JUnit tests"
# The suites in test/junit/Suites hold the same tests, so they are left out here: each test runs once.
java -jar "$JUNIT" execute --class-path out-test --scan-class-path --exclude-engine=junit-platform-suite --disable-banner --details=summary
junit=$?

[ "$checks" -eq 0 ] && [ "$junit" -eq 0 ] || exit 1
echo
echo "All tests passed."
