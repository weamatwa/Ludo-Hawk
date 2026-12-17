package Model;

import static Model.DiceRulesTest.fixed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T2.8: landing on a question square (FR-25, FR-28 to FR-32). The exact rules are checked on an Easy board with
 * question squares marked at known places, then the same rules on the real Medium and Hard boards for every color.
 */
class QuestionSquareTest {

    /** Two questions per level; the correct answer of each is answer index 1. */
    private static final List<Question> BANK = bank(2);
    private static final int RIGHT = 1;
    private static final int WRONG = 0;

    private static List<Question> bank(int perLevel) {
        List<Question> qs = new ArrayList<>();
        int id = 1;
        for (Difficulty level : Difficulty.values()) {
            for (int i = 0; i < perLevel; i++) {
                qs.add(new Question(id, level + " question " + id, level, List.of("a", "b", "c", "d"), RIGHT));
                id++;
            }
        }
        return qs;
    }

    /** Step die always {@code step}; on Medium and Hard the multiplier die shows 2, so the roll is worth {@code step}. */
    private static DiceStrategy dice(Difficulty level, int... steps) {
        return switch (level) {
            case EASY -> new StepOnlyDice(fixed(6, steps));
            case MEDIUM -> new BoostDice(fixed(6, steps), fixed(3, repeat(2, steps.length)));
            case HARD -> new UltraBoostDice(fixed(6, steps), fixed(6, repeat(2, steps.length)));
        };
    }

    private static int[] repeat(int v, int n) {
        int[] a = new int[n];
        java.util.Arrays.fill(a, v);
        return a;
    }

    /** All four colors, {@code first} plays first, every piece in its castle. */
    private static Game game(Difficulty level, PlayerColor first, int seed) {
        List<PlayerColor> order = new ArrayList<>(List.of(PlayerColor.values()));
        Collections.rotate(order, -order.indexOf(first));
        List<Player> ps = order.stream().map(c -> new Player(c.toString(), c)).toList();
        Game g = new Game(level, ps, Clock.systemUTC(), new Random(seed));
        g.start(BoardFactory.create(level, new Random(seed)));
        g.useQuestions(BANK);
        return g;
    }

    /** An Easy game whose board has no special squares except those a test marks. */
    private static Game plainEasy(PlayerColor first) {
        Game g = game(Difficulty.EASY, first, 1);
        for (Square s : g.getBoard().getTrack()) {
            if (s.getType() == SquareType.PROTECTED) {
                s.mark(SquareType.NORMAL, null);
            }
        }
        return g;
    }

    private static Square mark(Game g, PlayerColor color, int step, Difficulty level) {
        Square s = g.getBoard().squareAt(color, step);
        assertTrue(s.isNormal(), "test setup: step " + step + " of " + color + " is " + s);
        s.markQuestion(level);
        return s;
    }

