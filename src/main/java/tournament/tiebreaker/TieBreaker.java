package tournament.tiebreaker;

import tournament.model.Participant;
import tournament.model.Tournament;

import java.util.Comparator;

/** Orders players that are level on points. */
public interface TieBreaker {

    /** Returns a comparator where the better player sorts first. */
    Comparator<Participant> comparator(Tournament t);
}
