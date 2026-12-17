package tournament.model;

import tournament.exception.DuplicatePairingException;
import tournament.exception.IncompleteRoundException;
import tournament.format.TournamentFormat;
import tournament.tiebreaker.TieBreaker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Tournament {

    private final String name;
    private final TournamentFormat format;
    private final List<TieBreaker> tieBreakers;
    private final List<Participant> participants = new ArrayList<>();
    private final List<Round> rounds = new ArrayList<>();
    private boolean started;

    public Tournament(String name, TournamentFormat format, List<TieBreaker> tieBreakers) {
        this.name = name;
        this.format = format;
        this.tieBreakers = List.copyOf(tieBreakers);
    }

    public void addParticipant(Participant p) {
        if (started) throw new IllegalStateException("Cannot add players after the tournament starts");
        participants.add(p);
    }

    /** Starts the tournament and locks every participant's rating and seed. */
    public void start() {
        if (started) throw new IllegalStateException("Already started");
        if (participants.size() < 2) throw new IllegalStateException("Need at least 2 participants");
        participants.forEach(Participant::lock);
        started = true;
    }

    /** Pairs the next round. Fails if the previous round still has open games. */
    public Round nextRound() {
        if (!started) throw new IllegalStateException("Call start() first");
        if (!rounds.isEmpty() && !rounds.get(rounds.size() - 1).isComplete()) {
            throw new IncompleteRoundException(rounds.size());
        }
        if (isFinished()) throw new IllegalStateException("Tournament is already finished");

        Round round = format.createRound(this, rounds.size() + 1);
        for (Match m : round.getMatches()) {
            if (!m.isBye() && hasPlayed(m.getFirst(), m.getSecond())) {
                throw new DuplicatePairingException(m.getFirst(), m.getSecond());
            }
        }
        rounds.add(round);
        return round;
    }

    public boolean isFinished() {
        return format.isFinished(this);
    }

    public boolean isStarted() { return started; }
    public TournamentFormat getFormat() { return format; }
    public List<TieBreaker> getTieBreakers() { return tieBreakers; }

    /** Restores a persisted round when reloading a tournament from storage. */
    public void restoreRound(Round round) {
        if (!started) {
            throw new IllegalStateException("Call start() before restoring rounds");
        }
        rounds.add(round);
    }

    public String getName() { return name; }

    public List<Participant> getParticipants() {
        return Collections.unmodifiableList(participants);
    }

    public List<Round> getRounds() {
        return Collections.unmodifiableList(rounds);
    }

    public int roundCount() {
        return rounds.size();
    }

    public double pointsOf(Participant p) {
        return allMatches().mapToDouble(m -> m.scoreFor(p)).sum();
    }

    /** Best first: points, then each tie-breaker in order. */
    public List<Participant> standings() {
        Comparator<Participant> order =
                Comparator.<Participant>comparingDouble(this::pointsOf).reversed();
        for (TieBreaker tb : tieBreakers) {
            order = order.thenComparing(tb.comparator(this));
        }
        return participants.stream().sorted(order).collect(Collectors.toList());
    }

    public boolean hasPlayed(Participant a, Participant b) {
        return allMatches().anyMatch(m -> m.pairs(a, b));
    }

    public boolean hadBye(Participant p) {
        return allMatches().anyMatch(m -> m.isBye() && m.getFirst().equals(p));
    }

    public boolean hasLost(Participant p) {
        return matchesOf(p).stream().anyMatch(m -> m.scoreFor(p) == Scoring.LOSS);
    }

    public List<Match> matchesOf(Participant p) {
        return allMatches()
                .filter(m -> m.isCompleted() && m.involves(p))
                .collect(Collectors.toList());
    }

    public List<Match> matchesBetween(Participant a, Participant b) {
        return allMatches().filter(m -> m.pairs(a, b)).collect(Collectors.toList());
    }

    public List<Participant> opponentsOf(Participant p) {
        return matchesOf(p).stream()
                .filter(m -> !m.isBye())
                .map(m -> m.opponentOf(p))
                .collect(Collectors.toList());
    }

    private Stream<Match> allMatches() {
        return rounds.stream().flatMap(r -> r.getMatches().stream());
    }
}
