package tournament.format;

import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Tournament;

import java.util.ArrayList;
import java.util.List;

/** Everyone meets everyone once, using the circle method. */
public class RoundRobinFormat extends TournamentFormat {

    @Override
    public boolean isFinished(Tournament t) {
        return t.roundCount() >= roundsNeeded(t);
    }

    private int roundsNeeded(Tournament t) {
        int n = t.getParticipants().size();
        return n % 2 == 0 ? n - 1 : n;
    }

    @Override
    public Round createRound(Tournament t, int roundNumber) {
        List<Participant> players = new ArrayList<>(t.getParticipants());
        if (players.size() % 2 == 1) {
            players.add(null); // null = resting player, gets the bye
        }
        int m = players.size();
        int shift = roundNumber - 1;

        // Circle method: slot 0 stays fixed, the others rotate each round.
        List<Participant> slots = new ArrayList<>(m);
        slots.add(players.get(0));
        for (int i = 1; i < m; i++) {
            slots.add(players.get(1 + (i - 1 + shift) % (m - 1)));
        }

        Round round = new Round(roundNumber);
        for (int i = 0; i < m / 2; i++) {
            Participant a = slots.get(i);
            Participant b = slots.get(m - 1 - i);
            if (a == null) {
                round.addMatch(Match.bye(b));
            } else if (b == null) {
                round.addMatch(Match.bye(a));
            } else {
                round.addMatch(new Match(a, b));
            }
        }
        return round;
    }
}