    private static Piece put(Player p, int number, int steps) {
        Piece piece = p.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    private static Player playerOf(Game g, PlayerColor c) {
        return g.getPlayers().stream().filter(p -> p.getColor() == c).findFirst().orElseThrow();
    }

    /** Rolls and makes the only legal move of {@code piece}. */
    private static void rollAndMove(Game g, Piece piece) {
        Player p = g.getCurrentPlayer();
        g.roll(p);
        Move m = g.getLegalMoves().stream().filter(x -> x.piece() == piece).findFirst().orElseThrow(
                () -> new AssertionError("no move for " + piece + " in " + g.getLegalMoves()));
        g.move(p, m);
    }

    // ---- landing (FR-25, FR-28)

    @ParameterizedTest(name = "{0}")
    @EnumSource(PlayerColor.class)
    @DisplayName("landing on a question square asks a question of the square's level, and the turn waits for the answer")
    void landingAsks(PlayerColor color) {
        for (Difficulty level : Difficulty.values()) {
            Game g = plainEasy(color);
            Player p = g.getCurrentPlayer();
            mark(g, color, 10, level);
            Piece piece = put(p, 1, 7);
            g.setDice(dice(Difficulty.EASY, 3));
            rollAndMove(g, piece);
            assertEquals(TurnOutcome.QUESTION, g.getOutcome());
            assertEquals(TurnPhase.ANSWER, g.getPhase());
            assertEquals(10, piece.getSteps(), "the piece stands on the square while the question is asked");
            assertSame(piece, g.getQuestionPiece());
            assertEquals(level, g.getPendingQuestion().level(), "a question of the square's level");
            assertSame(p, g.getCurrentPlayer(), "the same player answers");
            assertTrue(g.canAnswer(p));
            assertFalse(g.canRoll(p), "no roll before the answer");
            assertFalse(g.canMove(p));
            for (Player other : g.getPlayers()) {
                if (other != p) {
                    assertFalse(g.canAnswer(other), "only the player who landed answers (FR-30)");
                }
            }
        }
    }

    @Test
    @DisplayName("passing over a question square asks nothing; only the square a piece lands on counts")
    void passingOverAsksNothing() {
        Game g = plainEasy(PlayerColor.GREEN);
        mark(g, PlayerColor.GREEN, 9, Difficulty.HARD);
        Piece piece = put(g.getCurrentPlayer(), 1, 7);
        g.setDice(dice(Difficulty.EASY, 4));
        rollAndMove(g, piece);
        assertEquals(11, piece.getSteps());
        assertEquals(TurnOutcome.MOVED, g.getOutcome());
        assertNull(g.getPendingQuestion());
    }

    @Test
    @DisplayName("a move worth 0 steps doesn't set off the square the piece already stands on (FR-25, answer 81)")
    void zeroStepsAsksNothing() {
        Game g = game(Difficulty.MEDIUM, PlayerColor.GREEN, 3);
        Board b = g.getBoard();
        int q = firstQuestionStep(b, PlayerColor.GREEN, 1);
        Player p = g.getCurrentPlayer();
        Piece piece = put(p, 1, q);
        g.setDice(new BoostDice(fixed(6, 4), fixed(3, 1)));
        g.roll(p);
        assertEquals(TurnOutcome.NO_MOVE, g.getOutcome(), "4 x (1 - 1) = 0 steps is no move");
        assertNull(g.getPendingQuestion());
        assertEquals(q, piece.getSteps());
    }

    @Test
    @DisplayName("coming out of the castle never asks: start squares are never question squares")
    void castleExitAsksNothing() {
        for (Difficulty level : Difficulty.values()) {
            for (int seed = 0; seed < 30; seed++) {
                Board b = BoardFactory.create(level, new Random(seed));
                for (PlayerColor c : PlayerColor.values()) {
                    assertEquals(SquareType.START, b.getStartSquare(c).getType());
                }
            }
        }
        Game g = game(Difficulty.HARD, PlayerColor.RED, 2);
        Player p = g.getCurrentPlayer();
        g.setDice(new UltraBoostDice(fixed(6, 6), fixed(6, 1)));
        rollAndMove(g, p.getPiece(1));
        assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome());
        assertNull(g.getPendingQuestion());
    }

    // ---- answers (FR-30, FR-31)

