package tournament.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One round of matches. */
public class Round {

    private final int number;
    private final List<Match> matches = new ArrayList<>();

    public Round(int number) {
        this.number = number;
    }

    public int getNumber() {
        return number;
    }

    public void addMatch(Match m) {
        matches.add(m);
    }

    public List<Match> getMatches() {
        return Collections.unmodifiableList(matches);
    }

    public boolean isComplete() {
        return matches.stream().allMatch(Match::isCompleted);
    }
}
