package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AnswerResult;
import Model.Board;
import Model.BoostDice;
import Model.DiceRoll;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.SquareType;
import Model.Surprise;
import Model.TurnOutcome;
import Model.TurnPhase;
import View.BoardView;
import View.GamePanel;
import java.awt.geom.Ellipse2D;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.11, Samir: the game screen's controller with surprise squares (T3.7, T3.8, FR-33 to FR-37).
 * <p>
 * Fixture: a Medium game of Mor (green) and Noy (yellow), Mor to play. Mor's piece 1 stands 2 squares before a
 * surprise square, and the dice always roll 2 on the step die and 2 on the Boost die, so a roll is worth 2 steps and the
 * step die of a move-opponent surprise shows 2 (back 1 square). Each test fixes the surprise that comes up. The
 * surprise window is replaced by a prompt that records what it would show, and walks jump straight to their square
 * unless a test holds them.
 */
class GameControllerSurpriseTest {

    /** Records each surprise the window would show, and can run a check while it is "open". */
    private static class RecordingPrompt implements GameController.SurprisePrompt {
        final List<Surprise> shown = new ArrayList<>();
        final List<String> messages = new ArrayList<>();
        Runnable whileOpen = () -> { };

        @Override
        public void show(Player player, Surprise surprise, String message) {
            shown.add(surprise);
            messages.add(message);
            whileOpen.run();
        }
    }

    /** Answers every question with answer 0 and shows nothing. */
    private static class SilentQuestions implements GameController.QuestionPrompt {
        @Override
        public int ask(Player player, Question question) {
            return 0;
        }

        @Override
        public void showResult(Player player, AnswerResult result) {
        }

        @Override
        public void showNoQuestion(Player player, Difficulty level) {
        }
    }

    private Game game;
    private GamePanel view;
    private GameController controller;
    private RecordingPrompt prompt;
    private Player mor;
    private Player noy;
    private Piece piece;
    /** Mor's surprise square: piece 1 stands on {@code square - 2}. */
    private int square;
    /** The surprise every surprise square gives in this test. */
    private Surprise next;

    @BeforeEach
    void setUp() {
        mor = new Player("Mor", PlayerColor.GREEN);
        noy = new Player("Noy", PlayerColor.YELLOW);
        game = new Game(Difficulty.MEDIUM, List.of(mor, noy), Clock.systemUTC(), new Random(4));
        game.start();
        game.setDice(new BoostDice(always(6, 2), always(3, 2)));
        game.useSurprises(() -> next);
        square = surpriseSquare(game.getBoard());
        piece = mor.getPiece(1);
        piece.enterBoard();
        piece.moveTo(square - 2);
        view = new GamePanel();
        controller = new GameController(view, () -> { }, r -> { });
        controller.setStepDelay(0);
        controller.setQuestionPrompt(new SilentQuestions());
        prompt = new RecordingPrompt();
        controller.setSurprisePrompt(prompt);
        controller.start(game);
    }

    @AfterEach
    void tearDown() throws Exception {
        SwingUtilities.invokeAndWait(controller::stop);
    }

    @Test
    @DisplayName("JU-S01: landing on a surprise square shows its surprise exactly once")
    void testSurpriseIsShownOnce() {
        next = Surprise.BACK_TO_CASTLE;
        controller.roll();
        controller.pieceChosen(piece);
        assertEquals(List.of(Surprise.BACK_TO_CASTLE), prompt.shown);
    }

    @Test
    @DisplayName("JU-S02: the surprise waits until the piece has walked onto the square")
    void testSurpriseWaitsForPieceToArrive() throws Exception {
        next = Surprise.BACK_TO_CASTLE;
        controller.setStepDelay(40);
        controller.roll();
        onEdt(() -> controller.pieceChosen(piece));
        assertTrue(check(() -> view.getBoardView().isAnimating()), "the piece walks 2 squares");
        assertTrue(prompt.shown.isEmpty(), "nothing is shown while the piece walks");
        waitFor(() -> !prompt.shown.isEmpty());
        assertFalse(check(() -> view.getBoardView().isAnimating()), "shown after the walk ended");
        assertEquals(List.of(Surprise.BACK_TO_CASTLE), prompt.shown);
    }

    @Test
    @DisplayName("JU-S03: while the surprise window is open the Roll button is off, and rolling does nothing")
    void testRollIsDisabledWhileSurpriseIsOpen() {
        next = Surprise.BACK_THREE;
        boolean[] rollOn = {true};
        TurnPhase[] phase = new TurnPhase[1];
        prompt.whileOpen = () -> {
            rollOn[0] = view.isRollEnabled();
            controller.roll();
            phase[0] = game.getPhase();
        };
        controller.roll();
        controller.pieceChosen(piece);
        assertFalse(rollOn[0]);
        assertEquals(TurnPhase.ROLL, phase[0], "the surprise is already taken, and the extra roll call changed nothing");
        assertSame(noy, game.getCurrentPlayer(), "a roll of 2 passes the turn once, after the surprise");
    }

