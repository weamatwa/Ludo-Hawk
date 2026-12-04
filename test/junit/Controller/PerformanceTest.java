package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AnswerResult;
import Model.BuiltInQuestions;
import Model.Difficulty;
import Model.Game;
import Model.Move;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionBankFile;
import View.GamePanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * SRS §3.3 performance targets, measured the way the SRS says, without animation time or waiting for the player.
 * <ul>
 * <li>NFR-01: choosing a piece or confirming an answer updates the board within 1 s for at least 95 % of the actions,
 * in a Hard game with four players (the SRS measures 100 actions).</li>
 * <li>NFR-02: a new board is ready within 3 s of confirming the settings (the SRS measures 20 boards per level).</li>
 * </ul>
 * The real model and game controller run on the event dispatch thread with a real game screen, walks set to jump
 * (step delay 0) and questions answered at once. The limits are the SRS limits, not tighter ones: on a normal PC an
 * action takes well under a millisecond and a board well under a second, so a slow or busy test machine still passes,
 * while a real slowdown (an action that takes a second) fails.
 */
@DisplayName("Performance targets (NFR-01, NFR-02)")
class PerformanceTest {

    /** NFR-01: at least this many actions are measured; the SRS asks for 100. */
    private static final int ACTIONS = 300;
    private static final long ACTION_LIMIT_NS = 1_000_000_000L;
    /** NFR-02: boards created per level, as in the SRS. */
    private static final int BOARDS = 20;
    private static final long BOARD_LIMIT_NS = 3_000_000_000L;

    private static List<Player> fourPlayers() {
        return List.of(new Player("Ann", PlayerColor.GREEN), new Player("Ben", PlayerColor.YELLOW),
                new Player("Dana", PlayerColor.BLUE), new Player("Eli", PlayerColor.RED));
    }

    /** Answers right or wrong at random (seeded) and shows nothing. */
    private static class QuickPrompt implements GameController.QuestionPrompt {
        private final Random random;
        int asked;

        QuickPrompt(Random random) {
            this.random = random;
        }

        @Override
        public int ask(Player player, Question question) {
            asked++;
            return random.nextInt(Question.ANSWERS);
        }

        @Override
        public void showResult(Player player, AnswerResult result) {
        }

        @Override
        public void showNoQuestion(Player player, Difficulty level) {
        }
    }

    @Test
    @DisplayName("NFR-01: in Hard games with four players, at least 95 % of 300+ piece choices and answers update the board within 1 s")
    void actionsUpdateWithinOneSecond() throws Exception {
        List<Long> times = new ArrayList<>();
        int[] questions = {0};
        for (int seed = 1; times.size() < ACTIONS && seed <= 50; seed++) {
            int s = seed;
            SwingUtilities.invokeAndWait(() -> questions[0] += playHard(s, times));
        }
        assertTrue(times.size() >= ACTIONS, "test setup: " + times.size() + " actions measured");
        assertTrue(questions[0] > 0, "test setup: some actions confirmed an answer");
        long fast = times.stream().filter(t -> t <= ACTION_LIMIT_NS).count();
        long slowest = times.stream().mapToLong(Long::longValue).max().orElse(0);
        assertTrue(fast * 100 >= 95L * times.size(), fast + " of " + times.size()
                + " actions within 1 s (slowest " + slowest / 1_000_000 + " ms); NFR-01 needs 95 %");
    }

    /**
     * Plays one seeded Hard game of four players through the controller, as the players would, and adds the time of
     * every piece choice (with the question it may ask, answered at once) to {@code times}.
     *
     * @return how many questions were answered
     */
    private static int playHard(int seed, List<Long> times) {
        Random random = new Random(seed);
        Game game = new Game(Difficulty.HARD, fourPlayers(), Clock.systemUTC(), new Random(seed));
        game.start();
        game.useQuestions(BuiltInQuestions.all());
        GameController c = new GameController(new GamePanel(), () -> { }, r -> { });
        c.setStepDelay(0);
        QuickPrompt prompt = new QuickPrompt(random);
        c.setQuestionPrompt(prompt);
        c.start(game);
        try {
            for (int turn = 0; turn < 5_000 && !game.isOver() && times.size() < ACTIONS; turn++) {
                Player player = game.getCurrentPlayer();
                if (game.canMove(player)) {
                    List<Move> moves = game.getLegalMoves();
                    Move move = moves.get(random.nextInt(moves.size()));
                    long start = System.nanoTime();
                    c.pieceChosen(move.piece());
                    times.add(System.nanoTime() - start);
                } else {
                    c.afterPause(); // the message before the next turn, without waiting for its timer
                    if (game.canRoll(game.getCurrentPlayer())) {
                        c.roll();
                    }
                }
            }
        } finally {
            c.stop();
        }
        return prompt.asked;
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Difficulty.class)
    @DisplayName("NFR-02: from confirmed settings to a laid out and drawn game screen within 3 s, 20 times per level")
    void boardReadyWithinThreeSeconds(Difficulty level, @TempDir Path dir) throws Exception {
        QuestionBankFile bank = new QuestionBankFile(dir.resolve("questions.csv"));
        bank.createIfMissing(BuiltInQuestions.all());
        List<Long> times = new ArrayList<>();
        for (int i = 0; i < BOARDS; i++) {
            SwingUtilities.invokeAndWait(() -> times.add(timeToReady(level, bank)));
        }
        assertEquals(BOARDS, times.size());
        long slowest = times.stream().mapToLong(Long::longValue).max().orElse(0);
        assertTrue(slowest <= BOARD_LIMIT_NS, level + ": slowest board took " + slowest / 1_000_000
                + " ms; NFR-02 allows 3,000 ms");
    }

    /**
     * What the app does after Start (SetupController, AppController.gameReady): builds and starts the game with a new
     * board, reads the question bank, shows the game on a new screen, then lays it out at 1366x705 (a maximised window
     * on a 1366x768 screen) and draws it once.
     */
    private static long timeToReady(Difficulty level, QuestionBankFile bank) {
        long start = System.nanoTime();
        Game game = new Game(level, fourPlayers());
        game.start();
        game.useQuestions(bank.load().records());
        GamePanel panel = new GamePanel();
        GameController c = new GameController(panel, () -> { }, r -> { });
        c.start(game);
        panel.setSize(1366, 705);
        layoutAll(panel);
        BufferedImage image = new BufferedImage(1366, 705, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            panel.paint(g);
        } finally {
            g.dispose();
        }
        long time = System.nanoTime() - start;
        c.stop();
        return time;
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container k) {
                layoutAll(k);
            }
        }
    }
}
