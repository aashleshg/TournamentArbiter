package tournament.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Opens JDBC connections using environment variables (DB_URL, DB_USER, DB_PASSWORD)
 * with fallback to a local db.properties file or classpath resource.
 */
public final class DatabaseConnection {
    private static final String DEFAULT_PROPERTIES_FILE = "db.properties";

    private DatabaseConnection() {
    }

    public static Connection getConnection() {
        Properties props = loadConfig();
        String url = props.getProperty("db.url");
        String user = props.getProperty("db.user");
        String password = props.getProperty("db.password");

        if (isBlank(url) || isBlank(user) || password == null) {
            throw new PersistenceException(
                    "CONNECT",
                    "Database",
                    "Missing DB configuration. Set DB_URL, DB_USER, DB_PASSWORD or create db.properties from db.properties.example.",
                    null
            );
        }

        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new PersistenceException("CONNECT", "Database", "Failed to open JDBC connection to " + url, e);
        }
    }

    public static void closeQuietly(AutoCloseable resource) {
        if (resource != null) {
            try {
                resource.close();
            } catch (Exception ignored) {
                // Intentionally ignored during cleanup
            }
        }
    }

    private static Properties loadConfig() {
        Properties props = new Properties();

        Path localFile = Path.of(DEFAULT_PROPERTIES_FILE);
        if (Files.isRegularFile(localFile)) {
            try (InputStream in = Files.newInputStream(localFile)) {
                props.load(in);
            } catch (IOException e) {
                throw new PersistenceException("LOAD_CONFIG", DEFAULT_PROPERTIES_FILE, e);
            }
        } else {
            try (InputStream in = DatabaseConnection.class.getClassLoader().getResourceAsStream(DEFAULT_PROPERTIES_FILE)) {
                if (in != null) {
                    props.load(in);
                }
            } catch (IOException e) {
                throw new PersistenceException("LOAD_CONFIG", DEFAULT_PROPERTIES_FILE, e);
            }
        }

        overrideFromEnv(props, "DB_URL", "db.url");
        overrideFromEnv(props, "DB_USER", "db.user");
        overrideFromEnv(props, "DB_PASSWORD", "db.password");
        return props;
    }

    private static void overrideFromEnv(Properties props, String envKey, String propKey) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isEmpty()) {
            props.setProperty(propKey, envVal);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
