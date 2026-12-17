package Model;

/**
 * A request to Supabase that didn't work. The message is safe to show: it never holds a key, a token or a password.
 */
public class SupabaseException extends Exception {

    public enum Kind {
        /** No answer: no network, the server can't be found, or the request timed out. */
        NETWORK,
        /** The login was refused: wrong email or password (Auth). */
        WRONG_LOGIN,
        /** The request needs a valid login, or the login has expired. */
        UNAUTHORIZED,
        /** The database refused the request: row level security or missing rights. */
        FORBIDDEN,
        /** The database refused the data, for example a check or the 30-question rule; the message says why. */
        REFUSED,
        /** Too many requests in a short time. */
        RATE_LIMITED,
        /** Anything else the server answered, or an answer that couldn't be read. */
        SERVER
    }

    private final Kind kind;
    private final int status;

    public SupabaseException(Kind kind, int status, String message) {
        super(message);
        this.kind = kind;
        this.status = status;
    }

    public Kind kind() {
        return kind;
    }

    /** The HTTP status, or 0 when there was no answer. */
    public int status() {
        return status;
    }
}
