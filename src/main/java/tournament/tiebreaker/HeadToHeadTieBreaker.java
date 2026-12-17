package tournament.tiebreaker;

import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Tournament;

import java.util.Comparator;

/** Whoever scored better in their games against each other goes first. Unplayed pairs are equal. */
public class HeadToHeadTieBreaker implements TieBreaker {

    @Override
    public Comparator<Participant> comparator(Tournament t) {
        return (a, b) -> {
            double diff = 0;
            for (Match m : t.matchesBetween(a, b)) {
                diff += m.scoreFor(a) - m.scoreFor(b);
            }
            return diff > 0 ? -1 : (diff < 0 ? 1 : 0);
        };
    }
}