    @ParameterizedTest(name = "{0}")
    @EnumSource(PlayerColor.class)
    @DisplayName("a correct answer moves the piece forward 1, 2 or 3 squares for an easy, medium or hard question")
    void correctMovesForward(PlayerColor color) {
        for (Difficulty level : Difficulty.values()) {
            Game g = plainEasy(color);
            Player p = g.getCurrentPlayer();
            mark(g, color, 20, level);
            Piece piece = put(p, 1, 18);
            g.setDice(dice(Difficulty.EASY, 2));
            rollAndMove(g, piece);
            AnswerResult r = g.answer(p, RIGHT);
            int expected = Game.questionSteps(level);
            assertEquals(level.ordinal() + 1, expected);
            assertTrue(r.correct());
            assertEquals(expected, r.steps());
            assertEquals(20 + expected, piece.getSteps(), level + ": forward " + expected);
            assertEquals(new Move(piece, 20, 20 + expected), r.move());
            assertEquals(expected, r.moved());
            assertEquals(TurnOutcome.MOVED, g.getOutcome(), "a roll of 2 then passes the turn");
            assertFalse(g.getCurrentPlayer() == p);
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(PlayerColor.class)
    @DisplayName("a wrong answer moves the piece back the same number of squares")
    void wrongMovesBack(PlayerColor color) {
        for (Difficulty level : Difficulty.values()) {
            Game g = plainEasy(color);
            Player p = g.getCurrentPlayer();
            mark(g, color, 20, level);
            Piece piece = put(p, 1, 18);
            g.setDice(dice(Difficulty.EASY, 2));
            rollAndMove(g, piece);
            AnswerResult r = g.answer(p, WRONG);
            int expected = Game.questionSteps(level);
            assertFalse(r.correct());
            assertEquals(20 - expected, piece.getSteps(), level + ": back " + expected);
            assertEquals(new Move(piece, 20, 20 - expected), r.move());
            assertEquals(TurnOutcome.MOVED, g.getOutcome());
        }
    }

    // was one test with a loop over the four answers; each answer index is its own case now (T3.11, Samir)
    @ParameterizedTest(name = "answer index {0}")
    @ValueSource(ints = {0, 1, 2, 3})
    @DisplayName("every wrong answer index counts as wrong, only the correct index as right")
    void onlyTheCorrectIndexIsRight(int chosen) {
        Game g = plainEasy(PlayerColor.BLUE);
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.BLUE, 20, Difficulty.MEDIUM);
        Piece piece = put(p, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2));
        rollAndMove(g, piece);
        AnswerResult r = g.answer(p, chosen);
        assertEquals(chosen == RIGHT, r.correct());
        assertEquals(chosen, r.chosen());
        assertEquals(chosen == RIGHT ? 22 : 18, piece.getSteps(), "a right answer moves forward, a wrong one back");
    }

