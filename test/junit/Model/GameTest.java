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
    @DisplayName("JU-W01: the player's next turn is marked as lost")
    void testLoseTurnMarksNextTurn() {
        stepDie(3);
        greenTakes(Surprise.LOSE_TURN, 3);
        assertTrue(game.losesNextTurn(green));
        assertSame(red, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("JU-W02: after a 6 the roll again is cancelled and the turn passes")
    void testLoseTurnAfterSixCancelsExtraRoll() {
        // the staff's reading of D5 (answers 57 and 95); the game's default is the team's, see JU-W23 on
        game.setLoseTurnAfterSix(Game.LoseTurnAfterSix.CANCEL_EXTRA_ROLL);
        stepDie(6);
        greenTakes(Surprise.LOSE_TURN, 6);
        assertEquals(TurnOutcome.MOVED, game.getOutcome());
        assertSame(red, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("JU-W03: a new game has no lost turn waiting")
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
    @DisplayName("JU-W04: with two players the opponent plays twice in a row")
    void testLostTurnIsSkipped() {
        stepDie(3, 1);
        greenTakes(Surprise.LOSE_TURN, 3);
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer());
        assertTrue(game.canRoll(red));
    }

    @Test
    @DisplayName("JU-W05: after the lost turn the player plays as usual")
    void testPlayerReturnsAfterPenalty() {
        stepDie(3, 1, 1);
        greenTakes(Surprise.LOSE_TURN, 3);
        rollWithoutMove();
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer());
        assertFalse(game.losesNextTurn(green));
    }

    @Test
    @DisplayName("JU-W06: with three players the order stays the same after a skip")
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
    @DisplayName("JU-W07: two players who both lose a turn are each skipped once")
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
    @DisplayName("JU-W08: listeners hear who was skipped")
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
    @DisplayName("JU-W09: the same player has to roll at once")
    void testUltraBoostGivesImmediateRoll() {
        stepDie(3);
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        assertEquals(TurnOutcome.ULTRA_BOOST_ROLL, game.getOutcome());
        assertTrue(game.canRoll(green));
    }

    @Test
    @DisplayName("JU-W10: on Medium that roll uses the UltraBoost die, not the Boost die")
    void testSpecialRollUsesUltraBoostOnMedium() {
        stepDie(3, 2);
        game.setUltraBoostDie(fixed(6, 5));
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        assertEquals("UltraBoost", game.getNextDice().multiplierName());
        assertEquals(new DiceRoll(2, 5), game.roll(green));
    }

    @Test
    @DisplayName("JU-W11: any of the player's pieces can be moved, not only the one that landed")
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
    @DisplayName("JU-W12: another player can't take the roll")
    void testOtherPlayerCannotTakeSpecialRoll() {
        stepDie(3, 2);
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        assertThrows(IllegalStateException.class, () -> game.roll(red));
        assertTrue(game.canRoll(green));
    }

    @Test
    @DisplayName("JU-W13: a new game starts with the level's dice")
    void testRestartClearsSpecialRoll() {
        stepDie(3);
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        game.start();
        assertSame(game.getDice(), game.getNextDice());
    }

    // ---- the UltraBoost roll and the 6s (FR-11, FR-37)

    /** Only green's piece 1 is left to play, so no 6 can bring another piece out. */
    private void onlyPieceOneLeft() {
        for (int n = 2; n <= Player.PIECES; n++) {
            green.getPiece(n).reachHome();
        }
    }

    /** Green rolls and makes the only legal move. */
    private void greenRollsAndMoves() {
        game.roll(green);
        assertEquals(1, game.getLegalMoves().size(), "test setup: one move");
        game.move(green, game.getLegalMoves().get(0));
    }

    @Test
    @DisplayName("JU-W14: a 6 in the surprise's roll gives another roll")
    void testSpecialSixGivesAnotherRoll() {
        onlyPieceOneLeft();
        stepDie(3, 6);
        game.setUltraBoostDie(fixed(6, 2));
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        greenRollsAndMoves();
        assertEquals(TurnOutcome.ROLL_AGAIN, game.getOutcome());
        assertTrue(game.canRoll(green));
    }

    @Test
    @DisplayName("JU-W15: a 6 in the surprise's roll can bring a piece out")
    void testSpecialSixCanBringPieceOut() {
        stepDie(3, 6);
        game.setUltraBoostDie(fixed(6, 1));
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        game.roll(green);
        assertTrue(game.getLegalMoves().contains(Move.leaveCastle(green.getPiece(2))));
    }

    @Test
    @DisplayName("JU-W16: without a 6 and without a move the turn passes")
    void testSpecialRollWithoutMovePassesTurn() {
        stepDie(3, 4);
        game.setUltraBoostDie(fixed(6, 1));
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        game.roll(green);
        assertEquals(TurnOutcome.NO_MOVE, game.getOutcome());
        assertSame(red, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("JU-W17: the level's dice are back for the next roll")
    void testNormalDiceReturnAfterSpecialRoll() {
        onlyPieceOneLeft();
        stepDie(3, 6, 4);
        game.setUltraBoostDie(fixed(6, 1));
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        game.roll(green);
        assertEquals("Boost", game.getNextDice().multiplierName());
        assertEquals(new DiceRoll(4, 2), game.roll(green));
    }

    @Test
    @DisplayName("JU-W18: 6, special 6, 6 isn't a third 6")
    void testSpecialSixIsNotCounted() {
        onlyPieceOneLeft();
        stepDie(6, 6, 6);
        game.setUltraBoostDie(fixed(6, 1));
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 6);
        game.roll(green);
        game.roll(green);
        assertEquals(TurnOutcome.MUST_MOVE, game.getOutcome());
    }

    @Test
    @DisplayName("JU-W19: 6, special 6, 6, 6 is a third 6")
    void testSpecialSixDoesNotResetCount() {
        onlyPieceOneLeft();
        stepDie(6, 6, 6, 6);
        game.setUltraBoostDie(fixed(6, 1));
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 6);
        game.roll(green);
        greenRollsAndMoves();
        game.roll(green);
        assertEquals(TurnOutcome.THIRD_SIX, game.getOutcome());
    }

    @Test
    @DisplayName("JU-W20: 6, 3, special 6, 6, 6 isn't a third 6: the 3 ended the row")
    void testNormalRollEndsTheRow() {
        onlyPieceOneLeft();
        stepDie(6, 3, 6, 6, 6);
        game.setUltraBoostDie(fixed(6, 1));
        put(green, 1, HERE - 9);
        greenRollsAndMoves();
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        game.roll(green);
        greenRollsAndMoves();
        game.roll(green);
        assertEquals(TurnOutcome.MUST_MOVE, game.getOutcome());
    }

    @Test
    @DisplayName("JU-W21: the surprise's roll can lead to a lost turn")
    void testSpecialRollCanLeadToLostTurn() {
        stepDie(3, 4);
        game.setUltraBoostDie(fixed(6, 2));
        put(green, 2, HERE - 4);
        greenTakes(Surprise.ULTRA_BOOST_ROLL, 3);
        game.useSurprises(() -> Surprise.LOSE_TURN);
        game.roll(green);
        game.move(green, new Move(green.getPiece(2), HERE - 4, HERE));
        game.takeSurprise(green);
        assertSame(red, game.getCurrentPlayer());
        assertTrue(game.losesNextTurn(green));
    }

    @Test
    @DisplayName("JU-W22: when both of two players lose a turn, the next in order plays")
    void testTwoPlayersBothPenalised() {
        stepDie(3, 2);
        greenTakes(Surprise.LOSE_TURN, 3);
        putBeforeSurprise(red, 2);
        game.roll(red);
        game.move(red, game.getLegalMoves().get(0));
        game.takeSurprise(red);
        assertSame(green, game.getCurrentPlayer());
        assertFalse(game.losesNextTurn(green));
        assertFalse(game.losesNextTurn(red));
    }
}
