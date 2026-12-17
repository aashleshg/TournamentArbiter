package tournament.db;

import tournament.model.Participant;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class ParticipantDao {

    public int create(int tournamentId, Participant participant, double score, double tieBreak) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return create(conn, tournamentId, participant, score, tieBreak);
        } catch (SQLException e) {
            throw new PersistenceException("CREATE", "Participant(" + participant.getId() + ")", e);
        }
    }

    public int create(Connection conn, int tournamentId, Participant participant, double score, double tieBreak) {
        String sql = "INSERT INTO participants (tournament_id, player_key, name, rating, seed, locked, score, tie_break) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, tournamentId);
            ps.setString(2, participant.getId());
            ps.setString(3, participant.getName());
            ps.setInt(4, participant.getRating());
            ps.setInt(5, participant.getSeed());
            ps.setBoolean(6, participant.isLocked());
            ps.setDouble(7, score);
            ps.setDouble(8, tieBreak);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new PersistenceException("CREATE", "Participant(" + participant.getId() + ")", "No generated key", null);
        } catch (SQLException e) {
            throw new PersistenceException("CREATE", "Participant(" + participant.getId() + ")", e);
        }
    }

    public Optional<Participant> findById(int dbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findById(conn, dbId);
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ID", "Participant#" + dbId, e);
        }
    }

    public Optional<Participant> findById(Connection conn, int dbId) {
        String sql = "SELECT id, player_key, name, rating, seed, locked FROM participants WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dbId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ID", "Participant#" + dbId, e);
        }
    }

    public Map<Integer, Participant> findByTournamentId(int tournamentId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findByTournamentId(conn, tournamentId);
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_TOURNAMENT", "Tournament#" + tournamentId, e);
        }
    }

    public Map<Integer, Participant> findByTournamentId(Connection conn, int tournamentId) {
        String sql = "SELECT id, player_key, name, rating, seed, locked "
                + "FROM participants WHERE tournament_id = ? ORDER BY seed ASC, id ASC";
        Map<Integer, Participant> map = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, tournamentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getInt("id"), mapRow(rs));
                }
            }
            return map;
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_TOURNAMENT", "Tournament#" + tournamentId, e);
        }
    }

    public double getPersistedScore(int dbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return getPersistedScore(conn, dbId);
        } catch (SQLException e) {
            throw new PersistenceException("GET_SCORE", "Participant#" + dbId, e);
        }
    }

    public double getPersistedScore(Connection conn, int dbId) {
        String sql = "SELECT score FROM participants WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dbId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble("score");
                }
                throw new PersistenceException("GET_SCORE", "Participant#" + dbId, "Participant not found", null);
            }
        } catch (SQLException e) {
            throw new PersistenceException("GET_SCORE", "Participant#" + dbId, e);
        }
    }

    public double getPersistedTieBreak(int dbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return getPersistedTieBreak(conn, dbId);
        } catch (SQLException e) {
            throw new PersistenceException("GET_TIE_BREAK", "Participant#" + dbId, e);
        }
    }

    public double getPersistedTieBreak(Connection conn, int dbId) {
        String sql = "SELECT tie_break FROM participants WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dbId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble("tie_break");
                }
                throw new PersistenceException("GET_TIE_BREAK", "Participant#" + dbId, "Participant not found", null);
            }
        } catch (SQLException e) {
            throw new PersistenceException("GET_TIE_BREAK", "Participant#" + dbId, e);
        }
    }

    public boolean update(int dbId, Participant participant, double score, double tieBreak) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return update(conn, dbId, participant, score, tieBreak);
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE", "Participant#" + dbId, e);
        }
    }

    public boolean update(Connection conn, int dbId, Participant participant, double score, double tieBreak) {
        String sql = "UPDATE participants SET name = ?, rating = ?, seed = ?, locked = ?, score = ?, tie_break = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, participant.getName());
            ps.setInt(2, participant.getRating());
            ps.setInt(3, participant.getSeed());
            ps.setBoolean(4, participant.isLocked());
            ps.setDouble(5, score);
            ps.setDouble(6, tieBreak);
            ps.setInt(7, dbId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE", "Participant#" + dbId, e);
        }
    }

    public boolean updateStandings(Connection conn, int dbId, double score, double tieBreak) {
        String sql = "UPDATE participants SET score = ?, tie_break = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, score);
            ps.setDouble(2, tieBreak);
            ps.setInt(3, dbId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE_STANDINGS", "Participant#" + dbId, e);
        }
    }

    public boolean delete(int dbId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return delete(conn, dbId);
        } catch (SQLException e) {
            throw new PersistenceException("DELETE", "Participant#" + dbId, e);
        }
    }

    public boolean delete(Connection conn, int dbId) {
        String sql = "DELETE FROM participants WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dbId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("DELETE", "Participant#" + dbId, e);
        }
    }

    private Participant mapRow(ResultSet rs) throws SQLException {
        Participant p = new Participant(
                rs.getString("player_key"),
                rs.getString("name"),
                rs.getInt("rating"),
                rs.getInt("seed")
        );
        if (rs.getBoolean("locked")) {
            p.lock();
        }
        return p;
    }
}
