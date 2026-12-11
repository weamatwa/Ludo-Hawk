package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.ArrayList;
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

    /** The current player rolls a number that gives no move, so the turn passes. */
    private void rollWithoutMove() {
        game.roll(game.getCurrentPlayer());
        assertEquals(TurnOutcome.NO_MOVE, game.getOutcome(), "test setup: nobody can move");
    }

    @Test
    @DisplayName("with two players the opponent plays twice in a row")
    void testLostTurnIsSkipped() {
        stepDie(3, 1);
        greenTakes(Surprise.LOSE_TURN, 3);
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer());
        assertTrue(game.canRoll(red));
    }

    @Test
    @DisplayName("after the lost turn the player plays as usual")
    void testPlayerReturnsAfterPenalty() {
        stepDie(3, 1, 1);
        greenTakes(Surprise.LOSE_TURN, 3);
        rollWithoutMove();
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer());
        assertFalse(game.losesNextTurn(green));
    }

    @Test
    @DisplayName("with three players the order stays the same after a skip")
    void testThreePlayerOrderAfterSkip() {
        game = newGame(green, red, blue);
        stepDie(3, 1, 1, 1);
        greenTakes(Surprise.LOSE_TURN, 3);
        rollWithoutMove();
        assertSame(blue, game.getCurrentPlayer());
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer(), "green is skipped");
        rollWithoutMove();
        assertSame(blue, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("two players who both lose a turn are each skipped once")
    void testBothPlayersPenalisedEachSkipOnce() {
        game = newGame(green, red, blue);
        game.useSurprises(() -> Surprise.LOSE_TURN);
        put(green, 1, HERE - 3);
        putBeforeSurprise(red, 2);
        stepDie(3, 2, 1, 1);
        for (Player p : List.of(green, red)) {
            game.roll(p);
            game.move(p, game.getLegalMoves().get(0));
            game.takeSurprise(p);
        }
        rollWithoutMove();
        assertSame(blue, game.getCurrentPlayer(), "green and red are skipped, so blue plays again");
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer());
    }

    /** Puts piece 1 of {@code player} {@code before} squares before the surprise square. */
    private void putBeforeSurprise(Player player, int before) {
        Board board = game.getBoard();
        Square surprise = board.squareAt(PlayerColor.GREEN, HERE);
        int step = before;
        while (board.squareAt(player.getColor(), step) != surprise) {
            step++;
        }
        put(player, 1, step - before);
    }

    @Test
    @DisplayName("listeners hear who was skipped")
    void testSkippedPlayerIsAnnounced() {
        List<GameEvent> events = new ArrayList<>();
        stepDie(3, 1);
        greenTakes(Surprise.LOSE_TURN, 3);
        game.addListener(events::add);
        rollWithoutMove();
        assertEquals(List.of(GameEvent.Type.DICE_ROLLED, GameEvent.Type.TURN_SKIPPED),
                events.stream().map(GameEvent::type).toList());
        assertSame(green, events.get(1).player());
    }

    // ---- the UltraBoost roll (FR-37)

    @Test
    @DisplayName("the same player has to roll at once")
    void testUltraBoostGivesImmediateRoll() {
        stepDie(3);
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        assertEquals(TurnOutcome.ULTRA_BOOST_ROLL, game.getOutcome());
        assertTrue(game.canRoll(green));
    }

    @Test
    @DisplayName("on Medium that roll uses the UltraBoost die, not the Boost die")
    void testSpecialRollUsesUltraBoostOnMedium() {
        stepDie(3, 2);
        game.setUltraBoostDie(fixed(6, 5));
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        assertEquals("UltraBoost", game.getNextDice().multiplierName());
        assertEquals(new DiceRoll(2, 5), game.roll(green));
    }

    @Test
    @DisplayName("any of the player's pieces can be moved, not only the one that landed")
    void testSpecialRollCanMoveAnyPiece() {
        stepDie(3, 2);
        game.setUltraBoostDie(fixed(6, 2));
        put(green, 2, 5);
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        game.roll(green);
        assertEquals(List.of(green.getPiece(1), green.getPiece(2)),
                game.getLegalMoves().stream().map(Move::piece).toList());
    }

    @Test
    @DisplayName("another player can't take the roll")
    void testOtherPlayerCannotTakeSpecialRoll() {
        stepDie(3, 2);
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        assertThrows(IllegalStateException.class, () -> game.roll(red));
        assertTrue(game.canRoll(green));
    }

    @Test
    @DisplayName("a new game starts with the level's dice")
    void testRestartClearsSpecialRoll() {
        stepDie(3);
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        game.start();
        assertSame(game.getDice(), game.getNextDice());
    }
}
