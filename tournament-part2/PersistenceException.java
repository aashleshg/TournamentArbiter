package tournament.db;

/**
 * Unchecked persistence exception wrapping low-level JDBC/SQL errors with
 * operation and entity context.
 */
public class PersistenceException extends RuntimeException {
    private final String operation;
    private final String entity;

    public PersistenceException(String operation, String entity, String message, Throwable cause) {
        super(String.format("[%s %s] %s", operation, entity, message), cause);
        this.operation = operation;
        this.entity = entity;
    }

    public PersistenceException(String operation, String entity, Throwable cause) {
        this(operation, entity, cause != null ? cause.getMessage() : "Database error", cause);
    }

    public String getOperation() {
        return operation;
    }

    public String getEntity() {
        return entity;
    }
}
