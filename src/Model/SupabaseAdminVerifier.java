package Model;

/**
 * The admin login with Supabase Auth (17.12.2026). The login screen still asks for a username: the username of
 * {@link SupabaseConfig#adminUsername()} (test) stands for the Supabase Auth user {@link SupabaseConfig#adminEmail()},
 * and Supabase checks the password. Any other username is wrong without asking the server, so the screen can't be
 * used to try out other accounts, and the answer is the same as for a wrong password.
 * <p>
 * After the password is accepted the game asks the database whether this user is a listed question admin; only then
 * is the login kept ({@link AdminSession}). Even so, every change is checked again by row level security.
 */
public class SupabaseAdminVerifier implements AdminVerifier {

    private final SupabaseClient client;
    private final AdminSession session;

    public SupabaseAdminVerifier(SupabaseClient client, AdminSession session) {
        this.client = client;
        this.session = session;
    }

    @Override
    public Verification verify(String username, char[] password) {
        session.clear();
        SupabaseConfig config = client.config();
        // the same comparison as before: letter case and spaces inside the username count
        if (!config.adminUsername().equals(username)) {
            return Verification.wrong();
        }
        SupabaseClient.Tokens tokens;
        try {
            tokens = client.signIn(config.adminEmail(), password);
        } catch (SupabaseException e) {
            return e.kind() == SupabaseException.Kind.WRONG_LOGIN ? Verification.wrong()
                    : Verification.unavailable(e.getMessage());
        }
        try {
            if (!client.isQuestionAdmin(tokens.accessToken())) {
                signOutQuietly(tokens.accessToken());
                return Verification.unavailable("this account isn't the question admin of the online database");
            }
        } catch (SupabaseException e) {
            signOutQuietly(tokens.accessToken());
            return Verification.unavailable(e.getMessage());
        }
        session.start(tokens);
        return Verification.right(null);
    }

    /** Forgets the login at once; ending it on the server too runs on a thread of its own. */
    @Override
    public void endSession() {
        String token = session.clear();
        if (token != null) {
            Thread end = new Thread(() -> signOutQuietly(token), "admin logout");
            end.setDaemon(true);
            end.start();
        }
    }

    private void signOutQuietly(String token) {
        try {
            client.signOut(token);
        } catch (SupabaseException e) {
            // the access token ends by itself soon; the game has already forgotten it
        }
    }
}
