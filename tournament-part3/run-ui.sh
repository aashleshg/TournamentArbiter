#!/usr/bin/env bash
# The Arbiter - Swing UI (Part 3). Needs JDK 17+, MySQL with sql/schema.sql loaded, db.properties in repo root.
set -e
cd "$(dirname "$0")/.."
JAR=lib/mysql-connector-j-9.1.0.jar
[ -f "$JAR" ] || { echo "Missing $JAR - download it from Maven Central into lib/"; exit 1; }
rm -rf out
javac -encoding UTF-8 -d out -cp "$JAR" $(find tournament-part1 tournament-part2 tournament-part3 -name '*.java')
java -cp "out:$JAR" tournament.ui.${1:-ArbiterApp}
