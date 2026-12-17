package tournament.tiebreaker;

import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Tournament;

import java.util.Comparator;

/** Sum of (own score - opponent score) over played games. Byes are skipped. Higher is better. */
public class PointsDiffTieBreaker implements TieBreaker {

    @Override
    public Comparator<Participant> comparator(Tournament t) {
        return Comparator.<Participant>comparingDouble(p -> pointsDiff(p, t)).reversed();
    }

    static double pointsDiff(Participant p, Tournament t) {
        double diff = 0;
        for (Match m : t.matchesOf(p)) {
            if (!m.isBye()) {
                diff += m.scoreFor(p) - m.scoreFor(m.opponentOf(p));
            }
        }
        return diff;
    }
}
