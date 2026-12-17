package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T3.11 (Samir): the game setup form's rules, which had no test of their own. FR-01: 2, 3 or 4 players and a
 * difficulty. FR-02: every player needs a name or nickname of 1 to 30 characters and a color no other player has; if
 * a field is empty, or a name or color repeats, the game doesn't start and the problem is shown at that field.
 * FR-03: the turn order is the order the players were entered.
 */
@DisplayName("Game setup (FR-01, FR-02, FR-03)")
class GameSetupTest {

    private static final PlayerColor[] COLORS = PlayerColor.values();

    private GameSetup setup;

    @BeforeEach
    void newSetup() {
        setup = new GameSetup();
        setup.setDifficulty(Difficulty.MEDIUM);
    }

    /** Adds players named P1, P2, ... with the colors in order. */
    private void players(int count) {
        for (int i = 0; i < count; i++) {
            setup.addPlayer("P" + (i + 1), COLORS[i % COLORS.length]);
        }
    }

    private static GameSetup.Problem problem(int player, GameSetup.Field field, String message) {
        return new GameSetup.Problem(player, field, message);
    }

    // ---- FR-01: number of players, boundary values

    @ParameterizedTest(name = "{0} players")
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("JU-S16: 2, 3 and 4 players with names and colors can start")
    void allowedPlayerCounts(int count) {
        players(count);
        assertEquals(List.of(), setup.validate());
        assertEquals(count, setup.createGame().getPlayers().size());
    }

    @ParameterizedTest(name = "{0} players")
    @ValueSource(ints = {0, 1})
    @DisplayName("JU-S17: fewer than 2 players can't start")
    void tooFewPlayers(int count) {
        players(count);
        assertEquals(List.of(problem(-1, GameSetup.Field.PLAYERS, "A game needs 2 to 4 players.")), setup.validate());
    }

    @Test
    @DisplayName("JU-S18: a 5th player can't start, even with a name and a color of its own")
    void fivePlayers() {
        players(4);
        setup.addPlayer("P5", null);
        assertTrue(setup.validate().contains(problem(-1, GameSetup.Field.PLAYERS, "A game needs 2 to 4 players.")));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Difficulty.class)
    @DisplayName("JU-S19: every difficulty can be chosen, and the game keeps it")
    void everyDifficulty(Difficulty level) {
        setup.setDifficulty(level);
        players(2);
        assertEquals(level, setup.createGame().getDifficulty());
    }

    @Test
    @DisplayName("JU-S20: no difficulty chosen can't start")
    void noDifficulty() {
        setup.setDifficulty(null);
        players(2);
        assertEquals(List.of(problem(-1, GameSetup.Field.DIFFICULTY, "Pick a difficulty.")), setup.validate());
    }

    // ---- FR-02: names, boundary values 0, 1, 30 and 31 characters

    @Test
    @DisplayName("JU-S21: a name of 1 character is enough")
    void oneCharacterName() {
        setup.addPlayer("A", PlayerColor.GREEN);
        setup.addPlayer("B", PlayerColor.YELLOW);
        assertEquals(List.of(), setup.validate());
    }

    @Test
    @DisplayName("JU-S22: a name of exactly 30 characters is allowed")
    void thirtyCharacterName() {
        String name = "N".repeat(GameSetup.MAX_NAME_LENGTH);
        setup.addPlayer(name, PlayerColor.GREEN);
        setup.addPlayer("Mor", PlayerColor.YELLOW);
        assertEquals(List.of(), setup.validate());
        assertEquals(name, setup.createGame().getPlayers().get(0).getName());
    }

    @Test
    @DisplayName("JU-S23: a name of 31 characters is refused at that player's name")
    void thirtyOneCharacterName() {
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("N".repeat(GameSetup.MAX_NAME_LENGTH + 1), PlayerColor.YELLOW);
        assertEquals(List.of(problem(1, GameSetup.Field.NAME, "Keep the name to 30 characters or less.")),
                setup.validate());
    }

