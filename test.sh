#!/bin/sh
# Compiles src + test and runs all tests. Needs JDK 19 or newer on PATH.
set -e
cd "$(dirname "$0")"

rm -rf out-test
mkdir out-test
find src test -name "*.java" > out-test/sources.txt
javac --release 19 -encoding UTF-8 -d out-test @out-test/sources.txt

java -cp out-test RunTests
