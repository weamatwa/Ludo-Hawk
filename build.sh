#!/bin/sh
# Builds LudoHawk.jar in the project folder. Needs JDK 19 or newer on PATH.
# The jar tool is called through java because some installs only put java/javac on PATH.
set -e
cd "$(dirname "$0")"

rm -rf out
mkdir out
# the classic jar: everything except the JavaFX Skybound screens
find src -name "*.java" -not -path "*/skybound/*" > out/sources.txt
javac --release 19 -encoding UTF-8 -d out @out/sources.txt
rm out/sources.txt

java -m jdk.jartool/sun.tools.jar.Main --create --file LudoHawk.jar --main-class Controller.Main -C out .
echo "Done: LudoHawk.jar"
echo "Run with: java -jar LudoHawk.jar"
