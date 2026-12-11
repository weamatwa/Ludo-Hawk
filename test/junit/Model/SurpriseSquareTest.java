package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * T3.1: landing on a surprise square draws a surprise and waits for the player to take it (FR-25, FR-33). What each
 * surprise does to the game is tested with its own task.
 * <p>
 * The board is an Easy one with a single special square, a surprise on green's step 10. Green's piece stands on step
 * 7 and every roll is a 3, so one move lands on it.
 */
class SurpriseSquareTest {

    private static final int SURPRISE_STEP = 10;

    private Game game;
    private Player green;
    private Player other;
    private Piece piece;
    private int draws;

    @BeforeEach
    void setUp() {
        green = new Player("Green", PlayerColor.GREEN);
        other = new Player("Other", PlayerColor.RED);
        game = new Game(Difficulty.EASY, List.of(green, other), Clock.systemUTC(), new Random(1));
        game.start();
        for (Square s : game.getBoard().getTrack()) {
            if (s.getType() == SquareType.PROTECTED) {
                s.mark(SquareType.NORMAL, null);
            }
        }
        game.getBoard().squareAt(PlayerColor.GREEN, SURPRISE_STEP).mark(SquareType.SURPRISE, null);
        game.setDice(new StepOnlyDice(fixed(6, 3)));
        piece = green.getPiece(1);
        piece.enterBoard();
        piece.moveTo(SURPRISE_STEP - 3);
        draws = 0;
        surpriseIs(Surprise.BACK_THREE);
    }

    private void surpriseIs(Surprise surprise) {
        game.useSurprises(() -> {
            draws++;
            return surprise;
        });
    }

    private void rollAndMove() {
        game.roll(green);
        game.move(green, game.getLegalMoves().get(0));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Surprise.class)
    @DisplayName("landing gives the player the surprise that was drawn")
    void testLandingGivesDrawnSurprise(Surprise surprise) {
        surpriseIs(surprise);
        rollAndMove();
        assertSame(surprise, game.getPendingSurprise());
        assertSame(piece, game.getSurprisePiece());
    }

    @Test
    @DisplayName("the turn waits until the surprise is taken")
    void testTurnWaitsForSurprise() {
        rollAndMove();
        assertEquals(TurnPhase.SURPRISE, game.getPhase());
        assertEquals(TurnOutcome.SURPRISE, game.getOutcome());
        assertSame(green, game.getCurrentPlayer());
        assertFalse(game.canRoll(green));
    }

    @Test
    @DisplayName("one landing draws once")
    void testOneLandingDrawsOnce() {
        rollAndMove();
        assertEquals(1, draws);
    }

    @Test
    @DisplayName("a normal square draws nothing")
    void testNormalSquareDrawsNothing() {
        piece.moveTo(SURPRISE_STEP + 1);
        rollAndMove();
        assertEquals(0, draws);
        assertNull(game.getPendingSurprise());
    }

    @Test
    @DisplayName("passing over a surprise square draws nothing")
    void testPassingOverDrawsNothing() {
        piece.moveTo(SURPRISE_STEP - 1);
        rollAndMove();
        assertEquals(0, draws);
    }

    @Test
    @DisplayName("without a surprise source the turn passes as before")
    void testNoSourcePassesTurn() {
        game.useSurprises(null);
        rollAndMove();
        assertEquals(TurnOutcome.MOVED, game.getOutcome());
        assertSame(other, game.getCurrentPlayer());
    }

    @Test
    @DisplayName("listeners hear about the move first and then the surprise")
    void testSurpriseEventFollowsMove() {
        List<GameEvent> events = new ArrayList<>();
        game.addListener(events::add);
        rollAndMove();
        assertEquals(List.of(GameEvent.Type.DICE_ROLLED, GameEvent.Type.PIECE_MOVED, GameEvent.Type.SURPRISE_DRAWN),
                events.stream().map(GameEvent::type).toList());
        GameEvent drawn = events.get(2);
        assertSame(Surprise.BACK_THREE, drawn.surprise());
        assertSame(green, drawn.player());
        assertSame(piece, drawn.piece());
    }

    @Test
    @DisplayName("after a roll that isn't a 6, taking the surprise passes the turn")
    void testTakingSurprisePassesTurn() {
        rollAndMove();
        game.takeSurprise(green);
        assertNull(game.getPendingSurprise());
        assertNull(game.getSurprisePiece());
        assertSame(other, game.getCurrentPlayer());
        assertEquals(TurnPhase.ROLL, game.getPhase());
    }

    @Test
    @DisplayName("another player can't take the surprise")
    void testOtherPlayerCannotTakeSurprise() {
        rollAndMove();
        assertThrows(IllegalStateException.class, () -> game.takeSurprise(other));
        assertSame(Surprise.BACK_THREE, game.getPendingSurprise());
    }

    @Test
    @DisplayName("a surprise can't be taken when none is waiting")
    void testNoSurpriseToTake() {
        assertThrows(IllegalStateException.class, () -> game.takeSurprise(green));
    }

    @Test
    @DisplayName("a piece moved by an answer also activates the surprise square (FR-25)")
    void testAnswerCanLeadToSurprise() {
        game.getBoard().squareAt(PlayerColor.GREEN, SURPRISE_STEP - 1).markQuestion(Difficulty.EASY);
        game.useQuestions(List.of(new Question(1, "Q?", Difficulty.EASY, List.of("a", "b", "c", "d"), 0)));
        piece.moveTo(SURPRISE_STEP - 4);
        rollAndMove();
        game.answer(green, 0);
        assertEquals(SURPRISE_STEP, piece.getSteps());
        assertEquals(TurnPhase.SURPRISE, game.getPhase());
    }

    @Test
    @DisplayName("no piece can be sent back while a surprise is waiting")
    void testMoveBackwardRefusedWhileSurpriseWaits() {
        rollAndMove();
        assertThrows(IllegalStateException.class, () -> game.moveBackward(piece, 1));
        assertEquals(SURPRISE_STEP, piece.getSteps());
    }

    @Test
    @DisplayName("a new game has no waiting surprise")
    void testRestartClearsSurprise() {
        rollAndMove();
        game.start();
        assertNull(game.getPendingSurprise());
        assertNull(game.getSurprisePiece());
        assertEquals(TurnPhase.ROLL, game.getPhase());
    }
}
