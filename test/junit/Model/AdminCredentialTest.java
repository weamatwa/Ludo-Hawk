package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.SecureRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** T2.11: the admin password is kept only as a salted PBKDF2 hash (NFR-05). */
@DisplayName("Admin credential: salted PBKDF2 hash (NFR-05)")
class AdminCredentialTest {

    /** Few rounds so the tests stay fast; the real account uses AdminCredential.ITERATIONS. */
    static final int FAST = AdminCredential.MIN_ITERATIONS;

    static AdminCredential fast(String username, String password) {
        return AdminCredential.create(username, password.toCharArray(), FAST, new SecureRandom());
    }

    @Test
    @DisplayName("the predefined admin is test / test123, case-sensitive, with the full number of rounds")
    void predefinedAdmin() {
        AdminCredential admin = AdminCredential.PREDEFINED;
        assertEquals("test", admin.getUsername());
        assertEquals(AdminCredential.ITERATIONS, admin.getIterations());
        assertTrue(AdminCredential.ITERATIONS >= 600_000);
        assertTrue(admin.matches("test", "test123".toCharArray()));
        assertFalse(admin.matches("Test", "test123".toCharArray()), "usernames are case-sensitive");
        assertFalse(admin.matches("test", "TEST123".toCharArray()), "passwords are case-sensitive");
        assertFalse(admin.matches("test ", "test123".toCharArray()), "no trimming");
        assertFalse(admin.matches("test", "test123 ".toCharArray()));
        assertFalse(admin.matches("admin", "admin".toCharArray()));
    }

    @Test
    @DisplayName("wrong name, wrong password, both wrong, empty or null: no match")
    void noMatch() {
        AdminCredential c = fast("boss", "s3cret!");
        assertTrue(c.matches("boss", "s3cret!".toCharArray()));
        assertFalse(c.matches("bos", "s3cret!".toCharArray()));
        assertFalse(c.matches("boss", "s3cret".toCharArray()));
        assertFalse(c.matches("x", "y".toCharArray()));
        assertFalse(c.matches("boss", new char[0]));
        assertFalse(c.matches(null, "s3cret!".toCharArray()));
        assertFalse(c.matches("boss", null));
    }

    @Test
    @DisplayName("the stored line holds the salt and hash, never the password, and reads back the same")
    void storedLine() {
        AdminCredential c = fast("boss", "s3cret!");
        String line = c.toLine();
        assertFalse(line.contains("s3cret"), "no plaintext password");
        assertTrue(line.startsWith("boss:pbkdf2-sha256:" + FAST + ":"), line);
        AdminCredential back = AdminCredential.parse(line);
        assertTrue(back.matches("boss", "s3cret!".toCharArray()));
        assertEquals(line, back.toLine());
        assertFalse(c.toString().contains(line.split(":")[3]) || c.toString().contains(line.split(":")[4]),
                "toString never shows the salt or hash");
        assertFalse(AdminCredential.PREDEFINED.toLine().contains("test123"));
    }

    @Test
    @DisplayName("the same password gets a different salt and hash every time, and both still check out")
    void differentSalts() {
        AdminCredential a = fast("boss", "s3cret!");
        AdminCredential b = fast("boss", "s3cret!");
        String[] la = a.toLine().split(":");
        String[] lb = b.toLine().split(":");
        assertNotEquals(la[3], lb[3], "salt");
        assertNotEquals(la[4], lb[4], "hash");
        assertTrue(a.matches("boss", "s3cret!".toCharArray()) && b.matches("boss", "s3cret!".toCharArray()));
    }

    @Test
    @DisplayName("checking a password doesn't change the caller's array")
    void leavesThePasswordArray() {
        AdminCredential c = fast("boss", "s3cret!");
        char[] typed = "s3cret!".toCharArray();
        c.matches("boss", typed);
        assertArrayEquals("s3cret!".toCharArray(), typed);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "boss",
        "boss:pbkdf2-sha256:1000:AAAAAAAAAAAAAAAAAAAAAA==",
        "boss:sha256:1000:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "boss:pbkdf2-sha256:lots:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "boss:pbkdf2-sha256:999:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "boss:pbkdf2-sha256:10000001:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "boss:pbkdf2-sha256:1000:AAAA:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "boss:pbkdf2-sha256:1000:AAAAAAAAAAAAAAAAAAAAAA==:AAAA",
        "boss:pbkdf2-sha256:1000:not base64!:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        ":pbkdf2-sha256:1000:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "boss:pbkdf2-sha256:1000:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=:extra",
        "test123"
    })
    @DisplayName("a damaged or plaintext line is refused, never read as an account")
    void badLines(String line) {
        assertThrows(IllegalArgumentException.class, () -> AdminCredential.parse(line));
    }
}
