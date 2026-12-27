package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AnswerResult;
import Model.Board;
import Model.BoostDice;
import Model.Cell;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.GameResult;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.Square;
import Model.SquareType;
import Model.StepOnlyDice;
import Model.UltraBoostDice;
import View.BoardView;
import View.GamePanel;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T2.10 on the game screen: the controller is the game's observer, and what it shows comes from the game's events.
 * The dice of every level, captures (also those an answer causes), answers, the choice a 6 gives (FR-10), the listener
 * lifecycle, and that Swing is only touched on the event dispatch thread.
 */
@DisplayName("Game events on the game screen (T2.10)")
class GameEventsScreenTest {

    /** A game screen that also records which thread changed it and how often each kind of news came. */
    private static class RecordingPanel extends GamePanel {
        final List<Boolean> onEdt = new ArrayList<>();
        final List<String> captures = new ArrayList<>();
        final List<String> answers = new ArrayList<>();

        @Override
        public void setDice(Player roller, int step, int multiplier, String worth) {
            onEdt.add(SwingUtilities.isEventDispatchThread());
            super.setDice(roller, step, multiplier, worth);
        }

        @Override
        public void showCaptureNews(Player capturer, Player victim) {
            onEdt.add(SwingUtilities.isEventDispatchThread());
            super.showCaptureNews(capturer, victim);
            captures.add(getNews());
        }

        @Override
        public void showAnswerNews(Player player, boolean correct, int moved) {
            onEdt.add(SwingUtilities.isEventDispatchThread());
            super.showAnswerNews(player, correct, moved);
            answers.add(getNews());
        }
    }

    /** Answers every question with the given index and shows nothing. */
    private static class AutoPrompt implements GameController.QuestionPrompt {
        final int answer;
        final List<AnswerResult> results = new ArrayList<>();

        AutoPrompt(int answer) {
            this.answer = answer;
        }

        @Override
        public int ask(Player player, Question question) {
            return answer;
        }

        @Override
        public void showResult(Player player, AnswerResult result) {
            results.add(result);
        }

        @Override
        public void showNoQuestion(Player player, Difficulty level) {
        }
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

    private final Player mor = new Player("Mor", PlayerColor.GREEN);
    private final Player noy = new Player("Noy", PlayerColor.YELLOW);

    private Game game(Difficulty level) {
        Game g = new Game(level, List.of(mor, noy), Clock.systemUTC(), new Random(1));
        g.start();
        return g;
    }

    private static GameController controller(GamePanel view) {
        GameController c = new GameController(view, () -> { }, r -> { });
        c.setStepDelay(0);
        return c;
    }

    private static Piece put(Player player, int number, int steps) {
        Piece piece = player.getPiece(number);
        piece.enterBoard();
        piece.moveTo(steps);
        return piece;
    }

    /** Puts a piece of {@code player} on the square at green's step {@code greenStep}. */
    private static Piece putOnGreenStep(Game g, Player player, int number, int greenStep) {
        Square square = g.getBoard().squareAt(PlayerColor.GREEN, greenStep);
        int steps = g.getBoard().getRoute(player.getColor()).indexOf(square);
        assertTrue(steps >= 0, "test setup: green step " + greenStep + " is on " + player.getColor() + "'s way");
        return put(player, number, steps);
    }

    /** A green step where green, coming from 3 plain squares back, can land on a lone yellow piece. */
    private static int captureSquare(Board b) {
        for (int t = 4; t < b.stepsToArrow(PlayerColor.GREEN); t++) {
            Square sq = b.squareAt(PlayerColor.GREEN, t);
            if (sq.isNormal() && b.getRoute(PlayerColor.YELLOW).contains(sq) && b.squareAt(PlayerColor.GREEN, t - 1).isNormal()
                    && b.squareAt(PlayerColor.GREEN, t - 2).isNormal() && b.squareAt(PlayerColor.GREEN, t - 3).isNormal()) {
                return t;
            }
        }
        throw new AssertionError("test setup: no plain square shared by green and yellow");
    }

    private static <T> T onEdt(Supplier<T> read) throws Exception {
        List<T> out = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> out.add(read.get()));
        return out.get(0);
    }

    // ---------------------------------------------------------------- dice

    // was one test, diceOfEveryLevel, covering all three levels; each level is its own test now (T3.11, Samir)

