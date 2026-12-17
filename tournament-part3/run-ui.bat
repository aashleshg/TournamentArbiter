@echo off
REM The Arbiter - Swing UI (Part 3). Double-click or run from any folder.
REM Needs: JDK 17+, MySQL running with sql\schema.sql loaded, db.properties in the repo root.
cd /d "%~dp0.."
if not exist lib\mysql-connector-j-9.1.0.jar (
  echo Missing lib\mysql-connector-j-9.1.0.jar - download it from Maven Central into the lib folder.
  pause & exit /b 1
)
if exist out rmdir /s /q out
dir /s /b tournament-part1\*.java tournament-part2\*.java tournament-part3\*.java > sources.txt
javac -encoding UTF-8 -d out -cp lib\mysql-connector-j-9.1.0.jar @sources.txt || (pause & exit /b 1)
del sources.txt
java -cp "out;lib\mysql-connector-j-9.1.0.jar" tournament.ui.ArbiterApp
