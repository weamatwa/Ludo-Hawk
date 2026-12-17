package Model;

/**
 * Checks the admin's username and password for {@link AdminAuth}, which keeps the rules around it: blank fields,
 * spaces around the username, and the lockout after {@link AdminAuth#MAX_FAILURES} wrong logins (FR-43, NFR-06).
 * <p>
 * From 17.12.2026 the game checks the login with Supabase Auth ({@link SupabaseAdminVerifier}); {@link #of} keeps the
 * check against admin.txt of iteration 2, which the tests still use.
 */
public interface AdminVerifier {

    enum Kind {
        /** The username and password are right. */
        RIGHT,
        /** The username or the password is wrong; which one isn't said. Counts towards the lockout. */
        WRONG,
        /** The login couldn't be checked (no network, no admin file); see the problem. Doesn't count. */
        UNAVAILABLE
    }

    /** What a check found. {@code problem} goes with {@link Kind#UNAVAILABLE}; {@code warning} may go with a right one. */
    record Verification(Kind kind, String problem, String warning) {

        public static Verification right(String warning) {
            return new Verification(Kind.RIGHT, null, warning);
        }

        public static Verification wrong() {
            return new Verification(Kind.WRONG, null, null);
        }

        public static Verification unavailable(String problem) {
            return new Verification(Kind.UNAVAILABLE, problem, null);
        }
    }

    /**
     * Checks a login. The username already has the spaces around it removed; the password is exactly as typed, and
     * this neither keeps nor changes the array.
     */
    Verification verify(String username, char[] password);

    /** The admin logged out: forget anything the login gave, like an access token. Must not wait for the network. */
    default void endSession() {
    }

    /** The iteration 2 check: the predefined admin in admin.txt, with a hashed password (T2.11). */
    static AdminVerifier of(AdminAccountFile file) {
        return (username, password) -> {
            AdminAccountFile.Loaded account = file.load();
            if (!account.ok()) {
                return Verification.unavailable(account.error());
            }
            return account.credential().matches(username, password) ? Verification.right(account.warning())
                    : Verification.wrong();
        };
    }
}
