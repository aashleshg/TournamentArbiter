package tournament.tiebreaker;

import tournament.model.Participant;
import tournament.model.Tournament;

import java.util.Comparator;

/** Sum of the points scored by each player's opponents. Higher is better. */
public class BuchholzTieBreaker implements TieBreaker {

    @Override
    public Comparator<Participant> comparator(Tournament t) {
        return Comparator.<Participant>comparingDouble(p -> buchholz(p, t)).reversed();
    }

    static double buchholz(Participant p, Tournament t) {
        return t.opponentsOf(p).stream().mapToDouble(t::pointsOf).sum();
    }
}
