package tournament.db;

import tournament.format.KnockoutFormat;
import tournament.format.RoundRobinFormat;
import tournament.format.SwissFormat;
import tournament.format.TournamentFormat;
import tournament.model.Tournament;
import tournament.tiebreaker.BuchholzTieBreaker;
import tournament.tiebreaker.HeadToHeadTieBreaker;
import tournament.tiebreaker.PointsDiffTieBreaker;
import tournament.tiebreaker.SonnebornBergerTieBreaker;
import tournament.tiebreaker.TieBreaker;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class TournamentDao {

    public int create(Tournament tournament) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return create(conn, tournament);
        } catch (SQLException e) {
            throw new PersistenceException("CREATE", "Tournament", e);
        }
    }

    public int create(Connection conn, Tournament tournament) {
        String sql = "INSERT INTO tournaments (name, format_type, total_rounds, tie_breakers, started, status) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindTournament(ps, tournament);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new PersistenceException("CREATE", "Tournament", "No generated key returned", null);
        } catch (SQLException e) {
            throw new PersistenceException("CREATE", "Tournament(" + tournament.getName() + ")", e);
        }
    }

    public Optional<Tournament> findById(int id) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findById(conn, id);
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ID", "Tournament#" + id, e);
        }
    }

    public Optional<Tournament> findById(Connection conn, int id) {
        String sql = "SELECT id, name, format_type, total_rounds, tie_breakers, started, status "
                + "FROM tournaments WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenceException("FIND_BY_ID", "Tournament#" + id, e);
        }
    }

    public List<Integer> findAllIds() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findAllIds(conn);
        } catch (SQLException e) {
            throw new PersistenceException("FIND_ALL", "Tournament", e);
        }
    }

    public List<Integer> findAllIds(Connection conn) {
        String sql = "SELECT id FROM tournaments ORDER BY id";
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ids.add(rs.getInt("id"));
            }
            return ids;
        } catch (SQLException e) {
            throw new PersistenceException("FIND_ALL", "Tournament", e);
        }
    }

    public boolean isStarted(Connection conn, int id) {
        String sql = "SELECT started FROM tournaments WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean("started");
            }
        } catch (SQLException e) {
            throw new PersistenceException("CHECK_STARTED", "Tournament#" + id, e);
        }
    }

    public boolean update(int id, Tournament tournament) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return update(conn, id, tournament);
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE", "Tournament#" + id, e);
        }
    }

    public boolean update(Connection conn, int id, Tournament tournament) {
        String sql = "UPDATE tournaments SET name = ?, format_type = ?, total_rounds = ?, "
                + "tie_breakers = ?, started = ?, status = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindTournament(ps, tournament);
            ps.setInt(7, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("UPDATE", "Tournament#" + id, e);
        }
    }

    public boolean delete(int id) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return delete(conn, id);
        } catch (SQLException e) {
            throw new PersistenceException("DELETE", "Tournament#" + id, e);
        }
    }

    public boolean delete(Connection conn, int id) {
    String sql = "DELETE FROM tournaments WHERE id = ?";
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setInt(1, id);
        boolean deleted = ps.executeUpdate() > 0;

        if (deleted) {
            try (Statement st = conn.createStatement()) {
                st.execute("ALTER TABLE tournaments AUTO_INCREMENT = 1");
            }
        }
        return deleted;
    } catch (SQLException e) {
        throw new PersistenceException("DELETE", "Tournament#" + id, e);
    }
}

    private void bindTournament(PreparedStatement ps, Tournament tournament) throws SQLException {
        TournamentFormat format = tournament.getFormat();
        String formatType = "SWISS";
        int totalRounds = 3;
        if (format instanceof SwissFormat) {
            formatType = "SWISS";
            totalRounds = ((SwissFormat) format).getTotalRounds();
        } else if (format instanceof RoundRobinFormat) {
            formatType = "ROUND_ROBIN";
            totalRounds = 0;
        } else if (format instanceof KnockoutFormat) {
            formatType = "KNOCKOUT";
            totalRounds = 0;
        }

        String tieBreakers = tournament.getTieBreakers().stream()
                .map(this::encodeTieBreaker)
                .collect(Collectors.joining(","));

        String status = !tournament.isStarted()
                ? "CREATED"
                : (tournament.isFinished() ? "COMPLETED" : "IN_PROGRESS");

        ps.setString(1, tournament.getName());
        ps.setString(2, formatType);
        ps.setInt(3, totalRounds);
        ps.setString(4, tieBreakers);
        ps.setBoolean(5, tournament.isStarted());
        ps.setString(6, status);
    }

    private Tournament mapRow(ResultSet rs) throws SQLException {
        String formatType = rs.getString("format_type");
        int totalRounds = rs.getInt("total_rounds");
        TournamentFormat format;
        switch (formatType) {
            case "ROUND_ROBIN":
                format = new RoundRobinFormat();
                break;
            case "KNOCKOUT":
                format = new KnockoutFormat();
                break;
            case "SWISS":
            default:
                format = new SwissFormat(totalRounds > 0 ? totalRounds : 3);
                break;
        }

        List<TieBreaker> tieBreakers = decodeTieBreakers(rs.getString("tie_breakers"));
        return new Tournament(rs.getString("name"), format, tieBreakers);
    }

    private String encodeTieBreaker(TieBreaker tb) {
        if (tb instanceof BuchholzTieBreaker) return "BUCHHOLZ";
        if (tb instanceof SonnebornBergerTieBreaker) return "SONNEBORN_BERGER";
        if (tb instanceof HeadToHeadTieBreaker) return "HEAD_TO_HEAD";
        if (tb instanceof PointsDiffTieBreaker) return "POINTS_DIFF";
        return tb.getClass().getSimpleName();
    }

    private List<TieBreaker> decodeTieBreakers(String encoded) {
        List<TieBreaker> list = new ArrayList<>();
        if (encoded == null || encoded.isBlank()) {
            return list;
        }
        for (String token : encoded.split(",")) {
            switch (token.trim()) {
                case "BUCHHOLZ":
                    list.add(new BuchholzTieBreaker());
                    break;
                case "SONNEBORN_BERGER":
                    list.add(new SonnebornBergerTieBreaker());
                    break;
                case "HEAD_TO_HEAD":
                    list.add(new HeadToHeadTieBreaker());
                    break;
                case "POINTS_DIFF":
                    list.add(new PointsDiffTieBreaker());
                    break;
                default:
                    break;
            }
        }
        return list;
    }
}
