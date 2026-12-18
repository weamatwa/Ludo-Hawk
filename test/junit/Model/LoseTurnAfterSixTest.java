package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * D5: "lose a turn" reached with a 6. The game follows the staff's answers 57 and 95 and FR-36 (18.12.2026): the
 * extra roll for the 6 is cancelled and the turn passes; the next regular turn is not lost as well (D5-01, D5-10 to
 * D5-15). The team's earlier reading (17.12.2026), where the extra roll stays and the next regular turn is skipped
 * once, is still in the code as {@link Game.LoseTurnAfterSix#KEEP_EXTRA_ROLL}; D5-02 to D5-09 set it on their game
 * and test it.
 * <p>
 * Same setup as {@link GameTest}: a Medium game on a small board whose only special square is a surprise on green's
 * step 20; the Boost die always shows 2, so a roll walks what the step die shows.
 */
class LoseTurnAfterSixTest {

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
        g.useSurprises(() -> Surprise.LOSE_TURN);
        g.setLoseTurnAfterSix(Game.LoseTurnAfterSix.KEEP_EXTRA_ROLL);
        return g;
    }

    /** A game with the game's own D5 rule, the staff's reading (used by D5-10 to D5-15). */
    private Game newStaffGame(Player... players) {
        Game g = newGame(players);
        g.setLoseTurnAfterSix(Game.LOSE_TURN_AFTER_SIX);
        return g;
    }

    private void stepDie(int... rolls) {
        int[] boosts = new int[rolls.length];
        Arrays.fill(boosts, 2);
        game.setDice(new BoostDice(fixed(6, rolls), fixed(3, boosts)));
    }

    private static void put(Player player, int number, int steps) {
        player.getPiece(number).enterBoard();
        player.getPiece(number).moveTo(steps);
    }

    private void moveGreen(int piece) {
        game.move(green, game.getLegalMoves().stream().filter(m -> m.piece() == green.getPiece(piece)).findFirst()
                .orElseThrow());
    }

    /** Green rolls a 6 with piece 1 six squares before the surprise square, lands on it and loses a turn. */
    private void greenLosesTurnAfterSix() {
        put(green, 1, HERE - 6);
        game.roll(green);
        moveGreen(1);
        assertEquals(TurnOutcome.SURPRISE, game.getOutcome(), "test setup: green is on the surprise square");
        game.takeSurprise(green);
    }

    private void rollWithoutMove() {
        Player player = game.getCurrentPlayer();
        game.roll(player);
        assertEquals(TurnOutcome.NO_MOVE, game.getOutcome(), "test setup: " + player + " can't move");
    }

    @Test
    @DisplayName("D5-01: the staff's reading (answers 57 and 95) is the game's default")
    void staffReadingIsTheDefault() {
        assertSame(Game.LoseTurnAfterSix.CANCEL_EXTRA_ROLL, Game.LOSE_TURN_AFTER_SIX);
    }

    @Test
    @DisplayName("D5-02 (team reading): after a 6 the extra roll stays and the next turn is marked as lost")
    void extraRollKept() {
        stepDie(6, 1);
        greenLosesTurnAfterSix();
        assertEquals(TurnOutcome.ROLL_AGAIN, game.getOutcome());
        assertSame(green, game.getCurrentPlayer());
        assertTrue(game.canRoll(green));
        assertTrue(game.losesNextTurn(green));
    }

    @Test
    @DisplayName("D5-03 (team reading): two players: after the extra roll red plays twice, then green again")
    void twoPlayersOrder() {
        stepDie(6, 5, 1, 1, 1);
        greenLosesTurnAfterSix();
        // the extra roll: a 5 walks piece 1 from 20 to 25, a normal square
        game.roll(green);
        moveGreen(1);
        assertEquals(TurnOutcome.MOVED, game.getOutcome());
        assertSame(red, game.getCurrentPlayer());
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer(), "green's next regular turn is skipped");
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer(), "only one turn is lost");
        assertFalse(game.losesNextTurn(green));
    }

    @Test
    @DisplayName("D5-04 (team reading): three players: the order is red, blue, red, then green")
    void threePlayersOrder() {
        game = newGame(green, red, blue);
        stepDie(6, 5, 1, 1, 1, 1);
        greenLosesTurnAfterSix();
        game.roll(green);
        moveGreen(1);
        assertSame(red, game.getCurrentPlayer());
        rollWithoutMove();
        assertSame(blue, game.getCurrentPlayer());
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer(), "green is skipped once");
        rollWithoutMove();
        assertSame(blue, game.getCurrentPlayer());
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("D5-05 (team reading): two more 6s after the penalty: the third 6 ends the turn, and the penalty still holds once")
    void consecutiveSixes() {
        stepDie(6, 6, 6, 1, 1);
        greenLosesTurnAfterSix();
        game.roll(green); // second 6 in a row
        moveGreen(1); // 20 -> 26, a normal square
        assertEquals(TurnOutcome.ROLL_AGAIN, game.getOutcome());
        game.roll(green); // third 6 in a row
        assertEquals(TurnOutcome.THIRD_SIX, game.getOutcome());
        assertSame(red, game.getCurrentPlayer());
        assertTrue(game.losesNextTurn(green));
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer(), "green's next turn is skipped");
        assertFalse(game.losesNextTurn(green));
    }

    @Test
    @DisplayName("D5-06 (team reading): the extra roll gives no move: the turn passes and the penalty is still waiting")
    void extraRollWithoutMove() {
        stepDie(6, 2);
        greenLosesTurnAfterSix();
        // every green piece one square before the finish: a 2 overshoots, so no move is possible (FR-23)
        int finish = game.getBoard().stepsToFinish(PlayerColor.GREEN);
        green.getPiece(1).moveTo(finish - 1);
        for (int i = 2; i <= 4; i++) {
            put(green, i, finish - 1);
        }
        game.roll(green);
        assertEquals(TurnOutcome.NO_MOVE, game.getOutcome());
        assertSame(red, game.getCurrentPlayer());
        assertTrue(game.losesNextTurn(green));
    }

    @Test
    @DisplayName("D5-07 (team reading): a player who has finished is skipped as before, and the lost turn is still used once")
    void finishedPlayerSkipped() {
        game = newGame(green, red, blue);
        for (Piece piece : blue.getPieces()) {
            piece.enterBoard();
            piece.moveTo(game.getBoard().stepsToFinish(PlayerColor.BLUE));
            piece.reachHome();
        }
        blue.setPlace(1);
        stepDie(6, 5, 1, 1, 1);
        greenLosesTurnAfterSix();
        game.roll(green);
        moveGreen(1);
        assertSame(red, game.getCurrentPlayer());
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer(), "blue has finished and green loses this turn");
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("D5-08 (team reading): the game still ends normally while green's lost turn is waiting")
    void gameEndsWithPenaltyWaiting() {
        int finish = game.getBoard().stepsToFinish(PlayerColor.RED);
        put(red, 1, finish - 5);
        for (int i = 2; i <= 4; i++) {
            put(red, i, finish);
            red.getPiece(i).reachHome();
        }
        stepDie(6, 5, 5);
        greenLosesTurnAfterSix();
        game.roll(green);
        moveGreen(1);
        assertSame(red, game.getCurrentPlayer());
        game.roll(red);
        game.move(red, game.getLegalMoves().stream().filter(m -> m.piece() == red.getPiece(1)).findFirst()
                .orElseThrow());
        assertTrue(game.isOver());
        assertEquals(List.of(red, green), game.getStandings());
    }

    @Test
    @DisplayName("D5-09 (T3.11, Samir; team reading): the extra roll lands on an UltraBoost roll: green rolls it, then loses one turn")
    void penaltyThenUltraBoost() {
        game.getBoard().squareAt(PlayerColor.GREEN, HERE + 5).mark(SquareType.SURPRISE, null);
        Iterator<Surprise> draws = List.of(Surprise.LOSE_TURN, Surprise.ULTRA_BOOST_ROLL).iterator();
        game.useSurprises(draws::next);
        game.setUltraBoostDie(fixed(6, 2));
        stepDie(6, 5, 1, 1, 1);
        greenLosesTurnAfterSix();
        game.roll(green); // the extra roll for the 6: 20 -> 25, the second surprise square
        moveGreen(1);
        assertEquals(TurnOutcome.SURPRISE, game.getOutcome(), "test setup: green is on the second surprise square");
        game.takeSurprise(green);
        assertEquals(TurnOutcome.ULTRA_BOOST_ROLL, game.getOutcome());
        assertSame(green, game.getCurrentPlayer(), "the UltraBoost roll is green's, penalty or not");
        game.roll(green); // 1 x (2 - 1) = 1 square
        moveGreen(1);
        assertEquals(26, green.getPiece(1).getSteps());
        assertSame(red, game.getCurrentPlayer());
        assertTrue(game.losesNextTurn(green), "the lost turn is still waiting");
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer(), "green's next regular turn is skipped");
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer(), "and only that one");
    }

    // ---- the game's rule: the staff's answers 57 and 95

    @Test
    @DisplayName("D5-10: after a 6 the extra roll is cancelled and the turn passes at once")
    void staffExtraRollCancelled() {
        game = newStaffGame(green, red);
        stepDie(6, 1);
        greenLosesTurnAfterSix();
        assertEquals(TurnOutcome.MOVED, game.getOutcome());
        assertSame(red, game.getCurrentPlayer());
        assertFalse(game.canRoll(green));
    }

    @Test
    @DisplayName("D5-11: after a 6 only the extra roll is lost: green's next regular turn is played")
    void staffNextTurnNotLost() {
        game = newStaffGame(green, red);
        stepDie(6, 1, 1);
        greenLosesTurnAfterSix();
        assertFalse(game.losesNextTurn(green), "the cancelled extra roll is the lost turn");
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer(), "green plays the next regular turn");
    }

    @Test
    @DisplayName("D5-12: three players: after a 6 the order is red, blue, then green")
    void staffThreePlayersOrder() {
        game = newStaffGame(green, red, blue);
        stepDie(6, 1, 1, 1);
        greenLosesTurnAfterSix();
        assertSame(red, game.getCurrentPlayer());
        rollWithoutMove();
        assertSame(blue, game.getCurrentPlayer());
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("D5-13: without a 6 the next regular turn is lost once (red plays twice)")
    void staffNoSixLosesNextTurn() {
        game = newStaffGame(green, red);
        stepDie(5, 1, 1, 1);
        put(green, 1, HERE - 5);
        game.roll(green);
        moveGreen(1);
        assertEquals(TurnOutcome.SURPRISE, game.getOutcome(), "test setup: green is on the surprise square");
        game.takeSurprise(green);
        assertSame(red, game.getCurrentPlayer());
        assertTrue(game.losesNextTurn(green));
        rollWithoutMove();
        assertSame(red, game.getCurrentPlayer(), "green's next turn is skipped");
        assertFalse(game.losesNextTurn(green));
        rollWithoutMove();
        assertSame(green, game.getCurrentPlayer(), "only one turn is lost");
    }

    @Test
    @DisplayName("D5-14: a second 6 in a row onto the surprise: the run of 6s ends and the turn passes")
    void staffSecondSixInARow() {
        game = newStaffGame(green, red);
        stepDie(6, 6, 1);
        put(green, 2, 0);
        put(green, 1, HERE - 6);
        game.roll(green); // first 6: piece 2 moves to a normal square
        game.move(green, game.getLegalMoves().stream().filter(m -> m.piece() == green.getPiece(2)).findFirst()
                .orElseThrow());
        assertEquals(TurnOutcome.ROLL_AGAIN, game.getOutcome(), "test setup: green rolls again for the first 6");
        game.roll(green); // second 6: piece 1 onto the surprise square
        moveGreen(1);
        assertEquals(TurnOutcome.SURPRISE, game.getOutcome(), "test setup: green is on the surprise square");
        game.takeSurprise(green);
        assertEquals(TurnOutcome.MOVED, game.getOutcome());
        assertSame(red, game.getCurrentPlayer());
        assertFalse(game.losesNextTurn(green));
    }

    @Test
    @DisplayName("D5-15: a new game after the penalty starts with no roll again and no lost turn")
    void staffRestartClears() {
        game = newStaffGame(green, red);
        stepDie(6, 1);
        greenLosesTurnAfterSix();
        game.start();
        assertFalse(game.losesNextTurn(green));
        assertSame(green, game.getCurrentPlayer());
    }
}
