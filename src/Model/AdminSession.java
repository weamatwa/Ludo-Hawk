package Model;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The admin's Supabase login while the management screen is open (17.12.2026): the short-lived access token the
 * database checks on every change, and the refresh token that renews it. It lives in memory only; nothing is written
 * to disk, and logging out forgets it at once.
 * <p>
 * The access token is renewed shortly before it ends. Renewing happens on the thread that asks for the token, never
 * while holding a lock, so logging out on the event thread never waits for the network.
 */
public class AdminSession {

    /** A token that ends within this time is renewed first. */
    static final Duration RENEW_BEFORE = Duration.ofSeconds(60);

    private record State(SupabaseClient.Tokens tokens, Instant expiresAt) {
    }

    private final SupabaseClient client;
    private final Clock clock;
    private final AtomicReference<State> state = new AtomicReference<>();

    public AdminSession(SupabaseClient client) {
        this(client, Clock.systemUTC());
    }

    AdminSession(SupabaseClient client, Clock clock) {
        this.client = client;
        this.clock = clock;
    }

    /** A login just worked. */
    void start(SupabaseClient.Tokens tokens) {
        state.set(new State(tokens, clock.instant().plusSeconds(tokens.expiresInSeconds())));
    }

    public boolean isActive() {
        return state.get() != null;
    }

    /** Forgets the login and returns its access token, so it can be ended on the server too; null if there was none. */
    String clear() {
        State old = state.getAndSet(null);
        return old == null ? null : old.tokens().accessToken();
    }

    /**
     * A valid access token for a change. A token that has ended, or is about to, is renewed first.
     *
     * @throws SupabaseException {@link SupabaseException.Kind#UNAUTHORIZED} when nobody is logged in or the login
     *     couldn't be renewed: then the login is forgotten, and the admin has to log in again
     */
    String accessToken() throws SupabaseException {
        State now = state.get();
        if (now == null) {
            throw new SupabaseException(SupabaseException.Kind.UNAUTHORIZED, 0, "the admin isn't logged in");
        }
        if (clock.instant().plus(RENEW_BEFORE).isBefore(now.expiresAt())) {
            return now.tokens().accessToken();
        }
        SupabaseClient.Tokens renewed;
        try {
            renewed = client.refresh(now.tokens().refreshToken());
        } catch (SupabaseException e) {
            if (e.kind() == SupabaseException.Kind.UNAUTHORIZED) {
                state.compareAndSet(now, null);
            }
            throw e;
        }
        State next = new State(renewed, clock.instant().plusSeconds(renewed.expiresInSeconds()));
        if (!state.compareAndSet(now, next)) {
            // logged out (or renewed by another request) meanwhile: never bring a login back after a logout
            State current = state.get();
            if (current == null) {
                throw new SupabaseException(SupabaseException.Kind.UNAUTHORIZED, 0, "the admin isn't logged in");
            }
            return current.tokens().accessToken();
        }
        return renewed.accessToken();
    }
}
