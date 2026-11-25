package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T2.3: the turn rules with the Medium and Hard dice (FR-09 to FR-13).
 * The Medium and Hard boards come with T2.2, so these games run on the Easy board; only the dice matter here.
 */
@DisplayName("Turns with the Boost and UltraBoost dice (FR-09 to FR-13)")
class DiceInGameTest {

    private final Player mor = new Player("Mor", PlayerColor.GREEN);
    private final Player noy = new Player("Noy", PlayerColor.YELLOW);

    private Game game(Difficulty level, DiceStrategy dice) {
        Game g = new Game(level, List.of(mor, noy), Clock.systemUTC(), new Random(1));
        g.start(BoardFactory.create(Difficulty.EASY, new Random(1)));
        g.setDice(dice);
        return g;
    }

    private static DiceStrategy boost(int[] steps, int[] boosts) {
        return new BoostDice(fixed(6, steps), fixed(3, boosts));
    }

    /** Puts Mor's first piece on the track and, if asked, sends the other three home so only that piece can move. */
    private void onePieceOut(int steps, boolean othersHome) {
        mor.getPiece(1).enterBoard();
        mor.getPiece(1).moveTo(steps);
        if (othersHome) {
            for (int n = 2; n <= Player.PIECES; n++) {
                mor.getPiece(n).reachHome();
            }
        }
    }

    @Test
    @DisplayName("each level's game rolls with its own dice rule")
    void gameUsesTheLevelsRule() {
        assertInstanceOf(StepOnlyDice.class, new Game(Difficulty.EASY, List.of(mor, noy)).getDice());
        assertInstanceOf(BoostDice.class, new Game(Difficulty.MEDIUM, List.of(mor, noy)).getDice());
        assertInstanceOf(UltraBoostDice.class, new Game(Difficulty.HARD, List.of(mor, noy)).getDice());
    }

    @Test
    @DisplayName("fixing the step die on Medium keeps the Boost die")
    void setStepDieKeepsTheLevel() {
        Game g = new Game(Difficulty.MEDIUM, List.of(mor, noy));
        g.setStepDie(fixed(6, 2));
        assertInstanceOf(BoostDice.class, g.getDice());
    }

    @Test
    @DisplayName("Medium: a piece walks the step die times (Boost - 1)")
    void walkUsesTheMultipliedSteps() {
        Game g = game(Difficulty.MEDIUM, boost(new int[] {4}, new int[] {3}));
        onePieceOut(5, true);
        g.roll(mor);
        assertEquals(TurnOutcome.MUST_MOVE, g.getOutcome());
        Move move = g.getLegalMoves().get(0);
        assertEquals(13, move.to(), "5 + 4 x (3 - 1)");
        g.move(mor, move);
        assertEquals(13, mor.getPiece(1).getSteps());
        assertSame(noy, g.getCurrentPlayer(), "no 6, so the turn passes after the move");
    }

    @Test
    @DisplayName("Hard: a piece walks the step die times (UltraBoost - 1)")
    void hardUsesUltraBoost() {
        Game g = game(Difficulty.HARD, new UltraBoostDice(fixed(6, 5), fixed(6, 6)));
        onePieceOut(0, true);
        g.roll(mor);
        assertEquals(25, g.getLegalMoves().get(0).to(), "0 + 5 x (6 - 1)");
    }

    @Test
    @DisplayName("a 6 on the step die brings a piece out even when the multiplier is 1 (FR-10)")
    void sixLeavesTheCastleWithAnyMultiplier() {
        Game g = game(Difficulty.MEDIUM, boost(new int[] {6}, new int[] {1}));
        g.roll(mor);
        assertEquals(TurnOutcome.MUST_MOVE, g.getOutcome());
        assertEquals(4, g.getLegalMoves().size());
        assertTrue(g.getLegalMoves().stream().allMatch(Move::leavesCastle));
    }

    @Test
    @DisplayName("on a 6 the player may bring a piece out or walk the multiplied result (FR-10)")
    void sixOffersBothChoices() {
        Game g = game(Difficulty.MEDIUM, boost(new int[] {6}, new int[] {3}));
        onePieceOut(5, false);
        g.roll(mor);
        long castle = g.getLegalMoves().stream().filter(Move::leavesCastle).count();
        Move walk = g.getLegalMoves().stream().filter(m -> !m.leavesCastle()).findFirst().orElseThrow();
        assertEquals(3, castle, "the three pieces still in the castle can come out");
        assertEquals(17, walk.to(), "or the piece on the track walks 6 x (3 - 1) = 12");
    }

    @Test
    @DisplayName("a multiplier of 1 without a 6 means no move, and the turn passes (FR-13, answer 81)")
    void zeroStepsPassesTheTurn() {
        Game g = game(Difficulty.MEDIUM, boost(new int[] {3}, new int[] {1}));
        onePieceOut(5, true);
        g.roll(mor);
        assertEquals(TurnOutcome.NO_MOVE, g.getOutcome());
        assertEquals(5, mor.getPiece(1).getSteps(), "the piece didn't move");
        assertSame(noy, g.getCurrentPlayer());
    }

    @Test
    @DisplayName("a 6 with a multiplier of 1 and nothing to move still gives another roll (answers 38, 97)")
    void sixWithZeroStepsRollsAgain() {
        Game g = game(Difficulty.MEDIUM, boost(new int[] {6}, new int[] {1}));
        onePieceOut(5, true);
        g.roll(mor);
        assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome());
        assertSame(mor, g.getCurrentPlayer());
        assertTrue(g.canRoll(mor));
    }

    @Test
    @DisplayName("the third 6 in a row on the step die ends the turn, whatever the Boost die shows (FR-11, answer 45)")
    void thirdSixCountsTheStepDieOnly() {
        Game g = game(Difficulty.MEDIUM, boost(new int[] {6, 6, 6}, new int[] {2, 3, 2}));
        onePieceOut(0, false);
        for (int i = 0; i < 2; i++) {
            g.roll(mor);
            g.move(mor, g.getLegalMoves().get(0));
            assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome());
        }
        g.roll(mor);
        assertEquals(TurnOutcome.THIRD_SIX, g.getOutcome());
        assertSame(noy, g.getCurrentPlayer());
    }

    @Test
    @DisplayName("a multiplied roll past the finish is no move for that piece (FR-23)")
    void multipliedRollCanOvershoot() {
        Game g = game(Difficulty.MEDIUM, boost(new int[] {6}, new int[] {3}));
        onePieceOut(50, false);
        g.roll(mor);
        assertTrue(g.getLegalMoves().stream().allMatch(Move::leavesCastle),
                "50 + 12 is past the finish at 57, so only castle pieces can move");
    }
}
