# TournamentArbiter

Desktop tournament management application combining:
- **Part 1 (`tournament.model`, `tournament.format`, `tournament.tiebreaker`, `tournament.exception`)**: Swiss, Round-Robin, and Knockout pairing engines, scoring, and tie-breakers.
- **Part 2 (`tournament.db`, `sql/schema.sql`)**: MySQL 8 schema, JDBC DAOs, and transactional persistence layer.
- **Part 3 (`tournament.ui`)**: Swing desktop UI and controller.

## Project Structure
```text
src/main/java/tournament/
├── Demo.java
├── model/          Tournament, Participant, Round, Match, Scoring
├── format/         TournamentFormat, SwissFormat, RoundRobinFormat, KnockoutFormat
├── tiebreaker/     TieBreaker, BuchholzTieBreaker, HeadToHeadTieBreaker, PointsDiffTieBreaker
├── exception/      DuplicatePairingException, IncompleteRoundException
├── db/             DatabaseConnection, PersistenceException, DAOs, TournamentPersistenceService
└── ui/             ArbiterApp, ArbiterController, SetupPanel, TournamentPanel, Dialogs, Theme, HeroBanner
src/main/resources/
├── fonts/
└── images/
src/test/java/tournament/
├── db/TournamentPersistenceCheckpoint.java
└── ui/UiCheckpoint.java
sql/schema.sql
```

## Setup & Run

1. **Load the MySQL schema** (once):
   ```powershell
   mysql -u root -p -e "source sql/schema.sql"
   ```
2. **Configure DB credentials** — copy `db.properties.example` to `db.properties` and set your password (or set `DB_URL`, `DB_USER`, `DB_PASSWORD`).
3. **Add MySQL Connector/J** — place `mysql-connector-j-*.jar` in `lib/` (e.g., `lib/mysql-connector-j-8.4.0.jar`).
4. **Launch the Swing UI**:
   - Windows: `.\run-ui.bat`
   - Linux/macOS: `./run-ui.sh`
   - Maven: `mvn compile exec:java`

## Run Checkpoints
```powershell
.\run-ui.bat tournament.Demo
.\run-ui.bat tournament.db.TournamentPersistenceCheckpoint
.\run-ui.bat tournament.ui.UiCheckpoint
```
