package tournament.format;

import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Tournament;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Single elimination. Survivors are paired by seed (1 vs last, 2 vs second-last...).
 * With an odd count, the top remaining seed gets a bye. A draw leaves both players alive,
 * so it must be resolved before the next round.
 */
public class KnockoutFormat extends TournamentFormat {

    @Override
    public boolean isFinished(Tournament t) {
        return remaining(t).size() <= 1;
    }

    @Override
    public Round createRound(Tournament t, int roundNumber) {
        List<Participant> alive = remaining(t);
        Round round = new Round(roundNumber);

        if (alive.size() % 2 == 1) {
            round.addMatch(Match.bye(alive.remove(0)));
        }
        for (int i = 0, j = alive.size() - 1; i < j; i++, j--) {
            round.addMatch(new Match(alive.get(i), alive.get(j)));
        }
        return round;
    }

    private List<Participant> remaining(Tournament t) {
        return t.getParticipants().stream()
                .filter(p -> !t.hasLost(p))
                .sorted(Comparator.comparingInt(Participant::getSeed))
                .collect(Collectors.toList());
    }
}
