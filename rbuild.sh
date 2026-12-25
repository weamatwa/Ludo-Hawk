#!/bin/bash
# Local tool for the riders branch and its worktrees. Usage: rbuild.sh build | test <Class>... | run <flags>
cd "$(dirname "$0")"; L="${FXDIR:-C:/Users/mohammed majdoub/OneDrive/Desktop/HAWK_Skybound_Lab/game/lib/javafx-sdk/lib}"
F="$L/javafx.base.jar;$L/javafx.graphics.jar;$L/javafx.controls.jar;$L/javafx.media.jar"; J=lib/junit-platform-console-standalone-1.10.2.jar; O=out-riders
cmd=$1; shift
case $cmd in
build) rm -rf $O; mkdir $O; find src test -name '*.java' > $O/s.txt
  javac --release 19 -encoding UTF-8 -cp "$J;$F" -d $O @$O/s.txt && cp -r src/View/skybound/art/logo $O/View/skybound/art/ && echo BUILD OK;;
test) A=(); for c in "$@"; do A+=(-c "$c"); done
  timeout 110 java -jar $J execute --class-path "$O;$F" "${A[@]}" --disable-banner --details=summary 2>&1 | grep -vE '^$|WARN|containers';;
run) timeout ${T:-100} java $JOPT --module-path "$L" --add-modules javafx.controls,javafx.media -cp $O Controller.skybound.SkyboundMain "$@" 2>&1 | grep -v WARN;;
esac
