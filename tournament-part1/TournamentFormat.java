package tournament.format;

import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Tournament;

import java.util.List;

/** Decides how players are paired each round and when the event ends. */
public abstract class TournamentFormat {

    /** Builds the next round. Byes are returned as Match.bye(...). */
    public abstract Round createRound(Tournament t, int roundNumber);

    public abstract boolean isFinished(Tournament t);

    /** Gives the bye to the lowest-ranked player who has not had one yet. */
    protected Participant pickBye(List<Participant> rankedBestFirst, Tournament t) {
        for (int i = rankedBestFirst.size() - 1; i >= 0; i--) {
            Participant p = rankedBestFirst.get(i);
            if (!t.hadBye(p)) return p;
        }
        return rankedBestFirst.get(rankedBestFirst.size() - 1); // everyone has had one
    }
}
