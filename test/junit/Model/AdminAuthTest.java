package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** T2.11: logging in as the admin (FR-43, FR-48, NFR-05) and the lockout after 5 wrong logins (NFR-06). */
@DisplayName("Admin login and lockout (FR-43, FR-48, NFR-05, NFR-06)")
class AdminAuthTest {

    @TempDir
    Path dir;

    private final ManualClock clock = new ManualClock();
    private AdminAuth auth;

    @BeforeEach
    void account() throws IOException {
        Path file = dir.resolve(AdminAccountFile.FILE_NAME);
        Files.writeString(file, AdminCredentialTest.fast("boss", "s3cret!").toLine() + "\n", StandardCharsets.UTF_8);
        auth = new AdminAuth(new AdminAccountFile(file), clock);
    }

    private AdminAuth.Result right() {
        return auth.logIn("boss", "s3cret!".toCharArray()).result();
    }

    private AdminAuth.Attempt wrong() {
        return auth.logIn("boss", "nope".toCharArray());
    }

    private void wrongTimes(int n) {
        for (int i = 0; i < n; i++) {
            wrong();
        }
    }

    @Nested
    @DisplayName("logging in")
    class LoggingIn {

        @Test
        @DisplayName("the right username and password log in; requireLoggedIn passes")
        void rightLogin() {
            assertFalse(auth.isLoggedIn());
            assertEquals(AdminAuth.Result.LOGGED_IN, right());
            assertTrue(auth.isLoggedIn());
            assertDoesNotThrow(auth::requireLoggedIn);
        }

        @Test
        @DisplayName("wrong username, wrong password and both wrong give exactly the same answer")
        void sameAnswerForEveryMistake() {
            AdminAuth.Attempt badName = auth.logIn("bos", "s3cret!".toCharArray());
            AdminAuth.Attempt badPassword = auth.logIn("boss", "s3cret".toCharArray());
            AdminAuth.Attempt both = auth.logIn("x", "y".toCharArray());
            AdminAuth.Attempt caseOnly = auth.logIn("BOSS", "S3CRET!".toCharArray());
            AdminAuth.Attempt expected = new AdminAuth.Attempt(AdminAuth.Result.WRONG, 0, null);
            assertEquals(expected, badName);
            assertEquals(expected, badPassword);
            assertEquals(expected, both);
            assertEquals(expected, caseOnly);
            assertFalse(auth.isLoggedIn());
        }

        @Test
        @DisplayName("blank or null fields aren't a login attempt and aren't counted")
        void blankFields() {
            AdminAuth.Attempt blank = new AdminAuth.Attempt(AdminAuth.Result.BLANK, 0, null);
            assertEquals(blank, auth.logIn("", "s3cret!".toCharArray()));
            assertEquals(blank, auth.logIn("   ", "s3cret!".toCharArray()));
            assertEquals(blank, auth.logIn("boss", new char[0]));
            assertEquals(blank, auth.logIn(null, "s3cret!".toCharArray()));
            assertEquals(blank, auth.logIn("boss", null));
            assertEquals(blank, auth.logIn(null, null));
            assertEquals(0, auth.failures());
            assertFalse(auth.isLoggedIn());
        }

        @Test
        @DisplayName("logging out ends it; a new login works again")
        void logOutAndBackIn() {
            right();
            auth.logOut();
            assertFalse(auth.isLoggedIn());
            assertThrows(SecurityException.class, auth::requireLoggedIn);
            assertEquals(AdminAuth.Result.LOGGED_IN, right());
            assertTrue(auth.isLoggedIn());
        }

        @Test
        @DisplayName("after logging out, requireLoggedIn refuses again, also after a second log out (FR-43)")
        void requireLoggedInAfterLogout() {
            assertEquals(AdminAuth.Result.LOGGED_IN, right());
            assertDoesNotThrow(auth::requireLoggedIn);
            auth.logOut();
            assertThrows(SecurityException.class, auth::requireLoggedIn);
            auth.logOut();
            assertFalse(auth.isLoggedIn());
            assertThrows(SecurityException.class, auth::requireLoggedIn);
        }

        @Test
        @DisplayName("nothing is allowed before a login, and a failed login ends an earlier one")
        void notLoggedIn() {
            assertThrows(SecurityException.class, auth::requireLoggedIn);
            right();
            wrong();
            assertFalse(auth.isLoggedIn());
            assertThrows(SecurityException.class, auth::requireLoggedIn);
        }

        @Test
        @DisplayName("the typed password array is left for the caller to clear")
        void passwordArrayUntouched() {
            char[] typed = "s3cret!".toCharArray();
            auth.logIn("boss", typed);
            assertArrayEquals("s3cret!".toCharArray(), typed);
        }

        @Test
        @DisplayName("a damaged admin file: no login, not counted, file untouched, nothing locks")
        void damagedFile() throws IOException {
            Path file = dir.resolve(AdminAccountFile.FILE_NAME);
            Files.writeString(file, "test:test123\n", StandardCharsets.UTF_8);
            for (int i = 0; i < 2 * AdminAuth.MAX_FAILURES; i++) {
                AdminAuth.Attempt a = auth.logIn("test", "test123".toCharArray());
                assertEquals(AdminAuth.Result.UNAVAILABLE, a.result());
                assertFalse(a.problem().contains("test123"));
            }
            assertFalse(auth.isLoggedIn());
            assertEquals(0, auth.failures());
            assertEquals("test:test123\n", Files.readString(file));
        }

