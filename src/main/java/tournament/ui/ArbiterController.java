package tournament.ui;

import tournament.db.DatabaseConnection;
import tournament.db.MatchDao;
import tournament.db.ParticipantDao;
import tournament.db.PersistenceException;
import tournament.db.RoundDao;
import tournament.db.TournamentDao;
import tournament.db.TournamentPersistenceService;
import tournament.format.KnockoutFormat;
import tournament.format.RoundRobinFormat;
import tournament.format.SwissFormat;
import tournament.format.TournamentFormat;
import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Round;
import tournament.model.Scoring;
import tournament.model.Tournament;
import tournament.tiebreaker.BuchholzTieBreaker;
import tournament.tiebreaker.PointsDiffTieBreaker;
import tournament.tiebreaker.SonnebornBergerTieBreaker;
import tournament.tiebreaker.TieBreaker;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The glue between the Swing screens and the team's backend (Part 1 + Part 2).
 *
 * The screens never touch JDBC. They call this class, which:
 *  1. changes the Part 1 Tournament object (the source of truth for the rules), then
 *  2. saves the change with the Part 2 DAOs inside one transaction.
 *
 * It also remembers the database ids of everything on screen, because the
 * Part 1 objects (Participant, Round, Match) do not know their database ids.
 */
public class ArbiterController {

    /** One result choice in the dropdown. */
    public enum Result { FIRST_WINS, DRAW, SECOND_WINS }

    /** A saved tournament shown in the "Open saved" list. */
    public record SavedTournament(int id, String name, String format) {
        @Override public String toString() { return "#" + id + "  " + name + "  (" + format + ")"; }
    }

    private final TournamentDao tournamentDao = new TournamentDao();
    private final ParticipantDao participantDao = new ParticipantDao();
    private final RoundDao roundDao = new RoundDao();
    private final MatchDao matchDao = new MatchDao();
    private final TournamentPersistenceService persistence = new TournamentPersistenceService();

    private boolean online;          // false = MySQL unreachable, play without saving
    private Tournament tournament;
    private int tournamentDbId;
    private final Map<String, Integer> participantDbIds = new HashMap<>();  // player key -> participants.id
    private final Map<Integer, Integer> roundDbIds = new HashMap<>();       // round number -> rounds.id
    private final Map<Match, Integer> matchDbIds = new IdentityHashMap<>(); // Match object -> matches.id

    /** Tries to reach MySQL once. Returns null if fine, otherwise the reason. */
    public String connect() {
        try (Connection c = DatabaseConnection.getConnection()) {
            online = true;
            return null;
        } catch (Exception e) {
            online = false;
            return rootMessage(e);
        }
    }

    public boolean isOnline() { return online; }
    public Tournament getTournament() { return tournament; }
    public int getTournamentDbId() { return tournamentDbId; }

    /** Turns saving off after a database error so the game can carry on. */
    public void goOffline() { online = false; }

    // ------------------------------------------------------------------ create

