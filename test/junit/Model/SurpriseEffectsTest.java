package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * T3.3: what the four piece surprises do (FR-25, FR-26, FR-33 to FR-35).
 * <p>
 * The board is an Easy one with a single special square, a surprise on green's step 20. Green's piece 1 walks onto it
 * from step 17 with a roll of 3. Pieces of other colors are placed by green's steps, so it is easy to see where they
 * stand next to green's piece.
 */
class SurpriseEffectsTest {

    private static final int HERE = 20;

    private Game game;
    private Player green;
    private Player red;
    private Player blue;
    private Piece piece;
    private List<GameEvent> events;

    @BeforeEach
    void setUp() {
        green = new Player("Green", PlayerColor.GREEN);
        red = new Player("Red", PlayerColor.RED);
        blue = new Player("Blue", PlayerColor.BLUE);
        game = new Game(Difficulty.EASY, List.of(green, red, blue), Clock.systemUTC(), new Random(1));
        game.start();
        for (Square s : game.getBoard().getTrack()) {
            if (s.getType() == SquareType.PROTECTED) {
                s.mark(SquareType.NORMAL, null);
            }
        }
        markSurprise(HERE);
        game.setDice(new StepOnlyDice(fixed(6, 3)));
        piece = put(green, 1, HERE - 3);
        events = new ArrayList<>();
        game.addListener(events::add);
    }

    private void markSurprise(int greenStep) {
        Square s = game.getBoard().squareAt(PlayerColor.GREEN, greenStep);
        assertTrue(s.isNormal(), "test setup: green's step " + greenStep + " is " + s);
        s.mark(SquareType.SURPRISE, null);
    }

    private Piece put(Player player, int number, int steps) {
        Piece p = player.getPiece(number);
        p.enterBoard();
        p.moveTo(steps);
        return p;
    }

    /** Puts another player's piece on the square that is green's step {@code greenStep}. */
    private Piece putAtGreenStep(Player player, int number, int greenStep) {
        Square square = game.getBoard().squareAt(PlayerColor.GREEN, greenStep);
        for (int s = 0; game.getBoard().squareAt(player.getColor(), s) != null; s++) {
            if (game.getBoard().squareAt(player.getColor(), s) == square) {
                return put(player, number, s);
            }
        }
        throw new AssertionError(player + " never walks over green's step " + greenStep);
    }

    /** Green rolls, moves piece 1 and lands on the surprise square; the given surprises are drawn in order. */
    private void land(Surprise... drawn) {
        Deque<Surprise> left = new ArrayDeque<>(List.of(drawn));
        game.useSurprises(left::remove);
        game.roll(green);
        game.move(green, game.getLegalMoves().stream().filter(m -> m.piece() == piece).findFirst().orElseThrow());
        assertEquals(TurnPhase.SURPRISE, game.getPhase(), "test setup: green landed on the surprise");
        events.clear();
    }

    private List<GameEvent.Type> eventTypes() {
        return events.stream().map(GameEvent::type).toList();
    }

    @Nested
    @DisplayName("straight to the finish (FR-34)")
    class Finish {

        @Test
        @DisplayName("the piece is home and the turn passes")
        void testPieceGoesHome() {
            land(Surprise.GO_TO_FINISH);
            game.takeSurprise(green);
            assertTrue(piece.isHome());
            assertSame(red, game.getCurrentPlayer());
        }

        @Test
        @DisplayName("a double block on the way doesn't stop it")
        void testDoubleBlockDoesNotStopIt() {
            putAtGreenStep(red, 1, HERE + 2);
            putAtGreenStep(red, 2, HERE + 2);
            land(Surprise.GO_TO_FINISH);
            game.takeSurprise(green);
            assertTrue(piece.isHome());
        }

        @Test
        @DisplayName("a fourth piece home gives the player first place")
        void testFourthPieceGivesPlace() {
            for (int n = 2; n <= 4; n++) {
                put(green, n, game.getBoard().stepsToFinish(PlayerColor.GREEN)).reachHome();
            }
            land(Surprise.GO_TO_FINISH);
            game.takeSurprise(green);
            assertEquals(TurnOutcome.PLAYER_FINISHED, game.getOutcome());
            assertEquals(1, green.getPlace());
        }

        @Test
        @DisplayName("listeners hear the move, the piece home and the next turn")
        void testEvents() {
            land(Surprise.GO_TO_FINISH);
            game.takeSurprise(green);
            assertEquals(List.of(GameEvent.Type.PIECE_MOVED, GameEvent.Type.PIECE_HOME, GameEvent.Type.TURN_CHANGED),
                    eventTypes());
            assertEquals(GameEvent.MoveCause.STRAIGHT_TO_FINISH, events.get(0).cause());
        }
    }

