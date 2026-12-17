package tournament.db;

import tournament.model.Round;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class RoundDao {

    public int create(int tournamentId, Round round) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return create(conn, tournamentId, round);
        } catch (SQLException e) {
            throw new PersistenceException("CREATE", "Round#" + round.getNumber(), e);
        }
    }

    public int create(Connection conn, int tournamentId, Round round) {
        String sql = "INSERT INTO rounds (tournament_id, round_number, status) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, tournamentId);
            ps.setInt(2, round.getNumber());
            ps.setString(3, round.isComplete() ? "COMPLETED" : "IN_PROGRESS");
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new PersistenceException("CREATE", "Round#" + round.getNumber(), "No generated key", null);
        } catch (SQLException e) {
            throw new PersistenceException("CREATE", "Round#" + round.getNumber(), e);
        }
    }

    public Optional<Round> findById(int dbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findById(conn, dbId);
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ID", "Round#" + dbId, e);
        }
    }

    public Optional<Round> findById(Connection conn, int dbId) {
        String sql = "SELECT id, round_number FROM rounds WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dbId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new Round(rs.getInt("round_number")));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ID", "Round#" + dbId, e);
        }
    }

    public Map<Integer, Round> findByTournamentId(int tournamentId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findByTournamentId(conn, tournamentId);
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_TOURNAMENT", "Tournament#" + tournamentId, e);
        }
    }

    public Map<Integer, Round> findByTournamentId(Connection conn, int tournamentId) {
        String sql = "SELECT id, round_number FROM rounds WHERE tournament_id = ? ORDER BY round_number ASC";
        Map<Integer, Round> rounds = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, tournamentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rounds.put(rs.getInt("id"), new Round(rs.getInt("round_number")));
                }
            }
            return rounds;
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_TOURNAMENT", "Tournament#" + tournamentId, e);
        }
    }

    public boolean updateStatus(int dbId, String status) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return updateStatus(conn, dbId, status);
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE", "Round#" + dbId, e);
        }
    }

    public boolean updateStatus(Connection conn, int dbId, String status) {
        String sql = "UPDATE rounds SET status = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, dbId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE", "Round#" + dbId, e);
        }
    }

    public boolean delete(int dbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return delete(conn, dbId);
        } catch (SQLException e) {
            throw new PersistenceException("DELETE", "Round#" + dbId, e);
        }
    }

    public boolean delete(Connection conn, int dbId) {
        String sql = "DELETE FROM rounds WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dbId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("DELETE", "Round#" + dbId, e);
        }
    }
}