    @Test
    @DisplayName("JU-S24: 30 characters plus spaces around them is still 30: the spaces don't count")
    void spacesDontCountForTheLength() {
        setup.addPlayer("  " + "N".repeat(GameSetup.MAX_NAME_LENGTH) + "  ", PlayerColor.GREEN);
        setup.addPlayer("Mor", PlayerColor.YELLOW);
        assertEquals(List.of(), setup.validate());
    }

    @ParameterizedTest(name = "name \"{0}\"")
    @ValueSource(strings = {"", " "})
    @DisplayName("JU-S25: an empty name is refused at that player's name")
    void emptyName(String name) {
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer(name, PlayerColor.YELLOW);
        assertEquals(List.of(problem(1, GameSetup.Field.NAME, "Enter a name or nickname.")), setup.validate());
    }

    @Test
    @DisplayName("JU-S26: a missing name (null) is refused like an empty one")
    void nullName() {
        setup.addPlayer(null, PlayerColor.GREEN);
        setup.addPlayer("Mor", PlayerColor.YELLOW);
        assertEquals(List.of(problem(0, GameSetup.Field.NAME, "Enter a name or nickname.")), setup.validate());
    }

    @Test
    @DisplayName("JU-S27: the same name in another letter case is a repeated name, shown at the second player")
    void repeatedNameIgnoresCase() {
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("MOR", PlayerColor.YELLOW);
        assertEquals(List.of(problem(1, GameSetup.Field.NAME, "Another player already has this name.")),
                setup.validate());
    }

    // ---- FR-02: colors

    @Test
    @DisplayName("JU-S28: a player without a color is refused at that player's color")
    void noColor() {
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("Noy", null);
        assertEquals(List.of(problem(1, GameSetup.Field.COLOR, "Pick a color.")), setup.validate());
    }

    @Test
    @DisplayName("JU-S29: a color already taken is refused at the player who took it second")
    void repeatedColor() {
        setup.addPlayer("Mor", PlayerColor.BLUE);
        setup.addPlayer("Noy", PlayerColor.GREEN);
        setup.addPlayer("Tal", PlayerColor.BLUE);
        assertEquals(List.of(problem(2, GameSetup.Field.COLOR, "This color is taken, pick another one.")),
                setup.validate());
    }

    @Test
    @DisplayName("JU-S30: every problem of the form is reported at once, each at its own field")
    void allProblemsAtOnce() {
        setup.addPlayer("", PlayerColor.GREEN);
        setup.addPlayer("Noy", PlayerColor.GREEN);
        assertEquals(List.of(problem(0, GameSetup.Field.NAME, "Enter a name or nickname."),
                problem(1, GameSetup.Field.COLOR, "This color is taken, pick another one.")), setup.validate());
    }

    @Test
    @DisplayName("JU-S31: a setup with problems doesn't start a game")
    void createGameRefusedWithProblems() {
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("Mor", PlayerColor.YELLOW);
        assertThrows(IllegalStateException.class, setup::createGame);
    }

    // ---- FR-03: turn order, and starting over

    @Test
    @DisplayName("JU-S32: the turn order is the order the players were entered, not the order of the colors")
    void entryOrder() {
        setup.addPlayer("Tal", PlayerColor.BLUE);
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("Noy", PlayerColor.YELLOW);
        List<Player> players = setup.createGame().getPlayers();
        assertEquals(List.of("Tal", "Mor", "Noy"), players.stream().map(Player::getName).toList());
        assertEquals(List.of(PlayerColor.BLUE, PlayerColor.GREEN, PlayerColor.YELLOW),
                players.stream().map(Player::getColor).toList());
    }

    @Test
    @DisplayName("JU-S33: clearing the players empties the form, so a new setup starts from nothing")
    void clearPlayers() {
        players(3);
        setup.clearPlayers();
        assertEquals(0, setup.playerCount());
        assertEquals(List.of(problem(-1, GameSetup.Field.PLAYERS, "A game needs 2 to 4 players.")), setup.validate());
    }
}