    @Test
    @DisplayName("Easy shows the step die only, and the roll text is just the step die")
    void diceOnEasy() {
        Game easy = game(Difficulty.EASY);
        easy.setDice(new StepOnlyDice(always(6, 4)));
        GamePanel e = new GamePanel();
        GameController ce = controller(e);
        try {
            ce.start(easy);
            assertFalse(e.isMultiplierShown(), "no multiplier die on Easy (FR-09)");
            ce.roll();
            assertEquals(4, e.getDieValue());
            assertEquals("Mor rolled 4", e.getRollText());
        } finally {
            ce.stop();
        }
    }

    @Test
    @DisplayName("Medium adds the Boost die, blank before the first roll, and shows what the roll is worth")
    void diceOnMedium() {
        Game medium = game(Difficulty.MEDIUM);
        medium.setDice(new BoostDice(always(6, 4), always(3, 3)));
        GamePanel m = new GamePanel();
        GameController cm = controller(m);
        try {
            cm.start(medium);
            assertTrue(m.isMultiplierShown());
            assertEquals("BOOST", m.getMultiplierName());
            assertEquals(0, m.getMultiplierValue(), "blank before the first roll");
            cm.roll();
            assertEquals(4, m.getDieValue(), "the step die");
            assertEquals(3, m.getMultiplierValue(), "the Boost die");
            assertEquals("Mor rolled 4 × (3 − 1) = 8 squares", m.getRollText(), "FR-09");
        } finally {
            cm.stop();
        }
    }

    @Test
    @DisplayName("Hard shows the UltraBoost die and what the roll is worth")
    void diceOnHard() {
        Game hard = game(Difficulty.HARD);
        hard.setDice(new UltraBoostDice(always(6, 5), always(6, 6)));
        GamePanel h = new GamePanel();
        GameController ch = controller(h);
        try {
            ch.start(hard);
            assertEquals("ULTRABOOST", h.getMultiplierName());
            ch.roll();
            assertEquals(5, h.getDieValue());
            assertEquals(6, h.getMultiplierValue(), "the UltraBoost die");
            assertEquals("Mor rolled 5 × (6 − 1) = 25 squares", h.getRollText());
        } finally {
            ch.stop();
        }
    }

    @Test
    @DisplayName("a 6 that can bring a piece out or move one on the board says the player chooses (FR-10)")
    void sixGivesAChoice() {
        Game g = game(Difficulty.EASY);
        g.setDice(new StepOnlyDice(always(6, 6)));
        int t = captureSquare(g.getBoard());
        put(mor, 1, t - 3);
        GamePanel view = new GamePanel();
        GameController c = controller(view);
        c.start(g);
        c.roll();
        assertEquals("Mor - Rolled a 6: bring a piece out, or move one", view.getTurnText());
        c.stop();
    }

    @Test
    @DisplayName("a turn lost to a double block says whose block it is, another lost turn says there was no move")
    void blockIsNamed() {
        Game g = game(Difficulty.EASY);
        g.setDice(new StepOnlyDice(always(6, 4)));
        GamePanel view = new GamePanel();
        GameController c = controller(view);
        try {
            c.start(g);
            c.roll();
            assertEquals("Mor - No move, turn passes", view.getTurnText());
            c.showTurn();
            put(mor, 1, 2);
            putOnGreenStep(g, noy, 1, 3);
            putOnGreenStep(g, noy, 2, 3);
            g.roll(noy);
            g.move(noy, g.getLegalMoves().stream().filter(m -> m.piece().getNumber() == 1).findFirst().orElseThrow());
            put(noy, 3, noy.getPiece(2).getSteps());
            c.showTurn();
            c.roll();
            assertEquals("Mor - Blocked by Noy, turn passes", view.getTurnText());
        } finally {
            c.stop();
        }
    }

    // ---------------------------------------------------------------- captures and answers

