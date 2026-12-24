package Controller.skybound;

import Analysis.account.Accounts;
import Analysis.account.Accounts.Problem;
import Analysis.account.Session.Kind;
import Controller.skybound.Door.SignIn;
import Model.AdminAccountFile;
import Model.ManualClock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One door for players and the admin, with an admin file made for the test. */
class AccountDoorTest {

    @TempDir
    Path dir;
    private Path adminFile;
    private final ManualClock clock = new ManualClock();
    private AccountStore store;
    private Door door;

    @BeforeEach
    void setUp() throws Exception {
        adminFile = dir.resolve("admin.txt");
        byte[] salt = new byte[16];
        byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec("only-for-tests".toCharArray(), salt, 1_000, 256)).getEncoded();
        Base64.Encoder b64 = Base64.getEncoder();
        Files.writeString(adminFile, "Boss:pbkdf2-sha256:1000:" + b64.encodeToString(salt) + ":"
                + b64.encodeToString(hash) + "\n");
        store = new AccountStore(dir);
        door = new Door(new Accounts(clock), store, new AdminAccountFile(adminFile), clock);
    }

    private SignIn in(String name, String password) {
        return door.signIn(name, password.toCharArray());
    }

    private SignIn up(String name, String password) {
        return door.signUp(name, password.toCharArray());
    }

    @Test
    @DisplayName("two open windows of the game don't lose each other's accounts or passwords")
    void twoWindows() {
        Door other = new Door(store.load(), new AccountStore(dir), new AdminAccountFile(adminFile), clock);
        assertTrue(up("Noa", "secret1").ok());
        assertTrue(other.signUp("Omer", "secret2".toCharArray()).ok());
        assertEquals(Problem.NAME_TAKEN, other.signUp("noa", "another".toCharArray()).problem());
        assertTrue(door.changePassword("Noa", "secret1".toCharArray(), "secret3".toCharArray()).ok());
        assertEquals(Problem.WRONG, other.signIn("Noa", "secret1".toCharArray()).problem());
        assertTrue(other.signIn("Noa", "secret3".toCharArray()).ok());
        assertEquals(java.util.List.of("Noa", "Omer"), store.load().names());
    }

    @Test
    @DisplayName("a damaged line doesn't free its name: the account comes back from the backup")
    void damagedLine() throws Exception {
        assertTrue(up("Noa", "secret1").ok());
        assertTrue(up("Omer", "secret2").ok());
        assertTrue(up("Lior", "secret3").ok()); // the backup has Noa and Omer now
        Path file = dir.resolve(AccountStore.FILE);
        java.util.List<String> lines = new java.util.ArrayList<>(Files.readAllLines(file));
        lines.replaceAll(l -> l.endsWith(" Noa") ? "account rubbish Noa" : l);
        Files.write(file, lines);
        Door next = new Door(new AccountStore(dir).load(), store, new AdminAccountFile(adminFile), clock);
        assertEquals(Problem.NAME_TAKEN, next.signUp("Noa", "stolen1".toCharArray()).problem());
        assertTrue(next.signIn("Noa", "secret1".toCharArray()).ok());
        assertTrue(next.signIn("Lior", "secret3".toCharArray()).ok());
    }

    @Test
    @DisplayName("signing up saves the account and signs in; the next start knows it")
    void player() {
        SignIn s = up(" Noa ", "secret1");
        assertEquals(new SignIn(Problem.NONE, Kind.PLAYER, "Noa", 0, true, null), s);
        assertTrue(s.ok());
        Door next = new Door(store.load(), store, new AdminAccountFile(adminFile), clock);
        assertEquals("Noa", next.signIn("NOA", "secret1".toCharArray()).name());
        assertEquals(new SignIn(Problem.WRONG, Kind.NONE, null, 0, true, null),
                next.signIn("NOA", "secret2".toCharArray()));
        assertTrue(next.changePassword("Noa", "secret1".toCharArray(), "secret2".toCharArray()).ok());
        assertEquals(Problem.NONE, store.load().signIn("Noa", "secret2".toCharArray()));
        assertFalse(next.admin().isLoggedIn());
    }

    @Test
    @DisplayName("an account that can't be written still works now, and says that it isn't saved")
    void notSaved() throws Exception {
        Files.createDirectory(dir.resolve("skybound_accounts.txt.new"));
        SignIn s = up("Noa", "secret1");
        assertTrue(s.ok());
        assertFalse(s.saved());
    }

    @Test
    @DisplayName("the admin signs in at the same door, and nobody can sign up with that name")
    void admin() {
        assertTrue(door.isReserved(" BOSS "));
        assertFalse(door.isReserved("Noa"));
        assertEquals(Problem.NAME_RESERVED, up("boss", "secret1").problem());
        char[] password = "only-for-tests".toCharArray();
        SignIn s = door.signIn(" Boss", password);
        assertEquals(new SignIn(Problem.NONE, Kind.ADMIN, "Boss", 0, true, null), s);
        assertArrayEquals(new char[password.length], password);
        assertTrue(door.admin().isLoggedIn());
        door.signOut();
        assertFalse(door.admin().isLoggedIn());
    }

    @Test
    @DisplayName("a wrong admin password looks like any other, also when it is tried too often")
    void sameAnswers() {
        for (int i = 0; i < 6; i++) {
            assertEquals(in("nobody", "wrong!"), in("Boss", "wrong!"));
            assertEquals(in("nobody", ""), in("Boss", ""));
        }
        SignIn s = in("Boss", "only-for-tests");
        assertEquals(new SignIn(Problem.WAIT, Kind.NONE, null, 60, true, null), s);
        clock.advance(Duration.ofSeconds(60));
        assertTrue(in("Boss", "only-for-tests").ok());
    }

    @Test
    @DisplayName("a seat is for players only and leaves the admin signed in; the main door doesn't")
    void seat() {
        up("Noa", "secret1");
        in("Boss", "only-for-tests");
        assertEquals("Noa", door.signInSeat("noa", "secret1".toCharArray()).name());
        assertEquals(Problem.WRONG, door.signInSeat("Boss", "only-for-tests".toCharArray()).problem());
        assertTrue(door.admin().isLoggedIn());
        assertEquals(Kind.PLAYER, in("Noa", "secret1").kind());
        assertFalse(door.admin().isLoggedIn());
    }

    @Test
    @DisplayName("a damaged admin file: players still sign in, and a wrong name says what is the matter")
    void damagedAdminFile() throws Exception {
        up("Noa", "secret1");
        Files.writeString(adminFile, "rubbish");
        assertNull(in("Noa", "secret1").note());
        for (String name : List.of("Boss", "nobody")) {
            SignIn s = in(name, "only-for-tests");
            assertEquals(Problem.WRONG, s.problem());
            assertNotNull(s.note());
            assertFalse(s.note().contains("Boss"));
        }
        assertEquals("rubbish", Files.readString(adminFile), "never replaced");
    }
}
