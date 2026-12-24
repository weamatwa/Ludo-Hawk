package Analysis.account;

import Analysis.account.Accounts.Problem;
import Model.GameSetup;
import Model.ManualClock;
import Model.PlayerColor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Names, passwords, the wait after wrong ones, and what the file may hold. */
class AccountsTest {

    private final ManualClock clock = new ManualClock();
    private final Accounts all = new Accounts(clock, 1_000);

    private static char[] pw(String s) {
        return s.toCharArray();
    }

    private Problem up(String name, String password) {
        return all.signUp(name, pw(password), n -> n.equalsIgnoreCase("boss"));
    }

    private Problem in(String name, String password) {
        return all.signIn(name, pw(password));
    }

    @Test
    @DisplayName("an account is found however its name is typed, and keeps the name as written")
    void names() {
        assertEquals(Problem.NONE, up("  Noa   Bar ", "secret1"));
        assertEquals("Noa Bar", all.written("noa  BAR"));
        assertTrue(all.exists("NOA BAR"));
        assertEquals(Problem.NAME_TAKEN, up("noa bar", "another1"));
        assertEquals(Problem.NONE, in("nOa bar", "secret1"));
        assertEquals(Problem.NONE, up("נועה", "סיסמה1"));
        assertEquals(Problem.NONE, in("נועה", "סיסמה1"));
        assertNull(all.written("omer"));
        assertFalse(all.exists(null));
    }

    @Test
    @DisplayName("names that can't be used are refused, and the others are good names for the game too")
    void nameRules() {
        assertEquals(Problem.NAME_EMPTY, up(null, "secret1"));
        assertEquals(Problem.NAME_EMPTY, up(" \t ", "secret1"));
        assertEquals(Problem.NAME_LONG, up("a".repeat(21), "secret1"));
        assertEquals(Problem.NAME_RESERVED, up("Boss", "secret1"));
        for (String bad : List.of("a\nb", "a\tb", "\0", "a\u007F", "a\u0085b", "half\uD83D", "a\uFFFD")) {
            assertEquals(Problem.NAME_RESERVED, up(bad, "secret1"));
        }
        assertEquals(List.of(), all.names());
        for (String good : List.of("a".repeat(20), "x", "O'Neil: 1", "\uD83D\uDE00")) {
            assertEquals(Problem.NONE, up(good, "secret1"));
            GameSetup game = new GameSetup();
            game.addPlayer(all.written(good), PlayerColor.GREEN);
            game.addPlayer("somebody", PlayerColor.BLUE);
            assertEquals(List.of(), game.validate());
        }
    }

    @Test
    @DisplayName("a password has 6 to 100 characters")
    void passwordRules() {
        assertEquals(Problem.PASSWORD_SHORT, all.signUp("a", null, n -> false));
        assertEquals(Problem.PASSWORD_SHORT, up("a", "12345"));
        assertEquals(Problem.PASSWORD_LONG, up("a", "1".repeat(101)));
        assertEquals(Problem.NONE, up("a", "123456"));
        assertEquals(Problem.NONE, up("b", "1".repeat(100)));
        assertEquals(Problem.NONE, in("b", "1".repeat(100)));
        assertEquals(Problem.WRONG, in("b", "1".repeat(99)));
    }

    @Test
    @DisplayName("five wrong passwords in a row block the name for a minute, also with the right one")
    void lockout() {
        up("Noa", "secret1");
        up("Omer", "secret2");
        for (int i = 0; i < 4; i++) {
            assertEquals(Problem.WRONG, in("Noa", "wrong!"));
            assertEquals(Problem.WRONG, in("noa", ""), "an empty field is not a try");
        }
        assertEquals(Problem.NONE, in("Noa", "secret1"));
        for (int i = 0; i < 4; i++) {
            assertEquals(Problem.WRONG, in(i % 2 == 0 ? "Noa" : " NOA ", "wrong!"), "a right one starts again");
        }
        assertEquals(0, all.secondsLeft("Noa"));
        assertEquals(Problem.WAIT, in("Noa", "wrong!"));
        assertEquals(60, all.secondsLeft("noa"));
        assertEquals(Problem.WAIT, in("Noa", "secret1"));
        assertEquals(Problem.WAIT, all.changePassword("Noa", pw("secret1"), pw("secret9")));
        assertEquals(Problem.NONE, in("Omer", "secret2"), "others don't wait");
        clock.advance(Duration.ofMillis(59_001));
        assertEquals(1, all.secondsLeft("Noa"));
        assertEquals(Problem.WAIT, in("Noa", "secret1"));
        clock.advance(Duration.ofMillis(999));
        assertEquals(0, all.secondsLeft("Noa"));
        assertEquals(Problem.WRONG, in("Noa", "wrong!"), "counted from the start again");
        assertEquals(Problem.NONE, in("Noa", "secret1"));
    }

