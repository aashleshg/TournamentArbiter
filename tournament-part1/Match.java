package tournament.model;

import java.util.Objects;

/** One game between two players. A match with no second player is a bye (automatic win). */
public class Match {

    private final Participant first;
    private final Participant second; // null = bye
    private double firstScore;        // score for `first`; second gets WIN - firstScore
    private boolean completed;

    public Match(Participant first, Participant second) {
        this.first = Objects.requireNonNull(first);
        this.second = second;
        if (second == null) {
            this.firstScore = Scoring.WIN;
            this.completed = true;
        }
    }

    public static Match bye(Participant p) {
        return new Match(p, null);
    }

    public Participant getFirst() { return first; }
    public Participant getSecond() { return second; }
    public boolean isBye() { return second == null; }
    public boolean isCompleted() { return completed; }

    public void win(Participant winner) {
        checkOpen();
        if (winner.equals(first)) {
            firstScore = Scoring.WIN;
        } else if (winner.equals(second)) {
            firstScore = Scoring.LOSS;
        } else {
            throw new IllegalArgumentException(winner + " is not in this match");
        }
        completed = true;
    }

    public void draw() {
        checkOpen();
        firstScore = Scoring.DRAW;
        completed = true;
    }

    public boolean involves(Participant p) {
        return first.equals(p) || (second != null && second.equals(p));
    }

    /** True if this match is between a and b, in either seat. */
    public boolean pairs(Participant a, Participant b) {
        return (first.equals(a) && Objects.equals(second, b))
                || (first.equals(b) && Objects.equals(second, a));
    }

    public Participant opponentOf(Participant p) {
        return first.equals(p) ? second : first;
    }

    public double scoreFor(Participant p) {
        if (!completed) return 0.0;
        if (first.equals(p)) return firstScore;
        if (second != null && second.equals(p)) return Scoring.WIN - firstScore;
        return 0.0;
    }

    private void checkOpen() {
        if (completed) {
            throw new IllegalStateException("Result already recorded for " + this);
        }
    }

    @Override
    public String toString() {
        return first + " vs " + (isBye() ? "BYE" : second.toString());
    }
}