    @Nested
    @DisplayName("back to the castle (FR-33)")
    class Castle {

        @Test
        @DisplayName("the piece is in its castle and the turn passes")
        void testPieceGoesToCastle() {
            land(Surprise.BACK_TO_CASTLE);
            game.takeSurprise(green);
            assertTrue(piece.isInCastle());
            assertSame(red, game.getCurrentPlayer());
        }

        @Test
        @DisplayName("listeners hear it isn't a capture")
        void testIsNotACapture() {
            land(Surprise.BACK_TO_CASTLE);
            game.takeSurprise(green);
            assertEquals(List.of(GameEvent.Type.BACK_IN_CASTLE, GameEvent.Type.TURN_CHANGED), eventTypes());
            assertSame(piece, events.get(0).piece());
            assertNull(game.getLastCaptured());
        }
    }

    @Nested
    @DisplayName("back 3 squares (FR-25, FR-26, FR-33)")
    class BackThree {

        @Test
        @DisplayName("the piece goes back 3 squares and the turn passes")
        void testGoesBackThree() {
            land(Surprise.BACK_THREE);
            game.takeSurprise(green);
            assertEquals(HERE - 3, piece.getSteps());
            assertSame(red, game.getCurrentPlayer());
        }

        @Test
        @DisplayName("with 2 squares left it stops on its start square")
        void testStopsOnStartSquare() {
            markSurprise(2);
            game.setDice(new StepOnlyDice(fixed(6, 1)));
            piece.moveTo(1);
            land(Surprise.BACK_THREE);
            game.takeSurprise(green);
            assertTrue(piece.isOnBoard());
            assertEquals(0, piece.getSteps());
        }

        @Test
        @DisplayName("it stops before an opponent's double block")
        void testStopsBeforeDoubleBlock() {
            land(Surprise.BACK_THREE);
            putAtGreenStep(red, 1, HERE - 2);
            putAtGreenStep(red, 2, HERE - 2);
            game.takeSurprise(green);
            assertEquals(HERE - 1, piece.getSteps());
        }

        @Test
        @DisplayName("it captures a lone opponent's piece where it lands")
        void testCapturesLonePiece() {
            Piece lone = putAtGreenStep(red, 1, HERE - 3);
            land(Surprise.BACK_THREE);
            game.takeSurprise(green);
            assertTrue(lone.isInCastle());
            assertSame(lone, game.getLastCaptured());
        }

        @Test
        @DisplayName("landing on a question square asks its question")
        void testLandingOnQuestionAsks() {
            game.getBoard().squareAt(PlayerColor.GREEN, HERE - 3).markQuestion(Difficulty.HARD);
            game.useQuestions(List.of(new Question(1, "Q?", Difficulty.HARD, List.of("a", "b", "c", "d"), 0)));
            land(Surprise.BACK_THREE);
            game.takeSurprise(green);
            assertEquals(TurnPhase.ANSWER, game.getPhase());
            assertSame(piece, game.getQuestionPiece());
            assertSame(green, game.getCurrentPlayer());
        }

        @Test
        @DisplayName("landing on another surprise square draws again")
        void testLandingOnSurpriseDrawsAgain() {
            markSurprise(HERE - 3);
            land(Surprise.BACK_THREE, Surprise.BACK_TO_CASTLE);
            game.takeSurprise(green);
            assertEquals(TurnPhase.SURPRISE, game.getPhase());
            assertSame(Surprise.BACK_TO_CASTLE, game.getPendingSurprise());
        }

        @Test
        @DisplayName("a piece that can't go back doesn't activate its square again")
        void testNoMoveDoesNotActivateAgain() {
            land(Surprise.BACK_THREE, Surprise.BACK_TO_CASTLE);
            putAtGreenStep(red, 1, HERE - 1);
            putAtGreenStep(red, 2, HERE - 1);
            game.takeSurprise(green);
            assertEquals(HERE, piece.getSteps());
            assertNull(game.getPendingSurprise());
            assertSame(red, game.getCurrentPlayer());
        }
    }

    /** No test pushes the piece onto a question or surprise square: the course staff still has to decide that rule. */
    @Nested
    @DisplayName("move an opponent's piece back (FR-35)")
    class MoveOpponent {

        private void stepDie(int surpriseRoll) {
            game.setDice(new StepOnlyDice(fixed(6, 3, surpriseRoll)));
        }

        @Test
        @DisplayName("a 5 sends the chosen piece back 3 squares and the turn passes")
        void testRollOfFiveMovesThreeBack() {
            stepDie(5);
            Piece target = put(red, 1, 10);
            land(Surprise.MOVE_OPPONENT_BACK);
            OpponentMove result = game.moveOpponentBack(green, target);
            assertEquals(new OpponentMove(5, 3, new Move(target, 10, 7)), result);
            assertEquals(7, target.getSteps());
            assertSame(red, game.getCurrentPlayer());
        }