    @Test
    @DisplayName("going back never passes the start square: the piece stops on it and stays out of the castle (answer 50)")
    void backStopsOnStart() {
        Game g = plainEasy(PlayerColor.YELLOW);
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.YELLOW, 1, Difficulty.HARD);
        Piece piece = put(p, 1, 0);
        g.setDice(dice(Difficulty.EASY, 1));
        rollAndMove(g, piece);
        AnswerResult r = g.answer(p, WRONG);
        assertEquals(0, piece.getSteps());
        assertTrue(piece.isOnBoard());
        assertEquals(1, r.moved(), "only one square back, not three");
        assertEquals(3, r.steps());
    }

    @Test
    @DisplayName("a question square right before the arrow: a hard correct answer walks into the home lane, never to the finish")
    void forwardIntoTheLane() {
        for (PlayerColor c : PlayerColor.values()) {
            Game g = plainEasy(c);
            Board b = g.getBoard();
            Player p = g.getCurrentPlayer();
            int q = b.stepsToArrow(c) - 1;
            mark(g, c, q, Difficulty.HARD);
            Piece piece = put(p, 1, q - 2);
            g.setDice(dice(Difficulty.EASY, 2));
            rollAndMove(g, piece);
            g.answer(p, RIGHT);
            assertEquals(q + 3, piece.getSteps());
            assertTrue(b.isInLane(c, piece.getSteps()), "in the lane");
            assertFalse(piece.isHome());
            assertEquals(56, b.stepsToFinish(c), "the finish is unchanged (GUI-HOME-01)");
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Difficulty.class)
    @DisplayName("no question square is in a home lane, and none is close enough for 3 steps to reach the finish (answers 33, 42)")
    void lanesHaveNoQuestions(Difficulty level) {
        int finish = switch (level) { case EASY -> 56; case MEDIUM -> 115; case HARD -> 187; };
        for (int seed = 0; seed < 50; seed++) {
            Board b = BoardFactory.create(level, new Random(seed));
            for (PlayerColor c : PlayerColor.values()) {
                assertEquals(finish, b.stepsToFinish(c));
                for (int s = 0; s <= b.stepsToArrow(c); s++) {
                    Square sq = b.squareAt(c, s);
                    if (sq.getType() == SquareType.QUESTION) {
                        assertTrue(s + 3 < b.stepsToFinish(c), "step " + s);
                        assertFalse(b.isInLane(c, s));
                    }
                }
            }
        }
    }

    // ---- captures and blocks (FR-18, FR-20, FR-29)

    @Test
    @DisplayName("landing on a question square with a lone opponent: the capture comes first, and the answer doesn't undo it")
    void captureThenQuestion() {
        for (int chosen : new int[] {RIGHT, WRONG}) {
            Game g = plainEasy(PlayerColor.GREEN);
            Player green = g.getCurrentPlayer();
            Player yellow = playerOf(g, PlayerColor.YELLOW);
            Square q = mark(g, PlayerColor.GREEN, 20, Difficulty.MEDIUM);
            int yellowStep = g.getBoard().getRoute(PlayerColor.YELLOW).indexOf(q);
            Piece victim = put(yellow, 1, yellowStep);
            Piece piece = put(green, 1, 17);
            g.setDice(dice(Difficulty.EASY, 3));
            rollAndMove(g, piece);
            assertTrue(victim.isInCastle(), "captured before the question");
            assertSame(victim, g.getLastCaptured());
            assertEquals(TurnOutcome.QUESTION, g.getOutcome());
            g.answer(green, chosen);
            assertTrue(victim.isInCastle(), "still in its castle after the answer");
            assertEquals(chosen == RIGHT ? 22 : 18, piece.getSteps());
        }
    }

    @Test
    @DisplayName("the answer's move eats a lone opponent piece where it lands")
    void answerMoveCaptures() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player green = g.getCurrentPlayer();
        Player blue = playerOf(g, PlayerColor.BLUE);
        mark(g, PlayerColor.GREEN, 20, Difficulty.HARD);
        Square target = g.getBoard().squareAt(PlayerColor.GREEN, 23);
        Piece victim = put(blue, 1, g.getBoard().getRoute(PlayerColor.BLUE).indexOf(target));
        Piece piece = put(green, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2));
        rollAndMove(g, piece);
        assertNull(g.getLastCaptured());
        g.answer(green, RIGHT);
        assertEquals(23, piece.getSteps());
        assertTrue(victim.isInCastle());
        assertSame(victim, g.getLastCaptured());
    }

    @Test
    @DisplayName("forward, an opponent's double block stops the piece on the square before it")
    void forwardStopsBeforeBlock() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player green = g.getCurrentPlayer();
        Player red = playerOf(g, PlayerColor.RED);
        mark(g, PlayerColor.GREEN, 20, Difficulty.HARD);
        Square blockSq = g.getBoard().squareAt(PlayerColor.GREEN, 22);
        int redStep = g.getBoard().getRoute(PlayerColor.RED).indexOf(blockSq);
        put(red, 1, redStep);
        put(red, 2, redStep);
        Piece piece = put(green, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2));
        rollAndMove(g, piece);
        AnswerResult r = g.answer(green, RIGHT);
        assertEquals(21, piece.getSteps());
        assertEquals(1, r.moved());
        assertEquals(3, r.steps());
    }

    @Test
    @DisplayName("a block right after the question square: a correct answer can't move the piece at all")
    void forwardBlockedAtOnce() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player green = g.getCurrentPlayer();
        Player red = playerOf(g, PlayerColor.RED);
        mark(g, PlayerColor.GREEN, 20, Difficulty.EASY);
        Square blockSq = g.getBoard().squareAt(PlayerColor.GREEN, 21);
        int redStep = g.getBoard().getRoute(PlayerColor.RED).indexOf(blockSq);
        put(red, 1, redStep);
        put(red, 2, redStep);
        Piece piece = put(green, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2));
        rollAndMove(g, piece);
        AnswerResult r = g.answer(green, RIGHT);
        assertNull(r.move());
        assertEquals(0, r.moved());
        assertEquals(20, piece.getSteps());
        assertEquals(TurnOutcome.MOVED, g.getOutcome(), "no new question on the square it never left");
    }

    @Test
    @DisplayName("back, an opponent's double block stops the piece on the square after it")
    void backStopsAfterBlock() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player green = g.getCurrentPlayer();
        Player red = playerOf(g, PlayerColor.RED);
        mark(g, PlayerColor.GREEN, 20, Difficulty.HARD);
        Square blockSq = g.getBoard().squareAt(PlayerColor.GREEN, 18);
        int redStep = g.getBoard().getRoute(PlayerColor.RED).indexOf(blockSq);
        put(red, 1, redStep);
        put(red, 2, redStep);
        Piece piece = put(green, 1, 19);
        g.setDice(dice(Difficulty.EASY, 1));
        rollAndMove(g, piece);
        AnswerResult r = g.answer(green, WRONG);
        assertEquals(19, piece.getSteps(), "three back from 20 stops on 19, right after the block on 18");
        assertEquals(1, r.moved());
        assertEquals(3, r.steps());
    }

    // ---- chains (FR-25, answers 28, 62, 67)

    @Test
    @DisplayName("an answer that lands on another question square asks that one at once, in the same turn")
    void chainForward() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.GREEN, 20, Difficulty.MEDIUM);
        mark(g, PlayerColor.GREEN, 22, Difficulty.HARD);
        Piece piece = put(p, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2));
        rollAndMove(g, piece);
        g.answer(p, RIGHT);
        assertEquals(22, piece.getSteps());
        assertEquals(TurnOutcome.QUESTION, g.getOutcome());
        assertEquals(Difficulty.HARD, g.getPendingQuestion().level());
        assertSame(p, g.getCurrentPlayer());
        g.answer(p, RIGHT);
        assertEquals(25, piece.getSteps());
        assertEquals(TurnOutcome.MOVED, g.getOutcome());
    }

    @Test
    @DisplayName("a wrong answer that lands back on a question square asks that one too")
    void chainBack() {
        Game g = plainEasy(PlayerColor.RED);
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.RED, 20, Difficulty.EASY);
        mark(g, PlayerColor.RED, 19, Difficulty.MEDIUM);
        Piece piece = put(p, 1, 17);
        g.setDice(dice(Difficulty.EASY, 3));
        rollAndMove(g, piece);
        g.answer(p, WRONG);
        assertEquals(19, piece.getSteps());
        assertEquals(Difficulty.MEDIUM, g.getPendingQuestion().level());
        g.answer(p, WRONG);
        assertEquals(17, piece.getSteps());
        assertEquals(TurnOutcome.MOVED, g.getOutcome());
    }

    // ---- turns (FR-11)

    @Test
    @DisplayName("landing with a 6: after the answer the same player rolls again; without a 6 the turn passes")
    void sixStillGivesAnotherRoll() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.GREEN, 20, Difficulty.EASY);
        Piece piece = put(p, 1, 14);
        g.setDice(dice(Difficulty.EASY, 6));
        rollAndMove(g, piece);
        assertEquals(TurnOutcome.QUESTION, g.getOutcome());
        g.answer(p, WRONG);
        assertEquals(TurnOutcome.ROLL_AGAIN, g.getOutcome());
        assertSame(p, g.getCurrentPlayer());
        assertTrue(g.canRoll(p));
    }

    @Test
    @DisplayName("while a question waits nothing else can happen, and answering needs the right player and a real answer")
    void guards() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player p = g.getCurrentPlayer();
        assertThrows(IllegalStateException.class, () -> g.answer(p, RIGHT), "no question yet");
        mark(g, PlayerColor.GREEN, 20, Difficulty.EASY);
        Piece piece = put(p, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2, 2));
        rollAndMove(g, piece);
        assertThrows(IllegalStateException.class, () -> g.roll(p));
        Player other = playerOf(g, PlayerColor.YELLOW);
        assertThrows(IllegalStateException.class, () -> g.answer(other, RIGHT));
        assertThrows(IllegalArgumentException.class, () -> g.answer(p, 4));
        assertThrows(IllegalArgumentException.class, () -> g.answer(p, -1));
        assertEquals(TurnOutcome.QUESTION, g.getOutcome(), "a refused answer changes nothing");
        assertEquals(20, piece.getSteps());
        g.answer(p, RIGHT);
        assertThrows(IllegalStateException.class, () -> g.answer(p, RIGHT), "answered only once");
    }

    @Test
    @DisplayName("while a question waits, moveBackward is refused; the wrong answer still moves the piece back; afterwards it works again")
    void moveBackwardWaitsForTheAnswer() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.GREEN, 20, Difficulty.HARD);
        Piece piece = put(p, 1, 18);
        Piece other = put(p, 2, 30);
        g.setDice(dice(Difficulty.EASY, 2));
        rollAndMove(g, piece);
        Question asked = g.getPendingQuestion();
        assertThrows(IllegalStateException.class, () -> g.moveBackward(piece, 3), "not the question piece");
        assertThrows(IllegalStateException.class, () -> g.moveBackward(other, 1), "nor any other piece");
        assertEquals(20, piece.getSteps());
        assertEquals(30, other.getSteps());
        assertSame(asked, g.getPendingQuestion(), "the question is still waiting");
        assertEquals(TurnOutcome.QUESTION, g.getOutcome());
        assertTrue(g.canAnswer(p));

        AnswerResult r = g.answer(p, WRONG);
        assertEquals(new Move(piece, 20, 17), r.move(), "the wrong answer itself still moves it back 3 (FR-31)");
        assertEquals(17, piece.getSteps());
        assertEquals(TurnOutcome.MOVED, g.getOutcome());
        assertEquals(TurnPhase.ROLL, g.getPhase());
        Player next = g.getCurrentPlayer();
        assertFalse(next == p, "the turn passed after the answer");

        Move back = g.moveBackward(other, 2);
        assertEquals(new Move(other, 30, 28), back, "with no question waiting, moving back works as before");
        assertSame(next, g.getCurrentPlayer(), "and doesn't change the turn");
        assertTrue(g.canRoll(next));
    }

    // ---- the bank (FR-27, FR-28, FR-32)

    @Test
    @DisplayName("no question of the square's level: nothing is asked from another level, the piece stays, the turn goes on")
    void noQuestionOfThatLevel() {
        Game g = plainEasy(PlayerColor.GREEN);
        g.useQuestions(BANK.stream().filter(q -> q.level() != Difficulty.HARD).toList());
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.GREEN, 20, Difficulty.HARD);
        Piece piece = put(p, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2, 3));
        rollAndMove(g, piece);
        assertEquals(Difficulty.HARD, g.getMissingQuestionLevel());
        assertNull(g.getPendingQuestion());
        assertEquals(20, piece.getSteps());
        assertEquals(TurnOutcome.MOVED, g.getOutcome());
        assertFalse(g.getCurrentPlayer() == p);
        g.roll(g.getCurrentPlayer());
        assertNull(g.getMissingQuestionLevel(), "the error is only about the last move");
    }

    @Test
    @DisplayName("FR-32 in a chain: a correct answer lands on a hard question square with no hard question; the piece stays and the turn ends")
    void missingLevelInsideAChain() {
        List<Question> noHard = BANK.stream().filter(q -> q.level() != Difficulty.HARD).toList();

        Game g = plainEasy(PlayerColor.GREEN);
        g.useQuestions(noHard);
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.GREEN, 20, Difficulty.MEDIUM);
        mark(g, PlayerColor.GREEN, 22, Difficulty.HARD);
        Piece piece = put(p, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2));
        rollAndMove(g, piece);
        assertEquals(Difficulty.MEDIUM, g.getPendingQuestion().level());
        g.answer(p, RIGHT);
        assertEquals(22, piece.getSteps(), "the answer's move is made");
        assertEquals(Difficulty.HARD, g.getMissingQuestionLevel());
        assertNull(g.getPendingQuestion(), "nothing is asked from another level");
        assertEquals(TurnOutcome.MOVED, g.getOutcome());
        assertFalse(g.getCurrentPlayer() == p, "without a 6 the turn passes");

        Game six = plainEasy(PlayerColor.GREEN);
        six.useQuestions(noHard);
        Player q = six.getCurrentPlayer();
        mark(six, PlayerColor.GREEN, 20, Difficulty.MEDIUM);
        mark(six, PlayerColor.GREEN, 22, Difficulty.HARD);
        Piece other = put(q, 1, 14);
        six.setDice(dice(Difficulty.EASY, 6));
        rollAndMove(six, other);
        six.answer(q, RIGHT);
        assertEquals(22, other.getSteps());
        assertEquals(Difficulty.HARD, six.getMissingQuestionLevel());
        assertEquals(TurnOutcome.ROLL_AGAIN, six.getOutcome(), "after a 6 the same player rolls again");
        assertSame(q, six.getCurrentPlayer());
        assertTrue(six.canRoll(q));
    }

    @Test
    @DisplayName("FR-21, FR-25: a short stop before an opponent's double block that lands on a question square asks its question")
    void shortStopOnAQuestion() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player green = g.getCurrentPlayer();
        Player red = playerOf(g, PlayerColor.RED);
        mark(g, PlayerColor.GREEN, 18, Difficulty.MEDIUM);
        Square blockSq = g.getBoard().squareAt(PlayerColor.GREEN, 19);
        int redStep = g.getBoard().getRoute(PlayerColor.RED).indexOf(blockSq);
        put(red, 1, redStep);
        put(red, 2, redStep);
        Piece piece = put(green, 1, 15);
        g.setDice(dice(Difficulty.EASY, 5));
        g.roll(green);
        assertEquals(List.of(new Move(piece, 15, 18)), g.getLegalMoves(), "15 + 5 is cut by the block on 19: stop on 18");
        g.move(green, g.getLegalMoves().get(0));
        assertEquals(18, piece.getSteps());
        assertEquals(TurnOutcome.QUESTION, g.getOutcome());
        assertEquals(TurnPhase.ANSWER, g.getPhase());
        assertSame(piece, g.getQuestionPiece());
        assertEquals(Difficulty.MEDIUM, g.getPendingQuestion().level());
    }

    @Test
    @DisplayName("an empty bank (no questions.csv yet) never blocks the game")
    void emptyBank() {
        Game g = plainEasy(PlayerColor.GREEN);
        g.useQuestions(List.of());
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.GREEN, 20, Difficulty.EASY);
        Piece piece = put(p, 1, 18);
        g.setDice(dice(Difficulty.EASY, 2));
        rollAndMove(g, piece);
        assertEquals(Difficulty.EASY, g.getMissingQuestionLevel());
        assertTrue(g.canRoll(g.getCurrentPlayer()));
    }

    @Test
    @DisplayName("the question is picked at random among the level's questions and may come up again")
    void randomPick() {
        Game g = plainEasy(PlayerColor.GREEN);
        Player p = g.getCurrentPlayer();
        mark(g, PlayerColor.GREEN, 20, Difficulty.MEDIUM);
        Piece piece = put(p, 1, 18);
        Set<Integer> seen = new HashSet<>();
        int asked = 0;
        for (int i = 0; i < 40; i++) {
            piece.moveTo(18);
            while (g.getCurrentPlayer() != p) {
                g.setDice(dice(Difficulty.EASY, 1));
                g.roll(g.getCurrentPlayer());
            }
            g.setDice(dice(Difficulty.EASY, 2));
            rollAndMove(g, piece);
            Question q = g.getPendingQuestion();
            assertEquals(Difficulty.MEDIUM, q.level());
            seen.add(q.id());
            asked++;
            g.answer(p, WRONG);
        }
        assertEquals(40, asked);
        assertEquals(Set.of(3, 4), seen, "both medium questions came up, nothing else");
    }

    @Test
    @DisplayName("invalid questions are left out, and a later change to the list doesn't reach a running game (answer 53)")
    void bankIsCopied() {
        Game g = plainEasy(PlayerColor.GREEN);
        List<Question> list = new ArrayList<>(BANK);
        list.add(new Question(99, "", Difficulty.EASY, List.of("a", "b", "c", "d"), 0));
        g.useQuestions(list);
        assertEquals(BANK, g.getQuestions());
        list.clear();
        assertEquals(BANK.size(), g.getQuestions().size());
    }

    // ---- the real Medium and Hard boards, every color

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    @DisplayName("real boards: every color landing on each of its question squares gets the square's level, and the answer moves it")
    void realBoards(Difficulty level) {
        int checked = 0;
        for (PlayerColor c : PlayerColor.values()) {
            Board probe = game(level, c, 7).getBoard();
            for (int q = 2; q < probe.stepsToArrow(c); q++) {
                if (probe.squareAt(c, q).getType() != SquareType.QUESTION) {
                    continue;
                }
                for (int chosen : new int[] {RIGHT, WRONG}) {
                    Game g = game(level, c, 7);
                    Board b = g.getBoard();
                    Player p = g.getCurrentPlayer();
                    Piece piece = put(p, 1, q - 2);
                    g.setDice(dice(level, 2));
                    rollAndMove(g, piece);
                    assertEquals(TurnOutcome.QUESTION, g.getOutcome(), level + " " + c + " step " + q);
                    Difficulty squareLevel = b.squareAt(c, q).getQuestionLevel();
                    assertEquals(squareLevel, g.getPendingQuestion().level());
                    int steps = Game.questionSteps(squareLevel);
                    AnswerResult r = g.answer(p, chosen);
                    int expected = chosen == RIGHT ? q + steps : Math.max(0, q - steps);
                    assertEquals(expected, piece.getSteps(), level + " " + c + " step " + q + " answer " + chosen);
                    Square landed = b.squareAt(c, expected);
                    boolean chain = landed != null && landed.getType() == SquareType.QUESTION;
                    assertEquals(chain ? TurnOutcome.QUESTION : TurnOutcome.MOVED, g.getOutcome());
                    assertNotNull(r.move());
                    checked++;
                }
            }
        }
        assertTrue(checked >= 8 * 2, "every color reaches several question squares: " + checked);
    }

    @Test
    @DisplayName("Easy boards never have question squares (FR-05), so an Easy game never asks")
    void easyNeverAsks() {
        for (int seed = 0; seed < 50; seed++) {
            Board b = BoardFactory.create(Difficulty.EASY, new Random(seed));
            assertTrue(b.getTrack().stream().noneMatch(s -> s.getType() == SquareType.QUESTION));
        }
    }

    @Test
    @DisplayName("a backward path lists the squares the piece walks back over, ending on the target")
    void backwardPath() {
        Board b = BoardFactory.create(Difficulty.HARD, new Random(1));
        PlayerColor c = PlayerColor.BLUE;
        List<Cell> back = b.path(c, 10, 7);
        assertEquals(List.of(b.cellAt(c, 9), b.cellAt(c, 8), b.cellAt(c, 7)), back);
        assertEquals(List.of(b.cellAt(c, 8), b.cellAt(c, 9), b.cellAt(c, 10)), b.path(c, 7, 10), "forward unchanged");
        assertEquals(List.of(b.cellAt(c, 0)), b.path(c, -1, 0), "castle exit unchanged");
    }

    private static int firstQuestionStep(Board b, PlayerColor c, int from) {
        for (int s = from; s < b.stepsToArrow(c); s++) {
            if (b.squareAt(c, s).getType() == SquareType.QUESTION) {
                return s;
            }
        }
        throw new AssertionError("no question square");
    }
}
