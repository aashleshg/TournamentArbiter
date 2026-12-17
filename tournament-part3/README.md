# Part 3 — Swing Desktop UI (package `tournament.ui`)

Built on top of Part 1 (`tournament.model / format / tiebreaker / exception`) and
Part 2 (`tournament.db`). Part 1 and Part 2 are used as they are; nothing in them was changed.

## Run it
1. Start MySQL and load the schema once: `mysql -u root -p < sql/schema.sql`
2. Copy `db.properties.example` to `db.properties` in the repo root and set your password.
3. Put `mysql-connector-j-9.1.0.jar` in `lib/` (the folder is git-ignored).
4. Windows: double-click `tournament-part3\run-ui.bat`. Linux/Mac: `tournament-part3/run-ui.sh`.

If MySQL is not reachable, the app says so and runs **offline** (nothing is saved).

## Files (7 classes)
| Class | Job |
|---|---|
| `ArbiterApp` | `main()`. One `JFrame`, two screens switched with a `CardLayout`. |
| `SetupPanel` | Screen 1: name, format, Swiss rounds, tie-breaker order, players table, saved list (Open / Delete). |
| `TournamentPanel` | Screen 2: live standings `JTable`, current round (result `JComboBox` per board), round history tabs, "Generate next round". |
| `ArbiterController` | The only class that touches the backend. It changes the `Tournament`, then saves with the DAOs in **one transaction**. It also keeps the DB ids for the Part 1 objects. |
| `Dialogs` | Turns each exception into a friendly message box. |
| `Theme`, `HeroBanner` | Colours, fonts, buttons, tables, and the black/red banner with the judge. |
| `UiCheckpoint` | Automated end-to-end checkpoint (`run-ui.sh UiCheckpoint`). |

## How one action flows
`JComboBox` picks "Alice wins" → `TournamentPanel.recordResult` → `ArbiterController.recordResult`
→ `match.win(alice)` (Part 1) → one JDBC transaction: `MatchDao.update`, `ParticipantDao.updateStandings`
for every player, `RoundDao.updateStatus("COMPLETED")` when the round is done, `TournamentDao.update`
→ `refresh()` redraws everything from `tournament.standings()` (the chained comparator).

## Exceptions → dialogs
| Exception | Dialog title | When |
|---|---|---|
| `IncompleteRoundException` | Round not finished | "Generate next round" while results are still open |
| `DuplicatePairingException` | Rematch blocked | No pairing without a rematch exists (e.g. 4-player Swiss with 4 rounds) |
| `IllegalStateException` | Not allowed right now | e.g. changing a locked result |
| `IllegalArgumentException` | Check your input | blank name, fewer than 2 players, duplicate player names |
| `PersistenceException` | Database problem | MySQL down mid-game → the app keeps playing offline |

The backend checks the rules first and throws before it changes anything, so a refused action leaves the screen unchanged.

## Decisions to tell the team about
* **Knockout has no "Draw" option.** In `KnockoutFormat` a draw leaves both players alive, so the next round would pair them again and fail with a rematch.
* **Results are final once entered.** `Match.win/draw` refuse a second result, so the dropdown becomes a "RESULT LOCKED" score.
* **Duplicate player names are checked in the UI.** `Tournament.addParticipant` does not check them.
* **`tie_break` column** stores the first numeric tie-breaker (Buchholz or Points Diff). Head-to-Head has no single number.
* **`tie_break_delta`** = first player's score − second player's score (0 for a bye).
* Match ids are read back with one small `SELECT id FROM matches WHERE round_id=? ORDER BY board_number` query, because `persistRoundWithResults` returns only the round id.

## Checkpoint result
The checkpoint ran on MySQL 8 and all 31 checks passed. It covers:
* a 9-player Swiss with 4 rounds: four different byes, draws that create ties, and the champion.
* MySQL rows matching the live standings, with byes stored as `player2_id NULL` and `'BYE'`.
* reopening the tournament from MySQL, with identical standings.
* the rematch block.
* a 5-player knockout with a bye, OUT badges and one winner.
* the invalid actions shown as dialogs.
