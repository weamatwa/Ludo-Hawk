package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Spaces before and after a name are dropped: the admin username at login (FR-43) and player names at setup (FR-01,
 * FR-02). Spaces inside a name, letter case and the password are kept as typed.
 */
@DisplayName("Spaces around usernames and player names are ignored")
class UsernameTrimTest {

    @Nested
    @DisplayName("admin login")
    class AdminLogin {

        @TempDir
        Path dir;

        private AdminAuth auth;

        @BeforeEach
        void account() throws IOException {
            Path file = dir.resolve(AdminAccountFile.FILE_NAME);
            Files.writeString(file, AdminCredentialTest.fast("test", "test123").toLine() + "\n",
                    StandardCharsets.UTF_8);
            auth = new AdminAuth(new AdminAccountFile(file), new ManualClock());
        }

        private AdminAuth.Result logIn(String username, String password) {
            return auth.logIn(username, password.toCharArray()).result();
        }

        @Test
        @DisplayName("trailing spaces: \"test \" logs in as test")
        void trailing() {
            assertEquals(AdminAuth.Result.LOGGED_IN, logIn("test ", "test123"));
            assertTrue(auth.isLoggedIn());
        }

        @Test
        @DisplayName("leading spaces: \" test\" logs in as test")
        void leading() {
            assertEquals(AdminAuth.Result.LOGGED_IN, logIn(" test", "test123"));
        }

        @ParameterizedTest(name = "typed \"{0}\"")
        @ValueSource(strings = {"  test  ", "\ttest"})
        @DisplayName("both sides, and a tab: \"  test  \" and \"\\ttest\" log in as test")
        void bothSides(String typed) {
            assertEquals(AdminAuth.Result.LOGGED_IN, logIn(typed, "test123"));
        }

        @Test
        @DisplayName("only spaces is a blank field, not a wrong login")
        void onlySpaces() {
            assertEquals(AdminAuth.Result.BLANK, logIn("   ", "test123"));
            assertEquals(0, auth.failures());
            assertFalse(auth.isLoggedIn());
        }

        @Test
        @DisplayName("the plain username still logs in")
        void unchanged() {
            assertEquals(AdminAuth.Result.LOGGED_IN, logIn("test", "test123"));
        }

        @Test
        @DisplayName("spaces inside the username are kept: \"te st\" is wrong")
        void insideKept() {
            assertEquals(AdminAuth.Result.WRONG, logIn("te st", "test123"));
            assertEquals(1, auth.failures());
        }

        @Test
        @DisplayName("letter case still counts after trimming: \" TEST \" is wrong")
        void caseKept() {
            assertEquals(AdminAuth.Result.WRONG, logIn(" TEST ", "test123"));
        }

        @Test
        @DisplayName("the password is never trimmed: \"test123 \" and \" test123\" are wrong")
        void passwordNotTrimmed() {
            assertEquals(AdminAuth.Result.WRONG, logIn("test", "test123 "));
            assertEquals(AdminAuth.Result.WRONG, logIn("test ", " test123"));
            assertEquals(2, auth.failures());
            assertFalse(auth.isLoggedIn());
        }
    }

    @Nested
    @DisplayName("player names")
    class PlayerNames {

        private GameSetup setup(String first, String second) {
            GameSetup setup = new GameSetup();
            setup.setDifficulty(Difficulty.MEDIUM);
            setup.addPlayer(first, PlayerColor.GREEN);
            setup.addPlayer(second, PlayerColor.YELLOW);
            return setup;
        }

        private List<String> names(Game game) {
            return game.getPlayers().stream().map(Player::getName).toList();
        }

        @ParameterizedTest(name = "typed \"{0}\"")
        @ValueSource(strings = {"test ", " test", "  test  "})
        @DisplayName("\"test \", \" test\" and \"  test  \" are all stored as test")
        void trimmed(String typed) {
            GameSetup setup = setup(typed, "Mor");
            assertTrue(setup.validate().isEmpty(), "no problem reported");
            assertEquals(List.of("test", "Mor"), names(setup.createGame()));
        }

        @Test
        @DisplayName("a name of only spaces is refused as empty")
        void onlySpaces() {
            List<GameSetup.Problem> problems = setup("   ", "Mor").validate();
            assertEquals(List.of(new GameSetup.Problem(0, GameSetup.Field.NAME, "Enter a name or nickname.")),
                    problems);
        }

        @Test
        @DisplayName("\"test\" and \" test \" are the same player name")
        void duplicateAfterTrim() {
            List<GameSetup.Problem> problems = setup("test", " test ").validate();
            assertEquals(List.of(new GameSetup.Problem(1, GameSetup.Field.NAME,
                    "Another player already has this name.")), problems);
        }

        @Test
        @DisplayName("spaces inside a name are kept: \" test user \" is test user")
        void insideKept() {
            assertEquals(List.of("test user", "Mor"), names(setup(" test user ", "Mor").createGame()));
        }

        @Test
        @DisplayName("names without outer spaces are unchanged, letter case included")
        void unchanged() {
            assertEquals(List.of("Test", "Mor Levi"), names(setup("Test", "Mor Levi").createGame()));
        }

        @Test
        @DisplayName("the trimmed name is what the results and the history row hold")
        void resultsAndHistory() {
            Game game = setup("  test  ", " Mor").createGame();
            GameResult result = new GameResult(Difficulty.MEDIUM, Instant.parse("2026-12-13T10:00:00Z"),
                    Duration.ofMinutes(12), game.getPlayers());
            assertEquals("test", result.winner().getName());
            HistoryRecord row = HistoryRecord.of(1, result, ZoneOffset.UTC);
            assertEquals(List.of("test", "Mor", "", ""), row.names());
            assertEquals("test", row.toFields().get(3));
            assertEquals("Mor", row.toFields().get(4));
        }
    }
}