    @Test
    @DisplayName("JU-S04: back 3 squares walks the piece backwards on screen")
    void testBackThreeWalksBackwards() throws Exception {
        next = Surprise.BACK_THREE;
        prompt.whileOpen = () -> controller.setStepDelay(60_000); // hold the walk on its first square
        controller.roll();
        controller.pieceChosen(piece);
        assertEquals(square - 3, piece.getSteps());
        BoardView board = view.getBoardView();
        boolean onFirstStepBack = check(() -> {
            board.setSize(760, 760);
            Ellipse2D shape = board.pieceShapes().get(piece);
            return board.isAnimating() && board.cellBounds(game.getBoard().cellAt(PlayerColor.GREEN, square - 1))
                    .contains(shape.getCenterX(), shape.getCenterY());
        });
        assertTrue(onFirstStepBack, "the walk starts one square behind the surprise square");
    }

    @Test
    @DisplayName("JU-S05: back to the castle shows the piece in its castle and in Mor's counters")
    void testCastleEventShowsPieceInCastle() {
        next = Surprise.BACK_TO_CASTLE;
        controller.roll();
        controller.pieceChosen(piece);
        assertTrue(piece.isInCastle());
        assertEquals("Castle 4 | Track 0 | Home lane 0 | Finished 0", view.getCountsText(mor));
        assertEquals("Mor's piece went back to the castle", view.getNews());
    }

    @Test
    @DisplayName("JU-S06: straight to the finish puts the piece home and updates Mor's counters and turn text")
    void testFinishEventShowsPieceHome() {
        next = Surprise.GO_TO_FINISH;
        controller.roll();
        controller.pieceChosen(piece);
        assertTrue(piece.isHome());
        assertEquals("Castle 3 | Track 0 | Home lane 0 | Finished 1", view.getCountsText(mor));
        assertEquals("Mor - Piece home, 1/4", view.getTurnText());
    }

    @Test
    @DisplayName("JU-S07: only opponent pieces that can go back are offered; castle and start pieces are not")
    void testOnlyMovableOpponentsAreOffered() {
        next = Surprise.MOVE_OPPONENT_BACK;
        Piece onTrack = placeNoy(1, 10);
        placeNoy(2, 0); // on its start square: it can't go back
        controller.roll();
        controller.pieceChosen(piece);
        assertEquals(Set.of(onTrack), view.getBoardView().getSelectable());
        assertFalse(view.isRollEnabled());
        assertEquals("Mor - Pick an opponent's piece to send back", view.getTurnText());
    }

    @Test
    @DisplayName("JU-S08: the opponent piece that was picked goes back half the step die, rounded up")
    void testChosenOpponentPieceMoves() {
        next = Surprise.MOVE_OPPONENT_BACK;
        Piece onTrack = placeNoy(1, 10);
        controller.roll();
        controller.pieceChosen(piece);
        controller.pieceChosen(onTrack);
        assertEquals(9, onTrack.getSteps(), "the step die shows 2: back 1 square");
        assertEquals("Noy's piece goes back 1 square (step die 2)", view.getNews());
        assertSame(noy, game.getCurrentPlayer());
        assertEquals(Set.of(), view.getBoardView().getSelectable());
    }

    @Test
    @DisplayName("JU-S09: with no opponent piece that can go back, the surprise says so and the game goes on")
    void testNoMovableOpponentCancelsEvent() {
        next = Surprise.MOVE_OPPONENT_BACK;
        controller.roll();
        controller.pieceChosen(piece);
        assertEquals(List.of("No opponent has a piece that can go back, so nothing happens."), prompt.messages);
        assertSame(noy, game.getCurrentPlayer());
        assertTrue(view.isRollEnabled());
        assertEquals("Noy - Roll the die", view.getTurnText());
    }

    @Test
    @DisplayName("JU-S10: lose a turn tells Mor, and when Mor's turn comes it says Mor is skipped")
    void testLostTurnShowsMessage() {
        next = Surprise.LOSE_TURN;
        controller.roll();
        controller.pieceChosen(piece);
        assertEquals(List.of("Mor misses their next turn."), prompt.messages);
        controller.roll(); // Noy rolls 2 with every piece in the castle: no move, and Mor's turn is skipped
        assertEquals("Mor misses this turn", view.getNews());
        controller.afterPause();
        assertEquals("Noy - Roll the die", view.getTurnText());
    }

