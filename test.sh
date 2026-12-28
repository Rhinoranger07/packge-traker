#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
OUT=$(mktemp -d)
P=src/com/packagetracker/app
javac -d "$OUT" $P/Pkg.java $P/Csv.java $P/ScanArea.java $P/Schema.java test/LogicTest.java
java -cp "$OUT" LogicTest
rm -rf "$OUT"
