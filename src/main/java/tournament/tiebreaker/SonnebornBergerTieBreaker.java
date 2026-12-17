package tournament.tiebreaker;

import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Scoring;
import tournament.model.Tournament;

import java.util.Comparator;

/**
 * Sonneborn-Berger: sum of defeated opponents' scores plus half of drawn opponents' scores.
 * Byes are skipped. Higher is better.
 */
public class SonnebornBergerTieBreaker implements TieBreaker {

    @Override
    public Comparator<Participant> comparator(Tournament t) {
        return Comparator.<Participant>comparingDouble(p -> sonnebornBerger(p, t)).reversed();
    }

    public static double sonnebornBerger(Participant p, Tournament t) {
        double sb = 0.0;
        for (Match m : t.matchesOf(p)) {
            if (m.isBye()) continue;
            double score = m.scoreFor(p);
            double oppPoints = t.pointsOf(m.opponentOf(p));
            if (score == Scoring.WIN) {
                sb += oppPoints;
            } else if (score == Scoring.DRAW) {
                sb += 0.5 * oppPoints;
            }
        }
        return sb;
    }
}
