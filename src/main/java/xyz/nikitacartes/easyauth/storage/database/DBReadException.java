package xyz.nikitacartes.easyauth.storage.database;

/** Thrown when reading the database failed (unlike "no such user" = null), so the caller fails closed. */
public class DBReadException extends RuntimeException {
    public DBReadException(String message, Throwable cause) {
        super(message, cause);
    }
}
