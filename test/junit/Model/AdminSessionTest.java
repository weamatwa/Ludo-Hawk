package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.11 (Samir): the admin's Supabase login in memory ({@link AdminSession}): when the access token is renewed, what
 * a failed renewal does, and that logging out wins over a renewal on its way. Against {@link FakeSupabase}; a token
 * lives 120 seconds here, and the session renews one that has 60 seconds or less left
 * ({@link AdminSession#RENEW_BEFORE}).
 */
@DisplayName("Admin session and token renewal (SB-T)")
class AdminSessionTest {

    private FakeSupabase server;
    private SupabaseQuestionStoreTest.MutableClock clock;
    private AdminSession session;
    private SupabaseAdminVerifier verifier;

    @BeforeEach
    void setUp() throws Exception {
        server = new FakeSupabase().seeded();
        server.expiresIn = 120;
        SupabaseClient client = new SupabaseClient(server.config());
        clock = new SupabaseQuestionStoreTest.MutableClock();
        session = new AdminSession(client, clock);
        verifier = new SupabaseAdminVerifier(client, session);
    }

    @AfterEach
    void tearDown() {
        CountDownLatch hold = server.holdRefresh;
        if (hold != null) {
            hold.countDown(); // never leave a request of the server waiting
        }
        server.close();
    }

    private String logIn() throws SupabaseException {
        assertEquals(AdminVerifier.Kind.RIGHT,
                verifier.verify("test", FakeSupabase.ADMIN_PASSWORD.toCharArray()).kind(), "test setup: logged in");
        return session.accessToken();
    }

    private long refreshes() {
        return server.requests.stream().filter(r -> r.contains("grant_type=refresh_token")).count();
    }

    @Test
    @DisplayName("SB-T01: without a login there is no token: UNAUTHORIZED, and no request is sent")
    void noLogin() {
        SupabaseException e = assertThrows(SupabaseException.class, session::accessToken);
        assertEquals(SupabaseException.Kind.UNAUTHORIZED, e.kind());
        assertEquals(0, e.status(), "no answer from a server");
        assertTrue(server.requests.isEmpty());
    }

    @Test
    @DisplayName("SB-T02: 61 seconds left, just outside the margin: the same token, not renewed")
    void justOutsideTheMargin() throws SupabaseException {
        String first = logIn();
        clock.now = clock.now.plusSeconds(59);
        assertEquals(first, session.accessToken());
        assertEquals(0, refreshes());
    }

    @Test
    @DisplayName("SB-T03: exactly 60 seconds left, the edge of the margin: renewed")
    void atTheMargin() throws SupabaseException {
        String first = logIn();
        clock.now = clock.now.plusSeconds(60);
        assertNotEquals(first, session.accessToken());
        assertEquals(1, refreshes());
    }

    @Test
    @DisplayName("SB-T04: a token that has already ended is renewed, and the new one is kept for later changes")
    void endedTokenRenewedOnce() throws SupabaseException {
        logIn();
        clock.now = clock.now.plusSeconds(500);
        String renewed = session.accessToken();
        assertEquals(renewed, session.accessToken(), "the renewed token is used again, not renewed twice");
        assertEquals(1, refreshes());
    }

    @Test
    @DisplayName("SB-T05: a renewal the server refuses ends the login: the admin has to log in again")
    void refusedRenewalEndsTheLogin() throws SupabaseException {
        logIn();
        server.forgetRefreshTokens();
        clock.now = clock.now.plusSeconds(100);
        SupabaseException e = assertThrows(SupabaseException.class, session::accessToken);
        assertEquals(SupabaseException.Kind.UNAUTHORIZED, e.kind());
        assertFalse(session.isActive());
    }

    @Test
    @DisplayName("SB-T06: a renewal that fails for lack of network keeps the login, so trying again can work")
    void networkFailureKeepsTheLogin() throws SupabaseException {
        logIn();
        server.close();
        clock.now = clock.now.plusSeconds(100);
        SupabaseException e = assertThrows(SupabaseException.class, session::accessToken);
        assertEquals(SupabaseException.Kind.NETWORK, e.kind());
        assertTrue(session.isActive(), "a network failure is not a logout");
    }

    @Test
    @DisplayName("SB-T07: logging out while a renewal is on its way: the renewal doesn't bring the login back")
    void logoutDuringRenewal() throws Exception {
        logIn();
        clock.now = clock.now.plusSeconds(100);
        CountDownLatch release = new CountDownLatch(1);
        server.holdRefresh = release;
        CompletableFuture<String> renewal = CompletableFuture.supplyAsync(() -> {
            try {
                return session.accessToken();
            } catch (SupabaseException e) {
                throw new IllegalStateException(e);
            }
        });
        assertTrue(server.refreshArrived.await(5, TimeUnit.SECONDS), "test setup: the renewal reached the server");
        session.clear(); // the admin logs out on the screen meanwhile
        release.countDown();
        ExecutionException failed = assertThrows(ExecutionException.class, () -> renewal.get(5, TimeUnit.SECONDS));
        SupabaseException e = (SupabaseException) failed.getCause().getCause();
        assertEquals(SupabaseException.Kind.UNAUTHORIZED, e.kind());
        assertFalse(session.isActive(), "still logged out");
        assertNull(session.clear(), "nothing left to log out of");
    }

    @Test
    @DisplayName("SB-T08: logging out doesn't wait for the network, even while a renewal hangs")
    void logoutDoesNotWait() throws Exception {
        logIn();
        clock.now = clock.now.plusSeconds(100);
        server.holdRefresh = new CountDownLatch(1); // released in tearDown
        CompletableFuture.runAsync(() -> {
            try {
                session.accessToken();
            } catch (SupabaseException e) {
                // the renewal's own result doesn't matter here
            }
        });
        assertTrue(server.refreshArrived.await(5, TimeUnit.SECONDS), "test setup: the renewal reached the server");
        assertTimeoutPreemptively(Duration.ofMillis(500), session::clear);
        assertFalse(session.isActive());
    }
}