        @Test
        @DisplayName("on Medium only the step die is rolled, not the Boost die")
        void testBoostDieIsNotRolled() {
            // the Boost die has one value, for the turn's own roll: rolling it again would throw
            game.setDice(new BoostDice(fixed(6, 3, 4), fixed(3, 2)));
            Piece target = put(red, 1, 10);
            land(Surprise.MOVE_OPPONENT_BACK);
            assertEquals(2, game.moveOpponentBack(green, target).steps());
        }

        @Test
        @DisplayName("every opponent's piece on the track is offered, and nothing else")
        void testOnlyMovablePiecesAreOffered() {
            put(green, 2, 5);
            Piece redOnTrack = put(red, 1, 10);
            put(red, 2, 0);
            put(red, 3, game.getBoard().stepsToFinish(PlayerColor.RED) - 1);
            put(red, 4, game.getBoard().stepsToFinish(PlayerColor.RED)).reachHome();
            Piece blueOnTrack = put(blue, 1, 10);
            land(Surprise.MOVE_OPPONENT_BACK);
            assertEquals(List.of(redOnTrack, blueOnTrack), game.getMovableOpponentPieces());
        }

        @Test
        @DisplayName("a piece right after a double block isn't offered")
        void testPieceBehindBlockIsNotOffered() {
            putAtGreenStep(red, 1, HERE + 5);
            putAtGreenStep(blue, 1, HERE + 4);
            putAtGreenStep(blue, 2, HERE + 4);
            land(Surprise.MOVE_OPPONENT_BACK);
            assertEquals(List.of(blue.getPiece(1), blue.getPiece(2)), game.getMovableOpponentPieces());
        }

        @Test
        @DisplayName("with too few squares the piece stops on its start square")
        void testStopsOnItsStartSquare() {
            stepDie(5);
            Piece target = put(red, 1, 1);
            land(Surprise.MOVE_OPPONENT_BACK);
            game.moveOpponentBack(green, target);
            assertTrue(target.isOnBoard());
            assertEquals(0, target.getSteps());
        }

        @Test
        @DisplayName("the moved piece captures a lone piece where it lands")
        void testMovedPieceCaptures() {
            stepDie(2);
            Piece target = putAtGreenStep(red, 1, HERE + 5);
            Piece lone = put(green, 2, HERE + 4);
            land(Surprise.MOVE_OPPONENT_BACK);
            game.moveOpponentBack(green, target);
            assertTrue(lone.isInCastle());
        }

        @Test
        @DisplayName("when no opponent has a piece to move, the surprise is cancelled and the turn passes")
        void testNoMovablePieceCancels() {
            put(red, 1, 0);
            land(Surprise.MOVE_OPPONENT_BACK);
            assertTrue(game.getMovableOpponentPieces().isEmpty());
            game.takeSurprise(green);
            assertSame(red, game.getCurrentPlayer());
        }

        @Test
        @DisplayName("the player can't skip the choice when there is one")
        void testChoiceCannotBeSkipped() {
            put(red, 1, 10);
            land(Surprise.MOVE_OPPONENT_BACK);
            assertThrows(IllegalStateException.class, () -> game.takeSurprise(green));
            assertSame(Surprise.MOVE_OPPONENT_BACK, game.getPendingSurprise());
        }

        @Test
        @DisplayName("a piece that isn't offered is refused")
        void testPieceNotOfferedIsRefused() {
            put(red, 1, 10);
            land(Surprise.MOVE_OPPONENT_BACK);
            assertThrows(IllegalArgumentException.class, () -> game.moveOpponentBack(green, red.getPiece(2)));
            assertSame(Surprise.MOVE_OPPONENT_BACK, game.getPendingSurprise());
        }

        @Test
        @DisplayName("another player can't make the choice")
        void testOtherPlayerCannotChoose() {
            Piece target = put(blue, 1, 10);
            land(Surprise.MOVE_OPPONENT_BACK);
            assertThrows(IllegalStateException.class, () -> game.moveOpponentBack(red, target));
            assertEquals(10, target.getSteps());
        }

        @Test
        @DisplayName("no opponent can be moved with another surprise")
        void testOtherSurpriseMovesNoOpponent() {
            Piece target = put(red, 1, 10);
            land(Surprise.BACK_THREE);
            assertTrue(game.getMovableOpponentPieces().isEmpty());
            assertThrows(IllegalStateException.class, () -> game.moveOpponentBack(green, target));
        }
    }
}
