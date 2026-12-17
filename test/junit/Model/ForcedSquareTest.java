package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * D1, the team's decision of 17.12.2026: a piece that another player's "move an opponent back" pushes onto a question
 * or surprise square sets that square off, and the piece's owner plays it (FR-25, answers 29, 63 and 68). Then the
 * player who pushed it carries on with the roll state they had.
 * <p>
 * A Medium game on a small board with no protected squares. Green's step 20 is a surprise square; red's step 8 is a
 * question or surprise square, depending on the test. Red's piece 1 stands on red's step 10, so a step die of 3 or 4
 * pushes it back 2 squares, onto step 8. The Boost die always shows 2, so a roll walks what the step die shows.
 */
class ForcedSquareTest {

    private static final int GREEN_SURPRISE = 20;
    private static final int RED_SQUARE = 8;

    private static final Question EASY = new Question(1, "Easy?", Difficulty.EASY, List.of("a", "b", "c", "d"), 1);

    private Player green;
    private Player red;
    private Player blue;
    private Game game;
    private final Deque<Surprise> surprises = new ArrayDeque<>();
    private final List<GameEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        green = new Player("Green", PlayerColor.GREEN);
        red = new Player("Red", PlayerColor.RED);
        blue = new Player("Blue", PlayerColor.BLUE);
        game = newGame(green, red, blue);
    }

    private Game newGame(Player... players) {
        Game g = new Game(Difficulty.MEDIUM, List.of(players), Clock.systemUTC(), new Random(1));
        g.start(BoardFactory.create(Difficulty.EASY, new Random(1)));
        for (Square s : g.getBoard().getTrack()) {
            if (s.getType() == SquareType.PROTECTED) {
                s.mark(SquareType.NORMAL, null);
            }
        }
        g.getBoard().squareAt(PlayerColor.GREEN, GREEN_SURPRISE).mark(SquareType.SURPRISE, null);
        g.useSurprises(surprises::pop);
        g.useQuestions(List.of(EASY));
        g.addListener(events::add);
        return g;
    }

    private void redSquareIs(SquareType type) {
        Square square = game.getBoard().squareAt(PlayerColor.RED, RED_SQUARE);
        if (type == SquareType.QUESTION) {
            square.markQuestion(Difficulty.EASY);
        } else {
            square.mark(type, null);
        }
    }

    /** The step die, roll after roll; the surprise's own step die roll comes from the same die. */
    private void stepDie(int... rolls) {
        int[] boosts = new int[rolls.length];
        Arrays.fill(boosts, 2);
        game.setDice(new BoostDice(fixed(6, rolls), fixed(3, boosts)));
    }

    private static void put(Player player, int number, int steps) {
        player.getPiece(number).enterBoard();
        player.getPiece(number).moveTo(steps);
    }

    private void move(Player player, int piece) {
        game.move(player, game.getLegalMoves().stream().filter(m -> m.piece() == player.getPiece(piece)).findFirst()
                .orElseThrow());
    }

    /**
     * Green rolls {@code roll} onto the surprise square, draws "move an opponent back" and pushes red's piece 1 from
     * step 10 back 2 squares, onto red's special square.
     */
    private void greenPushesRed(int roll) {
        put(green, 1, GREEN_SURPRISE - roll);
        put(red, 1, RED_SQUARE + 2);
        surprises.add(Surprise.MOVE_OPPONENT_BACK);
        game.roll(green);
        move(green, 1);
        assertEquals(TurnOutcome.SURPRISE, game.getOutcome(), "test setup: green is on the surprise square");
        OpponentMove pushed = game.moveOpponentBack(green, red.getPiece(1));
        assertEquals(RED_SQUARE, pushed.move().to(), "test setup: red's piece is pushed onto red's square");
    }

    @Test
    @DisplayName("D1-11 (step die): a 6 on the step die of Move Opponent Back gives no extra roll; the turn passes")
    void stepDieSixGivesNoExtraRoll() {
        put(green, 1, GREEN_SURPRISE - 3);
        put(red, 1, 15);
        surprises.add(Surprise.MOVE_OPPONENT_BACK);
        stepDie(3, 6);
        game.roll(green);
        move(green, 1);
        OpponentMove pushed = game.moveOpponentBack(green, red.getPiece(1));
        assertEquals(6, pushed.rolled(), "test setup: the step die shows a 6");
        assertFalse(game.canRoll(green), "no roll again for the 6 of the step die");
        assertSame(red, game.getCurrentPlayer());
    }

    private long count(GameEvent.Type type) {
        return events.stream().filter(e -> e.type() == type).count();
    }

    @Test
    @DisplayName("D1-01: a piece pushed onto a question square is asked a question, and its owner answers")
    void pushedOntoQuestion() {
        redSquareIs(SquareType.QUESTION);
        stepDie(3, 4);
        greenPushesRed(3);
        assertEquals(TurnOutcome.QUESTION, game.getOutcome());
        assertSame(red, game.getActingPlayer());
        assertSame(green, game.getCurrentPlayer(), "the turn is still green's");
        assertSame(red.getPiece(1), game.getQuestionPiece());
        assertTrue(game.canAnswer(red));
        assertFalse(game.canAnswer(green));
        GameEvent asked = events.stream().filter(e -> e.type() == GameEvent.Type.QUESTION_ASKED).findFirst()
                .orElseThrow();
        assertSame(red, asked.player(), "the question window is for red");
    }

    @Test
    @DisplayName("D1-02: after red answers, green's turn ends as it would have: the next player plays")
    void turnResumesAfterAnswer() {
        redSquareIs(SquareType.QUESTION);
        stepDie(3, 4);
        greenPushesRed(3);
        game.answer(red, 1); // correct: forward 1, to step 9
        assertEquals(RED_SQUARE + 1, red.getPiece(1).getSteps());
        assertEquals(TurnOutcome.MOVED, game.getOutcome());
        assertSame(red, game.getCurrentPlayer(), "green's turn passed to red, the next in order");
        assertSame(red, game.getActingPlayer());
        assertEquals(1, count(GameEvent.Type.QUESTION_ASKED), "the square was set off once");
    }

    @Test
    @DisplayName("D1-03: green rolled a 6 before pushing: after red's answer green still rolls again")
    void sixIsKeptForThePusher() {
        redSquareIs(SquareType.QUESTION);
        stepDie(6, 4);
        greenPushesRed(6);
        game.answer(red, 0); // wrong: back 1, to step 7
        assertEquals(RED_SQUARE - 1, red.getPiece(1).getSteps());
        assertEquals(TurnOutcome.ROLL_AGAIN, game.getOutcome());
        assertSame(green, game.getActingPlayer());
        assertTrue(game.canRoll(green));
        assertFalse(game.canRoll(red));
    }

    @Test
    @DisplayName("D1-04: a piece pushed onto a surprise square draws a surprise, and its owner takes it")
    void pushedOntoSurprise() {
        redSquareIs(SquareType.SURPRISE);
        stepDie(3, 4);
        surprises.add(Surprise.MOVE_OPPONENT_BACK); // green's; red's pushed piece draws the next one
        surprises.add(Surprise.BACK_THREE);
        put(green, 1, GREEN_SURPRISE - 3);
        put(red, 1, RED_SQUARE + 2);
        game.roll(green);
        move(green, 1);
        game.moveOpponentBack(green, red.getPiece(1));
        assertEquals(TurnOutcome.SURPRISE, game.getOutcome());
        assertSame(red, game.getActingPlayer());
        assertTrue(game.canTakeSurprise(red));
        assertFalse(game.canTakeSurprise(green));
        assertThrows(IllegalStateException.class, () -> game.takeSurprise(green));
    }

    @Test
    @DisplayName("D1-05: red's pushed piece draws back to the castle: it goes to red's castle, then blue plays")
    void forcedSurpriseIsApplied() {
        redSquareIs(SquareType.SURPRISE);
        surprises.add(Surprise.MOVE_OPPONENT_BACK);
        stepDie(3, 4);
        put(green, 1, GREEN_SURPRISE - 3);
        put(red, 1, RED_SQUARE + 2);
        game.roll(green);
        move(green, 1);
        surprises.clear();
        surprises.add(Surprise.BACK_TO_CASTLE);
        game.moveOpponentBack(green, red.getPiece(1));
        game.takeSurprise(red);
        assertTrue(red.getPiece(1).isInCastle());
        assertSame(red, game.getCurrentPlayer(), "green's turn passed on");
        assertNull(game.getPendingSurprise());
    }

    @Test
    @DisplayName("D1-06: red's forced lose a turn skips red's next regular turn, not green's")
    void forcedLoseTurn() {
        redSquareIs(SquareType.SURPRISE);
        stepDie(3, 4, 1, 1);
        put(green, 1, GREEN_SURPRISE - 3);
        put(red, 1, RED_SQUARE + 2);
        surprises.add(Surprise.MOVE_OPPONENT_BACK);
        surprises.add(Surprise.LOSE_TURN);
        game.roll(green);
        move(green, 1);
        game.moveOpponentBack(green, red.getPiece(1));
        game.takeSurprise(red);
        assertFalse(game.losesNextTurn(green));
        assertSame(blue, game.getCurrentPlayer(), "red, next in order, is skipped right away");
        GameEvent skipped = events.stream().filter(e -> e.type() == GameEvent.Type.TURN_SKIPPED).findFirst()
                .orElseThrow();
        assertSame(red, skipped.player());
        assertFalse(game.losesNextTurn(red), "the penalty is used once");
    }

    @Test
    @DisplayName("D1-07: a chain: red's forced surprise pushes green's piece onto a question; green answers, then play goes on")
    void chainedSquares() {
        redSquareIs(SquareType.SURPRISE);
        game.getBoard().squareAt(PlayerColor.GREEN, GREEN_SURPRISE - 1).markQuestion(Difficulty.EASY);
        surprises.add(Surprise.MOVE_OPPONENT_BACK); // green's
        surprises.add(Surprise.MOVE_OPPONENT_BACK); // red's, on the pushed piece
        stepDie(6, 4, 2); // green 14 -> 20; red pushed 2; green pushed 1
        put(green, 1, GREEN_SURPRISE - 6);
        put(red, 1, RED_SQUARE + 2);
        game.roll(green);
        move(green, 1);
        game.moveOpponentBack(green, red.getPiece(1));
        assertSame(red, game.getActingPlayer());
        assertTrue(game.getMovableOpponentPieces().contains(green.getPiece(1)), "red may push green's piece");
        assertFalse(game.getMovableOpponentPieces().contains(red.getPiece(1)), "but not its own");
        game.moveOpponentBack(red, green.getPiece(1));
        assertEquals(GREEN_SURPRISE - 1, green.getPiece(1).getSteps());
        assertEquals(TurnOutcome.QUESTION, game.getOutcome());
        assertSame(green, game.getActingPlayer(), "green answers for its own pushed piece");
        game.answer(green, 0); // wrong: back 1, a normal square
        // red's forced turn is over, then green's own turn goes on: green rolled a 6
        assertEquals(TurnOutcome.ROLL_AGAIN, game.getOutcome());
        assertSame(green, game.getCurrentPlayer());
        assertSame(green, game.getActingPlayer());
        assertEquals(1, count(GameEvent.Type.QUESTION_ASKED));
        assertEquals(2, count(GameEvent.Type.SURPRISE_DRAWN), "green's square and red's square, once each");
    }

    @Test
    @DisplayName("D1-08: a forced UltraBoost roll is red's, right away; then green's turn goes on")
    void forcedUltraBoost() {
        redSquareIs(SquareType.SURPRISE);
        surprises.add(Surprise.MOVE_OPPONENT_BACK);
        surprises.add(Surprise.ULTRA_BOOST_ROLL);
        stepDie(6, 4);
        game.setUltraBoostDie(fixed(6, 3));
        put(green, 1, GREEN_SURPRISE - 6);
        put(red, 1, RED_SQUARE + 2);
        game.roll(green);
        move(green, 1);
        game.moveOpponentBack(green, red.getPiece(1));
        game.takeSurprise(red);
        assertEquals(TurnOutcome.ULTRA_BOOST_ROLL, game.getOutcome());
        assertTrue(game.canRoll(red));
        assertFalse(game.canRoll(green));
        stepDie(2, 6);
        game.roll(red);
        if (game.getOutcome() == TurnOutcome.MUST_MOVE) {
            move(red, 1);
        }
        // red's forced turn is done: green still has the roll again for its 6
        assertSame(green, game.getActingPlayer());
        assertEquals(TurnOutcome.ROLL_AGAIN, game.getOutcome());
    }

    @Test
    @DisplayName("D1-09: a forced straight to the finish can end the game")
    void forcedFinishEndsGame() {
        game = newGame(green, red);
        redSquareIs(SquareType.SURPRISE);
        surprises.add(Surprise.MOVE_OPPONENT_BACK);
        surprises.add(Surprise.GO_TO_FINISH);
        stepDie(3, 4);
        int finish = game.getBoard().stepsToFinish(PlayerColor.RED);
        for (int i = 2; i <= 4; i++) {
            put(red, i, finish);
            red.getPiece(i).reachHome();
        }
        put(green, 1, GREEN_SURPRISE - 3);
        put(red, 1, RED_SQUARE + 2);
        game.roll(green);
        move(green, 1);
        game.moveOpponentBack(green, red.getPiece(1));
        game.takeSurprise(red);
        assertTrue(game.isOver());
        assertEquals(List.of(red, green), game.getStandings());
    }

    @Test
    @DisplayName("D1-10: a lone piece where the pushed piece lands is captured first, then the question is asked")
    void captureThenQuestion() {
        redSquareIs(SquareType.QUESTION);
        stepDie(3, 4);
        Square target = game.getBoard().squareAt(PlayerColor.RED, RED_SQUARE);
        Cell cell = game.getBoard().cellAt(PlayerColor.RED, RED_SQUARE);
        // a blue piece alone on that square
        int blueSteps = -1;
        for (int s = 1; s < 51; s++) {
            if (game.getBoard().cellAt(PlayerColor.BLUE, s).equals(cell)) {
                blueSteps = s;
            }
        }
        assertSame(target, game.getBoard().squareAt(PlayerColor.BLUE, blueSteps), "test setup: same square");
        put(blue, 1, blueSteps);
        greenPushesRed(3);
        assertTrue(blue.getPiece(1).isInCastle());
        assertEquals(TurnOutcome.QUESTION, game.getOutcome());
        List<GameEvent.Type> order = events.stream().map(GameEvent::type)
                .filter(t -> t == GameEvent.Type.PIECE_CAPTURED || t == GameEvent.Type.QUESTION_ASKED).toList();
        assertEquals(List.of(GameEvent.Type.PIECE_CAPTURED, GameEvent.Type.QUESTION_ASKED), order);
    }
}