    @Test
    @DisplayName("JU-S11: on Medium the UltraBoost roll shows the UltraBoost die, then the Boost die comes back")
    void testMediumShowsUltraBoostThenBoost() {
        next = Surprise.ULTRA_BOOST_ROLL;
        controller.roll();
        controller.pieceChosen(piece);
        assertEquals("ULTRABOOST", view.getMultiplierName());
        assertTrue(view.isRollEnabled());
        assertEquals("Mor - UltraBoost roll: roll the dice", view.getTurnText());
        next = Surprise.BACK_TO_CASTLE; // a surprise square reached by the UltraBoost roll ends the move
        controller.roll();
        assertTrue(view.getRollText().startsWith("Mor rolled 2 × ("), view.getRollText());
        if (game.getOutcome() == TurnOutcome.MUST_MOVE) {
            controller.pieceChosen(game.getLegalMoves().get(0).piece());
        }
        if (game.getCurrentPlayer() == noy && !view.isRollEnabled()) {
            controller.afterPause();
        }
        assertSame(noy, game.getCurrentPlayer());
        assertEquals("BOOST", view.getMultiplierName());
    }

    @Test
    @DisplayName("JU-S12: leaving the game while the piece walks never opens the surprise window")
    void testLeavingDuringWalkShowsNoSurprise() throws Exception {
        next = Surprise.BACK_TO_CASTLE;
        controller.setStepDelay(40);
        controller.roll();
        onEdt(() -> controller.pieceChosen(piece));
        SwingUtilities.invokeAndWait(controller::stop);
        Thread.sleep(400);
        SwingUtilities.invokeAndWait(() -> { });
        assertTrue(prompt.shown.isEmpty());
    }

    @Test
    @DisplayName("JU-S13: after a roll whose step die shows 6, the turn text still says the 6 was rolled")
    void testRollAgainTextAfterSix() {
        assertEquals("Rolled a 6, roll again", GameController.rollAgainText(new DiceRoll(6, 2), false));
    }

    @Test
    @DisplayName("JU-S14: a roll again owed for an earlier 6 doesn't claim the UltraBoost roll was a 6")
    void testRollAgainTextNamesEarlierSix() {
        assertEquals("Roll again for the earlier 6", GameController.rollAgainText(new DiceRoll(2, 4), false));
    }

    @Test
    @DisplayName("JU-S15: a piece home with a roll again owed for an earlier 6 says so")
    void testPieceHomeTextNamesEarlierSix() {
        assertEquals("Piece home, roll again for the earlier 6", GameController.rollAgainText(new DiceRoll(3, 5), true));
    }

    // ---- helpers ----

    /**
     * A surprise square on green's way with normal squares on the 3 steps before it, so a roll of 2 from 2 squares
     * before it, and a walk back of 3 from it, settle on plain squares.
     */
    private static int surpriseSquare(Board board) {
        for (int step = 5; step < board.stepsToArrow(PlayerColor.GREEN); step++) {
            if (board.squareAt(PlayerColor.GREEN, step).getType() != SquareType.SURPRISE) {
                continue;
            }
            boolean plain = true;
            for (int back = 1; back <= 3; back++) {
                plain &= board.squareAt(PlayerColor.GREEN, step - back).getType() == SquareType.NORMAL;
            }
            if (plain) {
                return step;
            }
        }
        throw new AssertionError("test setup: the seeded board has a surprise square with plain squares before it");
    }

    /** Puts Noy's piece on step {@code steps} of yellow's way, checking it is away from Mor's walk. */
    private Piece placeNoy(int number, int steps) {
        Piece p = noy.getPiece(number);
        p.enterBoard();
        p.moveTo(steps);
        Board b = game.getBoard();
        for (int s = square - 3; s <= square; s++) {
            assertFalse(b.cellAt(PlayerColor.YELLOW, steps).equals(b.cellAt(PlayerColor.GREEN, s)),
                    "test setup: Noy's piece is off Mor's way");
        }
        return p;
    }

    private static Die always(int faces, int value) {
        return new Die() {
            @Override
            public int roll() {
                return value;
            }

            @Override
            public int faces() {
                return faces;
            }
        };
    }

    private static void onEdt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    private static boolean check(BooleanSupplier check) throws Exception {
        boolean[] result = new boolean[1];
        SwingUtilities.invokeAndWait(() -> result[0] = check.getAsBoolean());
        return result[0];
    }

    private static void waitFor(BooleanSupplier done) throws Exception {
        long end = System.currentTimeMillis() + 5_000;
        while (!check(done)) {
            if (System.currentTimeMillis() > end) {
                throw new AssertionError("timed out");
            }
            Thread.sleep(20);
        }
    }
}
