package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.11: the surprises that change the turn, losing a turn (FR-36) and the UltraBoost roll (FR-37).
 * <p>
 * A Medium game on a small board with a single special square, a surprise on green's step 20. Every test says what
 * the step die shows; the Boost die always shows 2, so a roll walks exactly what the step die shows.
 */
class GameTest {

    private static final int HERE = 20;

    private Player green;
    private Player red;
    private Player blue;
    private Game game;

    @BeforeEach
    void setUp() {
        green = new Player("Green", PlayerColor.GREEN);
        red = new Player("Red", PlayerColor.RED);
        blue = new Player("Blue", PlayerColor.BLUE);
        game = newGame(green, red);
    }

    private Game newGame(Player... players) {
        Game g = new Game(Difficulty.MEDIUM, List.of(players), Clock.systemUTC(), new Random(1));
        g.start(BoardFactory.create(Difficulty.EASY, new Random(1)));
        for (Square s : g.getBoard().getTrack()) {
            if (s.getType() == SquareType.PROTECTED) {
                s.mark(SquareType.NORMAL, null);
            }
        }
        g.getBoard().squareAt(PlayerColor.GREEN, HERE).mark(SquareType.SURPRISE, null);
        return g;
    }

    /** What the step die shows, roll after roll. */
    private void stepDie(int... rolls) {
        int[] boosts = new int[rolls.length];
        Arrays.fill(boosts, 2);
        game.setDice(new BoostDice(fixed(6, rolls), fixed(3, boosts)));
    }

    private void put(Player player, int number, int steps) {
        player.getPiece(number).enterBoard();
        player.getPiece(number).moveTo(steps);
    }

    /** Green rolls {@code roll}, lands on the surprise square with piece 1 and takes the surprise. */
    private void greenTakes(Surprise surprise, int roll) {
        put(green, 1, HERE - roll);
        game.useSurprises(() -> surprise);
        game.roll(green);
        game.move(green, game.getLegalMoves().stream().filter(m -> m.piece() == green.getPiece(1)).findFirst()
                .orElseThrow());
        game.takeSurprise(green);
    }

    // ---- losing a turn (FR-36)

    @Test
    @DisplayName("the player's next turn is marked as lost")
    void testLoseTurnMarksNextTurn() {
        stepDie(3);
        greenTakes(Surprise.LOSE_TURN, 3);
        assertTrue(game.losesNextTurn(green));
        assertSame(red, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("after a 6 the roll again is cancelled and the turn passes")
    void testLoseTurnAfterSixCancelsExtraRoll() {
        stepDie(6);
        greenTakes(Surprise.LOSE_TURN, 6);
        assertEquals(TurnOutcome.MOVED, game.getOutcome());
        assertSame(red, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("a new game has no lost turn waiting")
    void testRestartClearsPenalty() {
        stepDie(3);
        greenTakes(Surprise.LOSE_TURN, 3);
        game.start();
        assertFalse(game.losesNextTurn(green));
    }
}
