#!/bin/bash
# Builds the desktop window: desktop/build.sh [out folder]. Needs a JDK, 25 or newer.
set -euo pipefail
out=$(realpath -m "${1:-$(dirname "$0")/out}")
cd "$(dirname "$0")/.."
classes=$(mktemp -d); trap 'rm -rf "$classes"' EXIT
app=app/src/main/java/io/github/seandettmann/schoolbag
x="java.desktop/sun.awt java.desktop/sun.awt.X11"   # X11Touches asks them for the window's X id
javac -nowarn -source 25 -target 25 -encoding UTF-8 -d "$classes" $(printf -- '--add-exports %s=ALL-UNNAMED ' $x) \
    $app/core/*.java $app/{App,Poller,HudPresenter}.java app/dev/DesktopPainter.java $(find desktop/src -name '*.java')
mkdir -p "$out"
printf 'Main-Class: io.github.seandettmann.schoolbag.Main\nAdd-Exports: %s\nEnable-Native-Access: ALL-UNNAMED\n' "$x" |
    jar cfm "$out/schoolbag.jar" /dev/stdin -C "$classes" .
cp desktop/isaac.sh "$out/"
