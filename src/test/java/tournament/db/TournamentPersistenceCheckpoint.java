package tournament.db;

import tournament.format.SwissFormat;
import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Scoring;
import tournament.model.Tournament;
import tournament.tiebreaker.BuchholzTieBreaker;
import tournament.tiebreaker.HeadToHeadTieBreaker;
import tournament.tiebreaker.PointsDiffTieBreaker;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * End-to-end checkpoint verification for Part 2 wired directly to Part 1's tournament.model classes.
 */
public class TournamentPersistenceCheckpoint {

    public static void main(String[] args) {
        TournamentDao tournamentDao = new TournamentDao();
        ParticipantDao participantDao = new ParticipantDao();
        RoundDao roundDao = new RoundDao();
        MatchDao matchDao = new MatchDao();
        TournamentPersistenceService service = new TournamentPersistenceService(
                tournamentDao, participantDao, roundDao, matchDao);

        Integer tournamentDbId = null;
        try {
            System.out.println("1. Testing CRUD across all four tables...");
            Tournament t = new Tournament(
                    "Swiss Checkpoint 2026",
                    new SwissFormat(3),
                    List.of(new BuchholzTieBreaker(), new HeadToHeadTieBreaker(), new PointsDiffTieBreaker())
            );
            for (int i = 1; i <= 5; i++) {
                t.addParticipant(new Participant("p" + i, "Player" + i, 1500 - i * 50, i));
            }
            t.start();

            tournamentDbId = tournamentDao.create(t);
            assertTrue(tournamentDbId > 0, "Tournament DB ID should be generated");
            assertTrue(tournamentDao.update(tournamentDbId, t), "Tournament update should succeed");
            assertTrue(tournamentDao.findById(tournamentDbId).isPresent(), "Tournament should be found");

            Map<String, Integer> playerDbIds = new HashMap<>();
            Map<Integer, Participant> participantsByDbId = new HashMap<>();
            for (Participant p : t.getParticipants()) {
                int pDbId = participantDao.create(tournamentDbId, p, 0.0, 0.0);
                assertTrue(pDbId > 0, "Participant DB ID should be generated");
                playerDbIds.put(p.getId(), pDbId);
                participantsByDbId.put(pDbId, p);
            }

            // Standalone Round + Match CRUD check + delete
            Round tempRound = new Round(99);
            int tempRoundDbId = roundDao.create(tournamentDbId, tempRound);
            assertTrue(roundDao.updateStatus(tempRoundDbId, "COMPLETED"), "Round update should succeed");
            Participant firstP = t.getParticipants().get(0);
            Participant secondP = t.getParticipants().get(1);
            Match tempMatch = new Match(firstP, secondP);
            int tempMatchDbId = matchDao.create(tempRoundDbId, 1,
                    playerDbIds.get(firstP.getId()), playerDbIds.get(secondP.getId()), tempMatch, 0.0);
            tempMatch.draw();
            assertTrue(matchDao.update(tempMatchDbId, tempRoundDbId, 1,
                    playerDbIds.get(firstP.getId()), playerDbIds.get(secondP.getId()), tempMatch, 0.25),
                    "Match update should succeed");
            assertTrue(matchDao.delete(tempMatchDbId), "Match delete should succeed");
            assertTrue(roundDao.delete(tempRoundDbId), "Round delete should succeed");

            System.out.println("2. Testing transactional persistence of Round 1 (with BYE + tie_break_delta)...");
            Round round1 = t.nextRound();
            for (Match m : round1.getMatches()) {
                if (!m.isCompleted()) {
                    m.win(m.getFirst());
                }
            }

            List<Double> deltas = List.of(0.5, 1.5, 1.0);
            Map<Integer, double[]> standings = new HashMap<>();
            for (Participant p : t.getParticipants()) {
                int pDbId = playerDbIds.get(p.getId());
                double pts = t.pointsOf(p);
                double tb = pts * 1.5;
                standings.put(pDbId, new double[]{pts, tb});
            }

            int round1DbId = service.persistRoundWithResults(
                    tournamentDbId, round1, playerDbIds, deltas, standings);
            assertTrue(round1DbId > 0, "Round 1 DB ID should be generated");

            System.out.println("3. Simulating app restart: reloading into fresh Part 1 Tournament...");
            Tournament reloaded = service.reloadTournament(tournamentDbId);
            assertEquals(t.getName(), reloaded.getName(), "Tournament name mismatch");
            assertTrue(reloaded.isStarted(), "Reloaded tournament should be started");
            assertEquals(5, reloaded.getParticipants().size(), "Should reload 5 participants");
            assertEquals(1, reloaded.roundCount(), "Should reload 1 round");

            Round reloadedRound1 = reloaded.getRounds().get(0);
            assertTrue(reloadedRound1.isComplete(), "Reloaded round 1 should be complete");
            assertEquals(3, reloadedRound1.getMatches().size(), "5 players => 3 matches (2 games + 1 bye)");

            long byeCount = reloadedRound1.getMatches().stream().filter(Match::isBye).count();
            assertEquals(1L, byeCount, "Exactly 1 BYE match expected");

            Match reloadedBye = reloadedRound1.getMatches().stream()
                    .filter(Match::isBye)
                    .findFirst()
                    .orElseThrow();
            assertTrue(reloadedBye.getSecond() == null, "BYE match second participant must be null");
            assertTrue(reloadedBye.isCompleted(), "BYE match must be completed");
            assertDoubleEquals(Scoring.WIN, reloadedBye.scoreFor(reloadedBye.getFirst()), "BYE awards WIN");

            for (Participant p : reloaded.getParticipants()) {
                int pDbId = playerDbIds.get(p.getId());
                double expectedPts = t.pointsOf(p);
                assertDoubleEquals(expectedPts, reloaded.pointsOf(p), "Reloaded points mismatch for " + p.getId());
                assertDoubleEquals(expectedPts, participantDao.getPersistedScore(pDbId),
                        "Persisted score mismatch for " + p.getId());
                assertDoubleEquals(expectedPts * 1.5, participantDao.getPersistedTieBreak(pDbId),
                        "Persisted tie_break must not double-apply on reload for " + p.getId());
            }

            System.out.println("4. Testing transaction rollback on failure...");
            Round round2 = t.nextRound();
            for (Match m : round2.getMatches()) {
                if (!m.isCompleted()) {
                    m.draw();
                }
            }

            Map<Integer, double[]> failingStandings = new HashMap<>();
            int p1DbId = playerDbIds.get(firstP.getId());
            double p1ScoreBeforeRollback = participantDao.getPersistedScore(p1DbId);
            failingStandings.put(p1DbId, new double[]{99.0, 99.0});
            failingStandings.put(-99999, new double[]{1.0, 1.0}); // non-existent participant triggers rollback

            boolean rolledBack = false;
            try {
                service.persistRoundWithResults(tournamentDbId, round2, playerDbIds, List.of(0.25), failingStandings);
            } catch (PersistenceException expected) {
                rolledBack = true;
            }
            assertTrue(rolledBack, "Expected PersistenceException to trigger rollback");

            Tournament afterRollback = service.reloadTournament(tournamentDbId);
            assertEquals(1, afterRollback.roundCount(), "Rolled-back Round 2 must not be persisted");
            assertDoubleEquals(p1ScoreBeforeRollback, participantDao.getPersistedScore(p1DbId),
                    "Rolled-back participant score must remain unchanged");

            System.out.println("ALL CHECKPOINT VERIFICATIONS PASSED!");
        } finally {
            if (tournamentDbId != null && tournamentDbId > 0) {
                tournamentDao.delete(tournamentDbId);
            }
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void assertDoubleEquals(double expected, double actual, String message) {
        if (Math.abs(expected - actual) > 1e-9) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }
}
