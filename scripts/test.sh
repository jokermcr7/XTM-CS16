#!/bin/sh
# Unit tests for the platform-independent core. Needs only a JDK.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -encoding utf-8 -d "$OUT" android/app/src/main/java/io/xtm/cs16/core/*.java tests/CoreTests.java
java -cp "$OUT" CoreTests
rm -rf "$OUT"
