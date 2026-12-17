package tournament.format;

import tournament.exception.DuplicatePairingException;
import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Tournament;

import java.util.ArrayList;
import java.util.List;

/** Players are paired with others on similar scores who they have not met yet. */
public class SwissFormat extends TournamentFormat {

    private final int totalRounds;

    public SwissFormat(int totalRounds) {
        this.totalRounds = totalRounds;
    }

    public int getTotalRounds() {
        return totalRounds;
    }

    @Override
    public boolean isFinished(Tournament t) {
        return t.roundCount() >= totalRounds;
    }

    @Override
    public Round createRound(Tournament t, int roundNumber) {
        List<Participant> pool = new ArrayList<>(t.standings());
        Round round = new Round(roundNumber);

        if (pool.size() % 2 == 1) {
            Participant bye = pickBye(pool, t);
            pool.remove(bye);
            round.addMatch(Match.bye(bye));
        }

        List<Match> pairs = new ArrayList<>();
        if (!pairRecursive(pool, pairs, t)) {
            throw new DuplicatePairingException("No pairing without repeats exists for round " + roundNumber);
        }
        pairs.forEach(round::addMatch);
        return round;
    }

    /** Backtracking: pairs the first player with some unmet opponent, then recurses. */
    private boolean pairRecursive(List<Participant> pool, List<Match> out, Tournament t) {
        if (pool.isEmpty()) return true;
        Participant a = pool.get(0);
        for (int i = 1; i < pool.size(); i++) {
            Participant b = pool.get(i);
            if (t.hasPlayed(a, b)) continue;

            List<Participant> rest = new ArrayList<>(pool);
            rest.remove(i);
            rest.remove(0);

            out.add(new Match(a, b));
            if (pairRecursive(rest, out, t)) return true;
            out.remove(out.size() - 1);
        }
        return false;
    }
}
