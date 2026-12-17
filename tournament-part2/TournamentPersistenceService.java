package tournament.db;

import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Tournament;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * Coordinates multi-table persistence operations inside single JDBC transactions
 * and reloads Part 1 Tournament state cleanly without double-applying tie-break deltas.
 */
public class TournamentPersistenceService {
    private final TournamentDao tournamentDao;
    private final ParticipantDao participantDao;
    private final RoundDao roundDao;
    private final MatchDao matchDao;

    public TournamentPersistenceService() {
        this(new TournamentDao(), new ParticipantDao(), new RoundDao(), new MatchDao());
    }

    public TournamentPersistenceService(TournamentDao tournamentDao, ParticipantDao participantDao,
                                        RoundDao roundDao, MatchDao matchDao) {
        this.tournamentDao = tournamentDao;
        this.participantDao = participantDao;
        this.roundDao = roundDao;
        this.matchDao = matchDao;
    }

    /**
     * Persists a completed or in-progress round, all of its matches, and updated
     * participant standings (score + tie_break) inside a single JDBC transaction.
     */
    public int persistRoundWithResults(int tournamentId, Round round,
                                       Map<String, Integer> participantDbIdsByKey,
                                       List<Double> matchTieBreakDeltas,
                                       Map<Integer, double[]> updatedStandingsByDbId) {
        Connection conn = null;
        boolean originalAutoCommit = true;
        try {
            conn = DatabaseConnection.getConnection();
            originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            int roundDbId = roundDao.create(conn, tournamentId, round);

            List<Match> matches = round.getMatches();
            for (int i = 0; i < matches.size(); i++) {
                Match m = matches.get(i);
                Integer p1DbId = participantDbIdsByKey.get(m.getFirst().getId());
                if (p1DbId == null) {
                    throw new PersistenceException("TRANSACTION", "Match",
                            "Missing DB id for player " + m.getFirst().getId(), null);
                }
                Integer p2DbId = m.isBye() ? null : participantDbIdsByKey.get(m.getSecond().getId());
                if (!m.isBye() && p2DbId == null) {
                    throw new PersistenceException("TRANSACTION", "Match",
                            "Missing DB id for player " + m.getSecond().getId(), null);
                }

                double delta = (matchTieBreakDeltas != null && i < matchTieBreakDeltas.size())
                        ? matchTieBreakDeltas.get(i)
                        : 0.0;
                matchDao.create(conn, roundDbId, i + 1, p1DbId, p2DbId, m, delta);
            }

            if (updatedStandingsByDbId != null) {
                for (Map.Entry<Integer, double[]> entry : updatedStandingsByDbId.entrySet()) {
                    int pDbId = entry.getKey();
                    double score = entry.getValue()[0];
                    double tieBreak = entry.getValue()[1];
                    if (!participantDao.updateStandings(conn, pDbId, score, tieBreak)) {
                        throw new PersistenceException("TRANSACTION", "Participant#" + pDbId,
                                "Participant not found during standings update", null);
                    }
                }
            }

            conn.commit();
            return roundDbId;
        } catch (PersistenceException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException | RuntimeException e) {
            rollbackQuietly(conn);
            throw new PersistenceException("TRANSACTION", "Round#" + round.getNumber(), e);
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // Best-effort restore before closing
                }
                DatabaseConnection.closeQuietly(conn);
            }
        }
    }

    /**
     * Reloads a Tournament, its Participants, Rounds, and Matches into fresh domain objects.
     * Standings/tie-break totals in participants are not re-modified by match.tie_break_delta.
     */
    public Tournament reloadTournament(int tournamentId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            Tournament tournament = tournamentDao.findById(conn, tournamentId)
                    .orElseThrow(() -> new PersistenceException("RELOAD", "Tournament#" + tournamentId,
                            "Tournament not found", null));

            Map<Integer, Participant> participants = participantDao.findByTournamentId(conn, tournamentId);
            for (Participant p : participants.values()) {
                tournament.addParticipant(p);
            }

            if (tournamentDao.isStarted(conn, tournamentId)) {
                tournament.start();
            }

            Map<Integer, Round> rounds = roundDao.findByTournamentId(conn, tournamentId);
            for (Map.Entry<Integer, Round> entry : rounds.entrySet()) {
                int roundDbId = entry.getKey();
                Round round = entry.getValue();
                for (Match m : matchDao.findByRoundId(conn, roundDbId, participants)) {
                    round.addMatch(m);
                }
                tournament.restoreRound(round);
            }

            return tournament;
        } catch (SQLException e) {
            throw new PersistenceException("RELOAD", "Tournament#" + tournamentId, e);
        }
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
                // Preserve original exception
            }
        }
    }
}
