#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

MYSQL_JAR="$(ls lib/mysql-connector-j-*.jar 2>/dev/null | head -n 1 || true)"
if [[ -z "$MYSQL_JAR" ]]; then
  echo "Missing MySQL Connector/J jar in lib/ (e.g. lib/mysql-connector-j-8.4.0.jar)."
  exit 1
fi

rm -rf out && mkdir -p out
find src/main/java src/test/java -name "*.java" > sources.txt
javac -encoding UTF-8 -d out -cp "$MYSQL_JAR" @sources.txt
rm -f sources.txt

cp -r src/main/resources/* out/

MAIN_CLASS="${1:-tournament.ui.ArbiterApp}"
exec java -cp "out:$MYSQL_JAR" "$MAIN_CLASS"