        @Test
        @DisplayName("a new copy of the game: the predefined admin test / test123 logs in")
        void predefinedAdminOnACleanCopy(@TempDir Path clean) {
            AdminAuth fresh = new AdminAuth(new AdminAccountFile(clean.resolve(AdminAccountFile.FILE_NAME)), clock);
            assertEquals(AdminAuth.Result.WRONG, fresh.logIn("test", "wrong".toCharArray()).result());
            assertEquals(AdminAuth.Result.LOGGED_IN, fresh.logIn("test", "test123".toCharArray()).result());
        }
    }

    @Nested
    @DisplayName("lockout (NFR-06)")
    class Lockout {

        @Test
        @DisplayName("4 wrong logins don't lock; the 5th locks for 60 seconds")
        void fifthLocks() {
            for (int i = 1; i < AdminAuth.MAX_FAILURES; i++) {
                assertEquals(AdminAuth.Result.WRONG, wrong().result(), "attempt " + i);
            }
            assertEquals(new AdminAuth.Attempt(AdminAuth.Result.LOCKED, 60, null), wrong());
        }

        @Test
        @DisplayName("while locked even the right password is refused, with the same message for any input")
        void rightPasswordRefusedWhileLocked() {
            wrongTimes(5);
            clock.advance(Duration.ofSeconds(10));
            AdminAuth.Attempt expected = new AdminAuth.Attempt(AdminAuth.Result.LOCKED, 50, null);
            assertEquals(expected, auth.logIn("boss", "s3cret!".toCharArray()));
            assertEquals(expected, auth.logIn("x", "y".toCharArray()));
            assertEquals(expected, auth.logIn("", null), "even blank fields");
            assertFalse(auth.isLoggedIn());
        }

        @Test
        @DisplayName("still locked 1 ms before 60 seconds; open at exactly 60 seconds")
        void boundary() {
            wrongTimes(5);
            clock.advance(Duration.ofSeconds(60).minusMillis(1));
            AdminAuth.Attempt last = auth.logIn("boss", "s3cret!".toCharArray());
            assertEquals(AdminAuth.Result.LOCKED, last.result());
            assertEquals(1, last.secondsLeft(), "rounded up, never shows 0");
            clock.advance(Duration.ofMillis(1));
            assertEquals(AdminAuth.Result.LOGGED_IN, right());
        }

        @Test
        @DisplayName("trying while locked doesn't make the lock longer")
        void triesDontExtend() {
            wrongTimes(5);
            for (int s = 0; s < 6; s++) {
                clock.advance(Duration.ofSeconds(10));
                wrong();
            }
            assertEquals(AdminAuth.Result.LOGGED_IN, right(), "60 seconds after the lock started");
        }

        @Test
        @DisplayName("after the lock the count starts again: one more mistake isn't a new lock")
        void countRestartsAfterLock() {
            wrongTimes(5);
            clock.advance(AdminAuth.LOCKOUT);
            assertEquals(AdminAuth.Result.WRONG, wrong().result());
            wrongTimes(3);
            assertEquals(AdminAuth.Result.LOCKED, wrong().result(), "the 5th in a row after the lock");
        }

        @Test
        @DisplayName("a right login resets the count")
        void successResets() {
            wrongTimes(4);
            assertEquals(AdminAuth.Result.LOGGED_IN, right());
            auth.logOut();
            wrongTimes(4);
            assertEquals(4, auth.failures());
            assertEquals(AdminAuth.Result.LOGGED_IN, right(), "4 + 4 isn't 5 in a row");
        }

        @Test
        @DisplayName("blank fields between mistakes don't count, but don't reset the count either")
        void blankBetweenMistakes() {
            wrongTimes(4);
            auth.logIn("", "".toCharArray());
            assertEquals(AdminAuth.Result.LOCKED, wrong().result());
        }

        @Test
        @DisplayName("three lock cycles in a row behave the same")
        void repeatedCycles() {
            for (int cycle = 1; cycle <= 3; cycle++) {
                wrongTimes(4);
                assertEquals(AdminAuth.Result.LOCKED, wrong().result(), "cycle " + cycle);
                assertEquals(AdminAuth.Result.LOCKED, right(), "cycle " + cycle);
                clock.advance(AdminAuth.LOCKOUT);
            }
            assertEquals(AdminAuth.Result.LOGGED_IN, right());
        }

        @Test
        @DisplayName("the lock lives in memory: a new AdminAuth on the same admin file starts unlocked (NFR-06)")
        void newAuthStartsUnlocked() throws IOException {
            Path file = dir.resolve(AdminAccountFile.FILE_NAME);
            byte[] before = Files.readAllBytes(file);
            wrongTimes(AdminAuth.MAX_FAILURES);
            assertEquals(AdminAuth.Result.LOCKED, right(), "the old one is locked");
            AdminAuth fresh = new AdminAuth(new AdminAccountFile(file), clock);
            assertEquals(0, fresh.failures());
            assertEquals(AdminAuth.Result.LOGGED_IN, fresh.logIn("boss", "s3cret!".toCharArray()).result(),
                    "no time has passed, and the new one still lets the admin in");
            assertEquals(AdminAuth.Result.LOCKED, right(), "the old one stays locked until its 60 seconds are over");
            assertArrayEquals(before, Files.readAllBytes(file), "the lock is never written to the admin file");
        }
    }
}
