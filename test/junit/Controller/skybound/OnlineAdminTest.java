package Controller.skybound;

import Analysis.account.Accounts;
import Analysis.account.Accounts.Problem;
import Analysis.account.Session.Kind;
import Controller.skybound.Door.SignIn;
import Model.AdminAuth;
import Model.AdminVerifier;
import Model.ManualClock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The administrator at the game's door with a login checked elsewhere, by a stand-in for the online one. */
@Timeout(20)
class OnlineAdminTest {

    private static final String PASSWORD = "only-for-tests";

    /** Right for "Boss" with one password; it can be offline, or slow until the test lets it answer. */
    private static final class Remote implements AdminVerifier {
        private volatile boolean offline;
        private volatile CountDownLatch hold;
        private final CountDownLatch asked = new CountDownLatch(1);
        private volatile int ended;

        @Override
        public Verification verify(String username, char[] password) {
            asked.countDown();
            CountDownLatch wait = hold;
            if (wait != null) {
                try {
                    wait.await();
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            }
            return offline ? Verification.unavailable("no connection")
                    : username.equals("Boss") && PASSWORD.equals(new String(password)) ? Verification.right(null)
                    : Verification.wrong();
        }

        @Override
        public void endSession() {
            ended++;
        }
    }

    @TempDir
    Path dir;
    private final ManualClock clock = new ManualClock();
    private final Remote remote = new Remote();
    private Door door;

    @BeforeEach
    void setUp() {
        door = door(new SessionBank.AdminName("Boss", null));
    }

    private Door door(SessionBank.AdminName admin) {
        return new Door(new Accounts(clock), new AccountStore(dir), new AdminAuth(remote, clock), () -> admin);
    }

    private SignIn in(String name, String password) {
        return door.signIn(name, password.toCharArray());
    }

    @Test
    @DisplayName("the admin signs in with the online login, and signing out ends it there too")
    void admin() {
        char[] password = PASSWORD.toCharArray();
        SignIn s = door.signIn(" Boss", password);
        assertEquals(new SignIn(Problem.NONE, Kind.ADMIN, "Boss", 0, true, null), s);
        assertArrayEquals(new char[password.length], password);
        assertTrue(door.admin().isLoggedIn());
        int before = remote.ended;
        door.signOut();
        assertFalse(door.admin().isLoggedIn());
        assertEquals(before + 1, remote.ended);
    }

    @Test
    @DisplayName("without a connection the admin is told so and it counts as no wrong password; players still sign in")
    void offline() {
        remote.offline = true;
        assertTrue(door.signUp("Noa", "secret1".toCharArray()).ok());
        for (int i = 0; i < AdminAuth.MAX_FAILURES + 1; i++) {
            assertEquals(new SignIn(Problem.UNCHECKED, Kind.NONE, null, 0, true, "no connection"), in("Boss", PASSWORD));
        }
        assertEquals(Kind.PLAYER, in("Noa", "secret1").kind());
        remote.offline = false;
        assertTrue(in("Boss", PASSWORD).ok());
    }

    @Test
    @DisplayName("the name stays reserved, and the door and the question window share one lockout")
    void lockout() {
        assertTrue(door.isReserved(" BOSS "));
        assertEquals(Problem.NAME_RESERVED, door.signUp("boss", "secret1".toCharArray()).problem());
        for (int i = 0; i < 3; i++) {
            assertEquals(Problem.WRONG, in("Boss", "wrong!").problem());
        }
        AdminAuth window = door.windowLogin();
        assertEquals(AdminAuth.Result.WRONG, window.logIn("Boss", "wrong!".toCharArray()).result());
        assertEquals(AdminAuth.Result.LOCKED, window.logIn("Boss", "wrong!".toCharArray()).result());
        assertEquals(new SignIn(Problem.WAIT, Kind.NONE, null, 60, true, null), in("Boss", PASSWORD));
        clock.advance(Duration.ofSeconds(60));
        assertTrue(in("Boss", PASSWORD).ok());
    }

    @Test
    @DisplayName("a question window's own login ends with the window, and never ends a later sign-in to the game")
    void window() {
        AdminAuth window = door.windowLogin();
        assertEquals(AdminAuth.Result.LOGGED_IN, window.logIn("Boss", PASSWORD.toCharArray()).result());
        assertTrue(window.isLoggedIn());
        window.logOut();
        assertFalse(window.isLoggedIn());
        assertFalse(door.admin().isLoggedIn());
        window.logIn("Boss", PASSWORD.toCharArray());
        SignIn s = in("Boss", PASSWORD);
        assertFalse(window.isLoggedIn());
        window.logOut();
        assertTrue(door.admin().isLoggedIn());
        door.giveUp(new SignIn(Problem.NONE, Kind.ADMIN, "Boss", 0, true, null)); // an older one
        assertTrue(door.admin().isLoggedIn());
        door.giveUp(s);
        assertFalse(door.admin().isLoggedIn());
    }

    @Test
    @DisplayName("signing out while the login is still checked doesn't wait for it, and nobody is signed in afterwards")
    void leftMeanwhile() throws Exception {
        remote.hold = new CountDownLatch(1);
        CompletableFuture<SignIn> late = CompletableFuture.supplyAsync(() -> in("Boss", PASSWORD));
        remote.asked.await();
        door.signOut(); // the test's time limit fails if this waits
        assertFalse(late.isDone());
        remote.hold.countDown();
        assertEquals(Kind.NONE, late.get().kind());
        assertFalse(door.admin().isLoggedIn());
    }

    @Test
    @DisplayName("when the database isn't set up nobody can take the usual admin name; it is free when the admin has another")
    void usualNameKeptFree() {
        assertFalse(door.isReserved(SessionBank.USUAL_ADMIN));
        door = door(new SessionBank.AdminName(null, "Not set up."));
        assertTrue(door.isReserved(" Test "));
        assertEquals(Problem.NAME_RESERVED, door.signUp("TEST", "secret1".toCharArray()).problem());
        assertTrue(door.signUp("Noa", "secret1".toCharArray()).ok());
        assertEquals(Problem.WRONG, in("test", "secret1").problem(), "and nobody is the admin by that name");
    }

    @Test
    @DisplayName("when the database isn't set up nobody is the admin, and a wrong name says what is the matter")
    void notSetUp() {
        door = door(new SessionBank.AdminName(null, "Not set up."));
        assertFalse(door.isReserved("Boss"));
        SignIn s = in("Boss", PASSWORD);
        assertEquals(Problem.WRONG, s.problem());
        assertNotNull(s.note());
        assertTrue(door.signUp("Noa", "secret1".toCharArray()).ok());
        assertNull(in("Noa", "secret1").note());
    }
}