    @Test
    @DisplayName("a capture is announced once the moving piece has arrived, not while it is still walking")
    void captureAfterTheWalk() throws Exception {
        Game g = game(Difficulty.EASY);
        g.setDice(new StepOnlyDice(always(6, 3)));
        int t = captureSquare(g.getBoard());
        Piece mine = put(mor, 1, t - 3);
        Piece theirs = putOnGreenStep(g, noy, 1, t);
        RecordingPanel view = new RecordingPanel();
        GameController c = controller(view);
        c.start(g);
        c.setStepDelay(40);
        c.roll();
        c.pieceChosen(mine);
        assertTrue(theirs.isInCastle(), "the model captured at once");
        assertTrue(onEdt(() -> view.getBoardView().isAnimating()), "while the piece walks on screen");
        assertEquals("", onEdt(view::getNews), "the capture isn't told before the piece gets there");
        long end = System.currentTimeMillis() + 5_000;
        while (onEdt(() -> view.getBoardView().isAnimating()) && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertEquals("Mor captured Noy's piece", onEdt(view::getNews));
        assertEquals(List.of("Mor captured Noy's piece"), onEdt(() -> List.copyOf(view.captures)), "told exactly once");
        c.stop();
    }

    @Test
    @DisplayName("the captured piece stays on its square while the attacker walks there, then goes to its castle together with the news (CR-3)")
    void capturedPieceWaitsForTheAttacker() throws Exception {
        Game g = game(Difficulty.EASY);
        g.setDice(new StepOnlyDice(always(6, 3)));
        int t = captureSquare(g.getBoard());
        Piece mine = put(mor, 1, t - 3);
        Piece theirs = putOnGreenStep(g, noy, 1, t);
        Cell square = g.getBoard().cellAt(PlayerColor.GREEN, t);
        RecordingPanel view = new RecordingPanel();
        BoardView board = view.getBoardView();
        SwingUtilities.invokeAndWait(() -> board.setSize(640, 640));
        GameController c = controller(view);
        c.start(g);
        c.setStepDelay(60);
        c.roll();
        c.pieceChosen(mine);
        assertTrue(theirs.isInCastle(), "the model captured at once");
        assertTrue(onEdt(board::isAnimating), "while the attacker walks on screen");
        assertEquals(square, onEdt(() -> board.getKeptSquare(theirs)), "the captured piece is kept on its square");
        assertTrue(onEdt(() -> drawnIn(board, theirs, board.cellBounds(square))),
                "and it is drawn there, not in its castle");
        assertEquals("", onEdt(view::getNews), "no news yet");
        long end = System.currentTimeMillis() + 5_000;
        while (onEdt(board::isAnimating) && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertEquals("Mor captured Noy's piece", onEdt(view::getNews), "the news comes on arrival");
        assertNull(onEdt(() -> board.getKeptSquare(theirs)), "and the piece is let go at the same time");
        Point2D slot = onEdt(() -> board.castleSlot(PlayerColor.YELLOW, theirs.getNumber() - 1));
        assertTrue(onEdt(() -> board.pieceShapes().get(theirs).contains(slot)), "it is drawn in its castle now");
        assertTrue(onEdt(() -> drawnIn(board, mine, board.cellBounds(square))), "where the attacker now stands alone");
        c.stop();
    }

    @Test
    @DisplayName("leaving during the attacker's walk lets the kept piece go, so nothing is left drawn on the old square (CR-3)")
    void leavingDuringTheWalkLetsTheKeptPieceGo() throws Exception {
        Game g = game(Difficulty.EASY);
        g.setDice(new StepOnlyDice(always(6, 3)));
        int t = captureSquare(g.getBoard());
        Piece mine = put(mor, 1, t - 3);
        Piece theirs = putOnGreenStep(g, noy, 1, t);
        RecordingPanel view = new RecordingPanel();
        GameController c = controller(view);
        c.start(g);
        c.setStepDelay(200);
        c.roll();
        c.pieceChosen(mine);
        assertNotNull(onEdt(() -> view.getBoardView().getKeptSquare(theirs)), "test setup: kept during the walk");
        SwingUtilities.invokeAndWait(c::stop);
        assertNull(onEdt(() -> view.getBoardView().getKeptSquare(theirs)));
    }

    @Test
    @DisplayName("a capture made by an answer also keeps the captured piece on its square until the piece has walked there (CR-3)")
    void captureByAnswerWaitsForTheWalk() {
        QuestionSetup s = questionSetup(true);
        Cell square = s.game().getBoard().cellAt(PlayerColor.GREEN, s.q() + s.steps());
        RecordingPanel view = new RecordingPanel();
        GameController c = controller(view);
        List<Cell> keptBeforeTheWalk = new ArrayList<>();
        AutoPrompt prompt = new AutoPrompt(2) {
            @Override
            public void showResult(Player player, AnswerResult result) {
                super.showResult(player, result);
                // the answer is known and the capture made in the model; the piece has not walked yet
                keptBeforeTheWalk.add(view.getBoardView().getKeptSquare(s.theirs()));
            }
        };
        c.setQuestionPrompt(prompt);
        c.start(s.game());
        c.roll();
        c.pieceChosen(s.mine());
        assertTrue(s.theirs().isInCastle(), "test setup: the right answer captured");
        assertEquals(List.of(square), keptBeforeTheWalk, "kept on the square the answer walks to");
        assertNull(view.getBoardView().getKeptSquare(s.theirs()), "let go once the walk is over");
        assertEquals(List.of("Mor captured Noy's piece"), view.captures);
        c.stop();
    }

    /** True if the piece is drawn with its centre inside {@code area}. */
    private static boolean drawnIn(BoardView board, Piece piece, Rectangle2D area) {
        Ellipse2D shape = board.pieceShapes().get(piece);
        return shape != null && area.contains(shape.getCenterX(), shape.getCenterY());
    }

    /**
     * A Medium game where green lands on a question square whose answer, right or wrong, ends on a plain square, so
     * one answer settles the turn; with {@code victim}, a lone yellow piece waits where a right answer lands.
     */
    private record QuestionSetup(Game game, Piece mine, Piece theirs, int q, int steps) { }

    private QuestionSetup questionSetup(boolean victim) {
        for (int seed = 1; seed <= 50; seed++) {
            Game g = new Game(Difficulty.MEDIUM, List.of(mor, noy), Clock.systemUTC(), new Random(seed));
            g.start();
            g.setDice(new BoostDice(always(6, 2), always(3, 2)));
            Board b = g.getBoard();
            for (int s = 4; s < b.stepsToArrow(PlayerColor.GREEN) - 4; s++) {
                Square sq = b.squareAt(PlayerColor.GREEN, s);
                if (sq.getType() != SquareType.QUESTION) {
                    continue;
                }
                int n = Game.questionSteps(sq.getQuestionLevel());
                Square ahead = b.squareAt(PlayerColor.GREEN, s + n);
                Square back = b.squareAt(PlayerColor.GREEN, s - n);
                boolean approach = b.squareAt(PlayerColor.GREEN, s - 1).isNormal()
                        && b.squareAt(PlayerColor.GREEN, s - 2).isNormal();
                boolean fits = victim ? ahead.isNormal() && b.getRoute(PlayerColor.YELLOW).contains(ahead)
                        : ahead.isNormal() && back.isNormal() && s - n != s - 2;
                if (approach && fits) {
                    g.useQuestions(List.of(new Question(1, "Which?", sq.getQuestionLevel(), List.of("a", "b", "c", "d"), 2)));
                    Piece mine = put(mor, 1, s - 2);
                    Piece theirs = victim ? putOnGreenStep(g, noy, 1, s + n) : null;
                    return new QuestionSetup(g, mine, theirs, s, n);
                }
            }
        }
        throw new AssertionError("test setup: no Medium board with a fitting question square");
    }

    @Test
    @DisplayName("a capture made by a question square's answer is announced too (FR-29)")
    void captureByAnswer() {
        QuestionSetup s = questionSetup(true);
        RecordingPanel view = new RecordingPanel();
        GameController c = controller(view);
        AutoPrompt prompt = new AutoPrompt(2);
        c.setQuestionPrompt(prompt);
        c.start(s.game());
        c.roll();
        c.pieceChosen(s.mine());
        assertTrue(prompt.results.get(0).correct());
        assertEquals(s.q() + s.steps(), s.mine().getSteps());
        assertTrue(s.theirs().isInCastle());
        assertEquals(List.of("Mor answered right, " + s.steps() + (s.steps() == 1 ? " square" : " squares") + " forward"),
                view.answers, "the answer is told first");
        assertEquals(List.of("Mor captured Noy's piece"), view.captures, "then the capture it caused");
        assertEquals("Mor captured Noy's piece", view.getNews(), "the capture is what stays on screen");
        c.stop();
    }

    @Test
    @DisplayName("a wrong answer is told with how far the piece went back")
    void wrongAnswerNews() {
        QuestionSetup s = questionSetup(false);
        RecordingPanel view = new RecordingPanel();
        GameController c = controller(view);
        AutoPrompt prompt = new AutoPrompt(0);
        c.setQuestionPrompt(prompt);
        c.start(s.game());
        c.roll();
        c.pieceChosen(s.mine());
        assertEquals(1, prompt.results.size(), "test setup: one question, no chain");
        String expected = "Mor answered wrong, " + s.steps() + (s.steps() == 1 ? " square" : " squares") + " back";
        assertEquals(List.of(expected), view.answers);
        assertEquals(expected, view.getNews());
        assertTrue(view.captures.isEmpty());
        c.roll();
        assertEquals("", view.getNews(), "the next roll clears it");
        c.stop();
    }

    // ---------------------------------------------------------------- lifecycle and threads

    @Test
    @DisplayName("the controller listens to the game on screen only, and only once; stop() lets go")
    void listenerLifecycle() {
        Game first = game(Difficulty.EASY);
        first.setDice(new StepOnlyDice(always(6, 4)));
        GamePanel view = new GamePanel();
        GameController c = controller(view);
        c.start(first);
        assertEquals(1, first.getListeners().size());
        c.start(first);
        assertEquals(1, first.getListeners().size(), "starting the same game again doesn't add a second listener");

        Game second = new Game(Difficulty.EASY, List.of(new Player("Safa", PlayerColor.BLUE), new Player("Dana", PlayerColor.RED)),
                Clock.systemUTC(), new Random(2));
        second.start();
        second.setDice(new StepOnlyDice(always(6, 5)));
        c.start(second);
        assertEquals(0, first.getListeners().size(), "a new game replaces the old one");
        assertEquals(1, second.getListeners().size());
        first.roll(first.getCurrentPlayer());
        assertEquals(0, view.getDieValue(), "the old game's roll isn't shown");

        c.stop();
        assertEquals(0, second.getListeners().size(), "leaving the game stops listening");
        second.roll(second.getCurrentPlayer());
        assertEquals(0, view.getDieValue(), "nothing is shown after leaving");
    }

    @Test
    @DisplayName("the controller changes the screen on the event dispatch thread, also when the game is played from another thread")
    void swingOnTheEventThread() throws Exception {
        assertFalse(SwingUtilities.isEventDispatchThread(), "the test itself runs off the event thread");
        Game g = game(Difficulty.EASY);
        g.setDice(new StepOnlyDice(always(6, 3)));
        int t = captureSquare(g.getBoard());
        Piece mine = put(mor, 1, t - 3);
        putOnGreenStep(g, noy, 1, t);
        RecordingPanel view = new RecordingPanel();
        GameController c = controller(view);
        c.start(g);
        c.roll();
        c.pieceChosen(mine);
        List<Boolean> threads = onEdt(() -> List.copyOf(view.onEdt));
        assertEquals(2, threads.size(), "the dice and the capture");
        assertTrue(threads.stream().allMatch(b -> b), threads.toString());
        c.stop();
    }

    @Test
    @DisplayName("after game over the controller stays registered on the finished game until the next start() or stop() (T2.10, FR-39)")
    void listenerAfterGameOver() throws Exception {
        Game g = game(Difficulty.EASY);
        g.setDice(new StepOnlyDice(always(6, 6)));
        int finish = g.getBoard().stepsToFinish(PlayerColor.GREEN);
        for (int i = 2; i <= 4; i++) {
            put(mor, i, finish).reachHome();
        }
        Piece last = put(mor, 1, finish - 6);
        List<GameResult> results = new ArrayList<>();
        GameController c = new GameController(new GamePanel(), () -> { }, results::add);
        c.setStepDelay(0);
        c.start(g);
        c.roll();
        c.pieceChosen(last);
        assertTrue(g.isOver(), "test setup: Mor's last piece got home and the game is over");
        SwingUtilities.invokeAndWait(c::afterPause);
        assertEquals(1, results.size(), "the result was sent");
        assertEquals(1, g.getListeners().size(), "today the controller still listens to the finished game");

        Game next = new Game(Difficulty.EASY, List.of(new Player("Safa", PlayerColor.BLUE), new Player("Dana", PlayerColor.RED)),
                Clock.systemUTC(), new Random(2));
        next.start();
        c.start(next);
        assertEquals(0, g.getListeners().size(), "the next start() lets go of the finished game");
        assertEquals(1, next.getListeners().size());
        c.stop();
        assertEquals(0, next.getListeners().size(), "and stop() lets go of the game on screen");
    }
}