    @Test
    @DisplayName("a name without an account answers like one with an account")
    void unknownName() {
        up("Noa", "secret1");
        for (int i = 0; i < 6; i++) {
            assertEquals(in("Noa", "wrong!"), in("nobody", "wrong!"));
        }
        assertEquals(all.secondsLeft("Noa"), all.secondsLeft("nobody"));
        assertEquals(Problem.NAME_EMPTY, in(" ", "secret1"));
    }

    @Test
    @DisplayName("tries made at the same time are all counted")
    void together() {
        up("Noa", "secret1");
        List<Problem> got = IntStream.range(0, 20).parallel().mapToObj(i -> in("Noa", "wrong!")).toList();
        assertEquals(4, got.stream().filter(p -> p == Problem.WRONG).count());
        assertEquals(16, got.stream().filter(p -> p == Problem.WAIT).count());
    }

    @Test
    @DisplayName("a new password needs the old one")
    void change() {
        up("Noa", "secret1");
        assertEquals(Problem.PASSWORD_SHORT, all.changePassword("Noa", pw("secret1"), pw("12345")));
        assertEquals(Problem.WRONG, all.changePassword("Noa", pw("wrong!"), pw("secret2")));
        assertEquals(Problem.WRONG, all.changePassword("nobody", pw("wrong!"), pw("secret2")));
        assertEquals(Problem.NONE, all.changePassword("NOA", pw("secret1"), pw("secret2")));
        assertEquals(Problem.WRONG, in("Noa", "secret1"));
        assertEquals(Problem.NONE, in("Noa", "secret2"));
        assertEquals("Noa", all.written("noa"));
    }

    @Test
    @DisplayName("every password array is cleared, whatever the answer")
    void cleared() {
        List<char[]> given = new ArrayList<>();
        for (String s : List.of("secret1", "123", "secret1")) {
            char[] p = pw(s);
            given.add(p);
            all.signUp("Noa", p, n -> false);
        }
        for (String s : List.of("secret1", "wrong!")) {
            char[] p = pw(s);
            given.add(p);
            all.signIn("Noa", p);
        }
        for (String s : List.of("wrong!", "secret1")) {
            char[] old = pw(s);
            char[] next = pw("secret2");
            given.addAll(List.of(old, next));
            all.changePassword("Noa", old, next);
        }
        given.forEach(p -> assertArrayEquals(new char[p.length], p));
    }

    @Test
    @DisplayName("lines come back with the same accounts, and never hold a password")
    void lines() {
        up("Noa Bar", "secret1");
        up("Omer", "secret1");
        List<String> lines = all.toLines();
        assertFalse(String.join("", lines).contains("secret1"));
        assertNotEquals(lines.get(0).split(" ")[1], lines.get(1).split(" ")[1], "each has its own salt");
        assertEquals("2 accounts", all.toString());
        Accounts back = Accounts.fromLines(lines);
        assertEquals(0, back.damaged());
        assertEquals(List.of("Noa Bar", "Omer"), back.names());
        assertEquals(lines, back.toLines());
        assertEquals(Problem.NONE, back.signIn("noa bar", pw("secret1")));
    }

    @Test
    @DisplayName("damaged lines are left out and counted, and the rest is kept")
    void damaged() {
        up("Noa", "secret1");
        String good = all.toLines().get(0);
        String hash = good.split(" ")[1];
        List<String> bad = List.of("rubbish", "account", "account " + hash, "account " + hash + " ",
                "account " + hash + " " + "a".repeat(21), "account " + hash + " a\tb", "account " + hash + " a\uFFFD",
                "account x" + hash + " Omer", "account " + hash.replace(":1000:", ":999:") + " Omer",
                "account " + hash.replace(":1000:", ":99999999:") + " Omer",
                "account " + hash.replace(":1000:", ":-1000:") + " Omer", "account " + hash + "* Omer",
                "account pbkdf2-sha256:1000:: Omer", good.replace("Noa", "NOA"));
        List<String> lines = new ArrayList<>(List.of(good, ""));
        lines.addAll(bad);
        lines.addAll(Arrays.asList(null, "  "));
        Accounts back = Accounts.fromLines(lines);
        assertEquals(List.of("Noa"), back.names());
        assertEquals(bad.size(), back.damaged());
    }

    @Test
    @DisplayName("new accounts of the real game use as many rounds as the admin's")
    void rounds() {
        Accounts real = new Accounts();
        assertEquals(Problem.NONE, real.signUp("Noa", pw("secret1"), n -> false));
        assertTrue(real.toLines().get(0).startsWith("account pbkdf2-sha256:" + Model.AdminCredential.ITERATIONS + ":"));
    }
}
