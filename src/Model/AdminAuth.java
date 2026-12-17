package Model;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Logging in as the admin (FR-43, NFR-05, NFR-06). There is one predefined admin and no way to add another
 * (answers 91 and 99). Playing never needs a login.
 * <p>
 * After {@link #MAX_FAILURES} wrong logins in a row, logging in is blocked for {@link #LOCKOUT}, even with the right
 * password; when it ends, the count starts again from 0. A right login also resets it. Logins tried while blocked
 * don't count and don't make the block longer. Blank fields aren't a login attempt. The count lives in memory, so
 * starting the game again clears it (the SRS doesn't ask for more).
 * <p>
 * A wrong username and a wrong password give the same result, and the result never holds the password.
 * <p>
 * Spaces before and after the username are ignored; spaces inside it, letter case and the password are not changed.
 */
public class AdminAuth {

    public static final int MAX_FAILURES = 5;
    public static final Duration LOCKOUT = Duration.ofSeconds(60);

    public enum Result {
        /** Logged in: management is open until {@link #logOut()}. */
        LOGGED_IN,
        /** The username or the password is wrong; which one isn't said. */
        WRONG,
        /** A field was left empty. Not counted as a wrong login. */
        BLANK,
        /** Too many wrong logins: wait {@link Attempt#secondsLeft()} seconds. */
        LOCKED,
        /**
         * The login couldn't be checked: the admin file can't be used, or the online database can't be reached; see
         * {@link Attempt#problem()}. Not counted as a wrong login.
         */
        UNAVAILABLE
    }

    /**
     * What a login attempt led to. {@code warning} is set on a login that worked but needs the admin's attention, like
     * an admin file that couldn't be written; otherwise null.
     */
    public record Attempt(Result result, long secondsLeft, String problem, String warning) {

        public Attempt(Result result, long secondsLeft, String problem) {
            this(result, secondsLeft, problem, null);
        }
    }

    private final AdminVerifier verifier;
    private final Clock clock;
    private int failures;
    private Instant lockedUntil;
    private volatile boolean loggedIn;

    public AdminAuth(AdminAccountFile file) {
        this(file, Clock.systemUTC());
    }

    /** The tests pass a clock they move by hand, so the lockout is tested without waiting. */
    public AdminAuth(AdminAccountFile file, Clock clock) {
        this(AdminVerifier.of(file), clock);
    }

    /**
     * The same rules with another check of the username and password, like Supabase Auth
     * ({@link SupabaseAdminVerifier}).
     */
    public AdminAuth(AdminVerifier verifier, Clock clock) {
        this.verifier = verifier;
        this.clock = clock;
    }

    /**
     * Tries to log in. A new attempt first ends any earlier login. The password array isn't kept or changed: the
     * caller clears it when done. Attempts and logout are serialized so a background login keeps the same
     * failure count and lockout rules (NFR-06).
     */
    public synchronized Attempt logIn(String username, char[] password) {
        loggedIn = false;
        Instant now = clock.instant();
        if (lockedUntil != null) {
            if (now.isBefore(lockedUntil)) {
                return locked(now);
            }
            lockedUntil = null;
        }
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            return new Attempt(Result.BLANK, 0, null);
        }
        // Spaces typed before or after the username are dropped, so "test " is the admin "test". The password is
        // used exactly as typed.
        AdminVerifier.Verification checked = verifier.verify(username.trim(), password);
        if (checked.kind() == AdminVerifier.Kind.UNAVAILABLE) {
            return new Attempt(Result.UNAVAILABLE, 0, checked.problem());
        }
        if (checked.kind() == AdminVerifier.Kind.RIGHT) {
            failures = 0;
            loggedIn = true;
            return new Attempt(Result.LOGGED_IN, 0, null, checked.warning());
        }
        failures++;
        if (failures >= MAX_FAILURES) {
            failures = 0;
            lockedUntil = now.plus(LOCKOUT);
            return locked(now);
        }
        return new Attempt(Result.WRONG, 0, null);
    }

    private Attempt locked(Instant now) {
        long millis = Duration.between(now, lockedUntil).toMillis();
        return new Attempt(Result.LOCKED, (millis + 999) / 1000, null);
    }

    public boolean isLoggedIn() {
        return loggedIn;
    }

    /** Ends the login. Leaving management does this, so coming back needs a new login (FR-48). */
    public synchronized void logOut() {
        loggedIn = false;
        verifier.endSession();
    }

    /**
     * Every management action calls this first (NFR-05): hiding a button isn't enough.
     *
     * @throws SecurityException if the admin isn't logged in
     */
    public void requireLoggedIn() {
        if (!loggedIn) {
            throw new SecurityException("only the logged-in admin can do this");
        }
    }

    /** Wrong logins in a row so far, for the tests. */
    synchronized int failures() {
        return failures;
    }
}
