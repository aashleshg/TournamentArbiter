package tournament.db;

import tournament.model.Match;
import tournament.model.Participant;
import tournament.model.Scoring;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MatchDao {

    public int create(int roundDbId, int boardNumber, int player1DbId, Integer player2DbId, Match match, double tieBreakDelta) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return create(conn, roundDbId, boardNumber, player1DbId, player2DbId, match, tieBreakDelta);
        } catch (SQLException e) {
            throw new PersistenceException("CREATE", "Match", e);
        }
    }

    public int create(Connection conn, int roundDbId, int boardNumber, int player1DbId, Integer player2DbId,
                      Match match, double tieBreakDelta) {
        String sql = "INSERT INTO matches (round_id, board_number, player1_id, player2_id, is_bye, result, first_score, tie_break_delta) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindMatch(ps, roundDbId, boardNumber, player1DbId, player2DbId, match, tieBreakDelta);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new PersistenceException("CREATE", "Match", "No generated key", null);
        } catch (SQLException e) {
            throw new PersistenceException("CREATE", "Match(round=" + roundDbId + ")", e);
        }
    }

    public Optional<Match> findById(int dbId, Map<Integer, Participant> participantsByDbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findById(conn, dbId, participantsByDbId);
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ID", "Match#" + dbId, e);
        }
    }

    public Optional<Match> findById(Connection conn, int dbId, Map<Integer, Participant> participantsByDbId) {
        String sql = "SELECT id, player1_id, player2_id, is_bye, result, first_score, tie_break_delta "
                + "FROM matches WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dbId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs, participantsByDbId));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ID", "Match#" + dbId, e);
        }
    }

    public List<Match> findByRoundId(int roundDbId, Map<Integer, Participant> participantsByDbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findByRoundId(conn, roundDbId, participantsByDbId);
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ROUND", "Round#" + roundDbId, e);
        }
    }

    public List<Match> findByRoundId(Connection conn, int roundDbId, Map<Integer, Participant> participantsByDbId) {
        String sql = "SELECT id, player1_id, player2_id, is_bye, result, first_score, tie_break_delta "
                + "FROM matches WHERE round_id = ? ORDER BY board_number ASC, id ASC";
        List<Match> matches = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roundDbId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    matches.add(mapRow(rs, participantsByDbId));
                }
            }
            return matches;
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ROUND", "Round#" + roundDbId, e);
        }
    }

    public double getTieBreakDelta(int matchDbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            String sql = "SELECT tie_break_delta FROM matches WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, matchDbId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getDouble("tie_break_delta");
                    }
                    throw new PersistenceException("GET_TIE_BREAK_DELTA", "Match#" + matchDbId, "Match not found", null);
                }
            }
        } catch (SQLException e) {
            throw new PersistenceException("GET_TIE_BREAK_DELTA", "Match#" + matchDbId, e);
        }
    }

    public boolean update(int dbId, int roundDbId, int boardNumber, int player1DbId, Integer player2DbId,
                          Match match, double tieBreakDelta) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return update(conn, dbId, roundDbId, boardNumber, player1DbId, player2DbId, match, tieBreakDelta);
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE", "Match#" + dbId, e);
        }
    }

    public boolean update(Connection conn, int dbId, int roundDbId, int boardNumber, int player1DbId, Integer player2DbId,
                          Match match, double tieBreakDelta) {
        String sql = "UPDATE matches SET round_id = ?, board_number = ?, player1_id = ?, player2_id = ?, "
                + "is_bye = ?, result = ?, first_score = ?, tie_break_delta = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindMatch(ps, roundDbId, boardNumber, player1DbId, player2DbId, match, tieBreakDelta);
            ps.setInt(9, dbId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE", "Match#" + dbId, e);
        }
    }

    public boolean delete(int dbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return delete(conn, dbId);
        } catch (SQLException e) {
            throw new PersistenceException("DELETE", "Match#" + dbId, e);
        }
    }

    public boolean delete(Connection conn, int dbId) {
        String sql = "DELETE FROM matches WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dbId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("DELETE", "Match#" + dbId, e);
        }
    }

    private void bindMatch(PreparedStatement ps, int roundDbId, int boardNumber, int player1DbId,
                           Integer player2DbId, Match match, double tieBreakDelta) throws SQLException {
        boolean isBye = match.isBye() || player2DbId == null;
        ps.setInt(1, roundDbId);
        ps.setInt(2, boardNumber);
        ps.setInt(3, player1DbId);

        if (isBye) {
            ps.setNull(4, Types.INTEGER);
            ps.setBoolean(5, true);
            ps.setString(6, "BYE");
            ps.setDouble(7, Scoring.WIN);
        } else {
            ps.setInt(4, player2DbId);
            ps.setBoolean(5, false);
            ps.setString(6, resolveResultString(match));
            ps.setDouble(7, match.scoreFor(match.getFirst()));
        }
        ps.setDouble(8, tieBreakDelta);
    }

    private String resolveResultString(Match match) {
        if (!match.isCompleted()) {
            return "PENDING";
        }
        double firstScore = match.scoreFor(match.getFirst());
        if (Math.abs(firstScore - Scoring.WIN) < 1e-9) {
            return "PLAYER1_WIN";
        }
        if (Math.abs(firstScore - Scoring.DRAW) < 1e-9) {
            return "DRAW";
        }
        return "PLAYER2_WIN";
    }

    private Match mapRow(ResultSet rs, Map<Integer, Participant> participantsByDbId) throws SQLException {
        int player1DbId = rs.getInt("player1_id");
        int rawPlayer2DbId = rs.getInt("player2_id");
        Integer player2DbId = rs.wasNull() ? null : rawPlayer2DbId;

        Participant p1 = participantsByDbId.get(player1DbId);
        if (p1 == null) {
            throw new PersistenceException("MAP_MATCH", "Match#" + rs.getInt("id"),
                    "Missing player1 participant DB id " + player1DbId, null);
        }

        boolean isBye = rs.getBoolean("is_bye") || player2DbId == null;
        if (isBye) {
            return Match.bye(p1);
        }

        Participant p2 = participantsByDbId.get(player2DbId);
        if (p2 == null) {
            throw new PersistenceException("MAP_MATCH", "Match#" + rs.getInt("id"),
                    "Missing player2 participant DB id " + player2DbId, null);
        }

        Match match = new Match(p1, p2);
        String result = rs.getString("result");
        if ("PLAYER1_WIN".equals(result)) {
            match.win(p1);
        } else if ("PLAYER2_WIN".equals(result)) {
            match.win(p2);
        } else if ("DRAW".equals(result)) {
            match.draw();
        }
        return match;
    }
}