    /**
     * Builds and starts a new tournament.
     * Seeds come from rating (highest rating = seed 1) and lock when start() runs.
     */
    public Tournament createTournament(String name, String formatName, int swissRounds,
                                       List<TieBreaker> tieBreakers,
                                       List<String> names, List<Integer> ratings) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Give the tournament a name.");
        }
        requirePlainText(name);
        if (names.size() < 2) {
            throw new IllegalArgumentException("Add at least 2 players.");
        }
        Set<String> seen = new HashSet<>();
        for (String n : names) {
            if (n.isBlank()) throw new IllegalArgumentException("Every player needs a name.");
            requirePlainText(n);
            if (!seen.add(n.trim().toLowerCase())) {
                throw new IllegalArgumentException("\"" + n.trim() + "\" is entered twice. Player names must be unique.");
            }
        }

        // Player index list, sorted by rating (best first) to hand out seeds 1..n
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) order.add(i);
        order.sort(Comparator.comparing((Integer i) -> ratings.get(i)).reversed()
                .thenComparing(i -> names.get(i).trim().toLowerCase()));

        Tournament t = new Tournament(name.trim(), makeFormat(formatName, swissRounds), tieBreakers);
        int seed = 1;
        for (int i : order) {
            t.addParticipant(new Participant("p" + seed, names.get(i).trim(), ratings.get(i), seed));
            seed++;
        }
        t.start(); // locks every rating and seed

        resetIds();
        tournament = t;
        if (online) saveNewTournament(t);
        return t;
    }

    public static TournamentFormat makeFormat(String formatName, int swissRounds) {
        switch (formatName) {
            case "Knockout": return new KnockoutFormat();
            case "Round Robin": return new RoundRobinFormat();
            default: return new SwissFormat(swissRounds);
        }
    }

    public static String formatName(TournamentFormat f) {
        if (f instanceof KnockoutFormat) return "Knockout";
        if (f instanceof RoundRobinFormat) return "Round Robin";
        if (f instanceof SwissFormat s) return "Swiss · " + s.getTotalRounds() + " rounds";
        return f.getClass().getSimpleName();
    }

    /** tournaments row + every participants row, all or nothing. */
    private void saveNewTournament(Tournament t) {
        inTransaction(conn -> {
            tournamentDbId = tournamentDao.create(conn, t);
            for (Participant p : t.getParticipants()) {
                participantDbIds.put(p.getId(), participantDao.create(conn, tournamentDbId, p, 0.0, 0.0));
            }
        });
    }

    // ------------------------------------------------------------- next round

    /**
     * Pairs the next round. The Part 1 rules throw:
     *  IncompleteRoundException  - the current round still has open games
     *  DuplicatePairingException - every possible pairing would be a rematch
     *  IllegalStateException     - the tournament is already finished
     * If one is thrown nothing has changed, so the screen stays as it was.
     */
    public Round generateNextRound() {
        Round round = tournament.nextRound();
        if (online) {
            List<Double> deltas = round.getMatches().stream().map(this::delta).collect(Collectors.toList());
            int roundDbId = persistence.persistRoundWithResults(
                    tournamentDbId, round, participantDbIds, deltas, standingsSnapshot());
            roundDbIds.put(round.getNumber(), roundDbId);
            inTransaction(conn -> {
                loadMatchIds(conn, round, roundDbId);
                if (round.isComplete()) roundDao.updateStatus(conn, roundDbId, "COMPLETED");
                tournamentDao.update(conn, tournamentDbId, tournament);
            });
        }
        return round;
    }

    // ----------------------------------------------------------------- result

    /**
     * Records one result. Part 1 refuses to change a result once it is set
     * (Match.win / draw throw IllegalStateException), so this is final.
     * Then the match row, every player's score/tie-break, the round status and
     * the tournament status are saved in one transaction.
     */
    public void recordResult(Match match, Result result) {
        if (match.isBye()) throw new IllegalStateException("A bye has no result to enter.");
        if (result == Result.DRAW && tournament.getFormat() instanceof KnockoutFormat) {
            throw new IllegalStateException("Knockout games need a winner. A draw is not allowed.");
        }
        switch (result) {
            case FIRST_WINS -> match.win(match.getFirst());
            case SECOND_WINS -> match.win(match.getSecond());
            case DRAW -> match.draw();
        }
        if (!online) return;

        Round round = roundOf(match);
        int roundDbId = roundDbIds.get(round.getNumber());
        int board = round.getMatches().indexOf(match) + 1;
        inTransaction(conn -> {
            matchDao.update(conn, matchDbIds.get(match), roundDbId, board,
                    participantDbIds.get(match.getFirst().getId()),
                    participantDbIds.get(match.getSecond().getId()), match, delta(match));
            for (Map.Entry<Integer, double[]> e : standingsSnapshot().entrySet()) {
                participantDao.updateStandings(conn, e.getKey(), e.getValue()[0], e.getValue()[1]);
            }
            if (round.isComplete()) roundDao.updateStatus(conn, roundDbId, "COMPLETED");
            tournamentDao.update(conn, tournamentDbId, tournament);
        });
    }

    // ------------------------------------------------------------ saved list

    public List<SavedTournament> listSaved() {
        List<SavedTournament> list = new ArrayList<>();
        for (int id : tournamentDao.findAllIds()) {
            tournamentDao.findById(id).ifPresent(t ->
                    list.add(new SavedTournament(id, t.getName(), formatName(t.getFormat()))));
        }
        Collections.reverse(list); // newest first
        return list;
    }

    /** Rebuilds a tournament from MySQL with the team's reload service. */
    public Tournament open(int id) {
        Tournament t = persistence.reloadTournament(id);
        requirePlainText(t.getName());
        t.getParticipants().forEach(p -> requirePlainText(p.getName()));
        resetIds();
        tournament = t;
        tournamentDbId = id;
        try (Connection conn = DatabaseConnection.getConnection()) {
            participantDao.findByTournamentId(conn, id)
                    .forEach((dbId, p) -> participantDbIds.put(p.getId(), dbId));
            Map<Integer, Round> rounds = roundDao.findByTournamentId(conn, id);
            List<Integer> roundIds = new ArrayList<>(rounds.keySet());
            for (int i = 0; i < roundIds.size(); i++) {
                Round r = t.getRounds().get(i);
                roundDbIds.put(r.getNumber(), roundIds.get(i));
                loadMatchIds(conn, r, roundIds.get(i));
            }
        } catch (SQLException e) {
            throw new PersistenceException("OPEN", "Tournament#" + id, e);
        }
        return t;
    }

    public void delete(int id) {
        tournamentDao.delete(id); // rounds, matches and participants go with it (ON DELETE CASCADE)
    }

    // --------------------------------------------------- numbers for the table

    /** True once the last round is paired AND every result in it is in. */
    public boolean isFinished() {
        List<Round> rounds = tournament.getRounds();
        return tournament.isFinished() && (rounds.isEmpty() || rounds.get(rounds.size() - 1).isComplete());
    }

    public Round currentRound() {
        List<Round> rounds = tournament.getRounds();
        return rounds.isEmpty() ? null : rounds.get(rounds.size() - 1);
    }

    /** The champion, or null while the tournament is still running. */
    public Participant winner() {
        if (!isFinished()) return null;
        if (tournament.getFormat() instanceof KnockoutFormat) {
            return tournament.getParticipants().stream()
                    .filter(p -> !tournament.hasLost(p)).findFirst().orElse(null);
        }
        return tournament.standings().get(0);
    }

    /** Buchholz = sum of the points of every opponent faced (byes not counted). */
    public double buchholz(Participant p) {
        return tournament.opponentsOf(p).stream().mapToDouble(tournament::pointsOf).sum();
    }

    /** Sonneborn-Berger = sum of defeated opponents' scores + 0.5 * drawn opponents' scores. */
    public double sonnebornBerger(Participant p) {
        return SonnebornBergerTieBreaker.sonnebornBerger(p, tournament);
    }

    /** Points diff = points scored minus points conceded in real games (byes not counted). */
    public double pointsDiff(Participant p) {
        return tournament.matchesOf(p).stream()
                .filter(m -> !m.isBye())
                .mapToDouble(m -> m.scoreFor(p) - m.scoreFor(m.opponentOf(p)))
                .sum();
    }

    /** "W-D-L" record, e.g. "2-1-0". A bye counts as a win. */
    public String record(Participant p) {
        int w = 0, d = 0, l = 0;
        for (Match m : tournament.matchesOf(p)) {
            double s = m.scoreFor(p);
            if (s == Scoring.WIN) w++;
            else if (s == Scoring.DRAW) d++;
            else l++;
        }
        return w + "-" + d + "-" + l;
    }

    /** The value saved in participants.tie_break: the first numeric tie-breaker chosen. */
    public double tieBreakValue(Participant p) {
        for (TieBreaker tb : tournament.getTieBreakers()) {
            if (tb instanceof BuchholzTieBreaker) return buchholz(p);
            if (tb instanceof SonnebornBergerTieBreaker) return sonnebornBerger(p);
            if (tb instanceof PointsDiffTieBreaker) return pointsDiff(p);
        }
        return 0.0;
    }

    // ----------------------------------------------------------------- helpers

    /** matches.tie_break_delta = first player's score minus second's (0 for a bye or open game). */
    private double delta(Match m) {
        if (m.isBye() || !m.isCompleted()) return 0.0;
        return m.scoreFor(m.getFirst()) - m.scoreFor(m.getSecond());
    }

    /** participants db id -> {score, tie_break} for every player. */
    private Map<Integer, double[]> standingsSnapshot() {
        Map<Integer, double[]> map = new HashMap<>();
        for (Participant p : tournament.getParticipants()) {
            map.put(participantDbIds.get(p.getId()),
                    new double[] {tournament.pointsOf(p), tieBreakValue(p)});
        }
        return map;
    }

    private Round roundOf(Match match) {
        return tournament.getRounds().stream()
                .filter(r -> r.getMatches().contains(match))
                .findFirst().orElseThrow();
    }

    /** Reads the new match ids in board order and pairs them with the Match objects. */
    private void loadMatchIds(Connection conn, Round round, int roundDbId) throws SQLException {
        String sql = "SELECT id FROM matches WHERE round_id = ? ORDER BY board_number, id";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roundDbId);
            try (ResultSet rs = ps.executeQuery()) {
                for (Match m : round.getMatches()) {
                    if (rs.next()) matchDbIds.put(m, rs.getInt(1));
                }
            }
        }
    }

    private void resetIds() {
        tournamentDbId = 0;
        participantDbIds.clear();
        roundDbIds.clear();
        matchDbIds.clear();
    }

    private interface SqlWork { void run(Connection conn) throws SQLException; }

    /** Runs the work in one JDBC transaction: commit if it all works, roll back if anything fails. */
    private void inTransaction(SqlWork work) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                work.run(conn);
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenceException("SAVE", "Tournament#" + tournamentDbId, e);
        }
    }

    /**
     * Swing renders label text that starts with "<html>" as a web page (it can even load remote images),
     * so a name containing it is refused, both when typed in and when read back from MySQL.
     */
    private static void requirePlainText(String name) {
        if (name.toLowerCase(Locale.ROOT).contains("<html>")) {
            throw new IllegalArgumentException("Names cannot contain HTML tags.");
        }
    }

    static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) t = t.getCause();
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }
}
