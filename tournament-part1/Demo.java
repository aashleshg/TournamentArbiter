package tournament;

import tournament.exception.DuplicatePairingException;
import tournament.exception.IncompleteRoundException;
import tournament.format.KnockoutFormat;
import tournament.format.RoundRobinFormat;
import tournament.format.SwissFormat;
import tournament.format.TournamentFormat;
import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Tournament;
import tournament.tiebreaker.BuchholzTieBreaker;
import tournament.tiebreaker.HeadToHeadTieBreaker;
import tournament.tiebreaker.PointsDiffTieBreaker;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Console checkpoint: run this before touching JDBC or Swing. */
public class Demo {

    public static void main(String[] args) {
        swissChecks();
        roundRobinChecks();
        knockoutChecks();
        duplicateChecks();
        System.out.println("\nAll checks passed.");
    }

    static void swissChecks() {
        System.out.println("== Swiss (5 players, 3 rounds) ==");
        Tournament t = new Tournament("Swiss", new SwissFormat(3),
                List.of(new BuchholzTieBreaker(), new HeadToHeadTieBreaker(), new PointsDiffTieBreaker()));
        for (int i = 1; i <= 5; i++) {
            t.addParticipant(new Participant("p" + i, "Player" + i, 1500 - i * 50, i));
        }
        t.start();

        expectThrows(IllegalStateException.class,
                () -> t.addParticipant(new Participant("x", "Late", 1000, 9)),
                "no players can join after start");
        expectThrows(IllegalStateException.class,
                () -> t.getParticipants().get(0).setRating(2000),
                "rating is locked after start");

        Round r1 = t.nextRound();
        check(r1.getMatches().size() == 3, "5 players => 2 games + 1 bye in round 1");
        check(r1.getMatches().stream().filter(Match::isBye).count() == 1, "exactly one bye per round");
        expectThrows(IncompleteRoundException.class, t::nextRound,
                "cannot pair round 2 while round 1 is unfinished");

        playRound(r1);
        playRound(t.nextRound());
        playRound(t.nextRound());
        check(t.isFinished(), "tournament finishes after 3 rounds");
        expectThrows(IllegalStateException.class, t::nextRound, "no round 4 after finish");

        Set<Participant> byeRecipients = new HashSet<>();
        int byeCount = 0;
        for (Round r : t.getRounds()) {
            for (Match m : r.getMatches()) {
                if (m.isBye()) {
                    byeRecipients.add(m.getFirst());
                    byeCount++;
                }
            }
        }
        check(byeCount == 3 && byeRecipients.size() == 3, "each bye goes to a different player");

        System.out.println("Standings:");
        for (Participant p : t.standings()) {
            System.out.println("  " + p.getName() + "  " + t.pointsOf(p));
        }
    }

    static void roundRobinChecks() {
        System.out.println("== Round robin (4 players) ==");
        Tournament t = new Tournament("RR", new RoundRobinFormat(), List.of());
        for (int i = 1; i <= 4; i++) {
            t.addParticipant(new Participant("r" + i, "RR" + i, 1500, i));
        }
        t.start();
        while (!t.isFinished()) {
            playRound(t.nextRound());
        }
        int total = t.getRounds().stream().mapToInt(r -> r.getMatches().size()).sum();
        check(t.roundCount() == 3, "4-player round robin takes 3 rounds");
        check(total == 6, "every pair meets exactly once (6 games)");
    }

    static void knockoutChecks() {
        System.out.println("== Knockout (4 players) ==");
        Tournament t = new Tournament("KO", new KnockoutFormat(), List.of());
        for (int i = 1; i <= 4; i++) {
            t.addParticipant(new Participant("k" + i, "Seed" + i, 1500, i));
        }
        t.start();
        playRound(t.nextRound());
        playRound(t.nextRound());
        check(t.isFinished(), "knockout ends when one player remains");
        Match finalMatch = t.getRounds().get(1).getMatches().get(0);
        check(finalMatch.getFirst().getSeed() == 1 && finalMatch.getSecond().getSeed() == 2,
                "final is seed 1 vs seed 2 (top seeds win the first-round games)");
    }

    static void duplicateChecks() {
        System.out.println("== Duplicate pairing guard ==");
        TournamentFormat sameGameEveryRound = new TournamentFormat() {
            @Override
            public Round createRound(Tournament t, int roundNumber) {
                Round r = new Round(roundNumber);
                r.addMatch(new Match(t.getParticipants().get(0), t.getParticipants().get(1)));
                return r;
            }

            @Override
            public boolean isFinished(Tournament t) {
                return t.roundCount() >= 2;
            }
        };
        Tournament t = new Tournament("Bad", sameGameEveryRound, List.of());
        t.addParticipant(new Participant("d1", "D1", 1500, 1));
        t.addParticipant(new Participant("d2", "D2", 1500, 2));
        t.start();
        playRound(t.nextRound());
        expectThrows(DuplicatePairingException.class, t::nextRound,
                "a repeat pairing is rejected");
    }

    static void playRound(Round r) {
        for (Match m : r.getMatches()) {
            if (!m.isCompleted()) {
                m.win(m.getFirst()); // first seat always wins: deterministic
            }
        }
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("FAILED: " + what);
        System.out.println("  ok  " + what);
    }

    static void expectThrows(Class<? extends RuntimeException> type, Runnable action, String what) {
        try {
            action.run();
        } catch (RuntimeException e) {
            check(type.isInstance(e), what + " (got " + e.getClass().getSimpleName() + ")");
            return;
        }
        throw new AssertionError("FAILED (no exception): " + what);
    }
}
