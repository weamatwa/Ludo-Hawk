package Controller;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.AnswerResult;
import Model.Board;
import Model.BoostDice;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.HistoryFile;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionBankFile;
import Model.SquareType;
import Model.TurnOutcome;
import View.GamePanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import javax.swing.JTextField;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.8 in the game screen's controller: a move onto a question square asks the question, the answer moves the piece,
 * and the turn carries on. The dialogs are replaced by a prompt that answers by itself and records what it was shown.
 */
class QuestionFlowTest {

    /** One question per level; answer index 2 is correct. */
    private static final List<Question> BANK = List.of(
            new Question(1, "Easy one", Difficulty.EASY, List.of("a", "b", "c", "d"), 2),
            new Question(2, "Medium one", Difficulty.MEDIUM, List.of("a", "b", "c", "d"), 2),
            new Question(3, "Hard one", Difficulty.HARD, List.of("a", "b", "c", "d"), 2));

    /** Answers with the given indexes in turn and keeps what the screen would have shown. */
    private static class ScriptedPrompt implements GameController.QuestionPrompt {
        final List<Integer> answers;
        final List<Question> asked = new ArrayList<>();
        final List<AnswerResult> results = new ArrayList<>();
        final List<Difficulty> missing = new ArrayList<>();

        ScriptedPrompt(Integer... answers) {
            this.answers = new ArrayList<>(List.of(answers));
        }

        @Override
        public int ask(Player player, Question question) {
            asked.add(question);
            return answers.remove(0);
        }

        @Override
        public void showResult(Player player, AnswerResult result) {
            results.add(result);
        }

        @Override
        public void showNoQuestion(Player player, Difficulty level) {
            missing.add(level);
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

    private record Setup(Game game, GameController controller, GamePanel view, ScriptedPrompt prompt, Piece piece, int q) { }

    /**
     * A Medium game, green first. Green's piece 1 stands 2 squares before a medium or hard question square, and the
     * dice always roll 2 x (Boost 2 - 1) = 2 steps. The square is picked so that neither a right nor a wrong answer
     * lands on another question square, so one answer settles the turn.
     */
    private static Setup medium(List<Question> bank, ScriptedPrompt prompt) {
        Game g = new Game(Difficulty.MEDIUM, List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW)),
                Clock.systemUTC(), new Random(4));
        g.start();
        g.useQuestions(bank);
        g.setDice(new BoostDice(always(6, 2), always(3, 2)));
        Board b = g.getBoard();
        int q = -1;
        for (int step = 4; step < b.stepsToArrow(PlayerColor.GREEN) - 3 && q < 0; step++) {
            Model.Square sq = b.squareAt(PlayerColor.GREEN, step);
            if (sq.getType() != SquareType.QUESTION || sq.getQuestionLevel() == Difficulty.EASY) {
                continue;
            }
            int steps = Game.questionSteps(sq.getQuestionLevel());
            if (b.squareAt(PlayerColor.GREEN, step + steps).getType() != SquareType.QUESTION
                    && b.squareAt(PlayerColor.GREEN, step - steps).getType() != SquareType.QUESTION) {
                q = step;
            }
        }
        assertTrue(q > 0, "test setup: the seeded board has a medium or hard question square with no chain");
        Piece piece = g.getPlayers().get(0).getPiece(1);
        piece.enterBoard();
        piece.moveTo(q - 2);
        GamePanel view = new GamePanel();
        GameController gc = new GameController(view, () -> { }, r -> { });
        gc.setStepDelay(0);
        gc.setQuestionPrompt(prompt);
        gc.start(g);
        return new Setup(g, gc, view, prompt, piece, q);
    }

    @Test
    @DisplayName("roll, pick the piece, land on a question square: the question of the square's level is asked and a right answer moves it on")
    void rightAnswer() {
        Setup s = medium(BANK, new ScriptedPrompt(2));
        Player mor = s.game().getPlayers().get(0);
        Difficulty level = s.game().getBoard().squareAt(PlayerColor.GREEN, s.q()).getQuestionLevel();
        int steps = Game.questionSteps(level);
        s.controller().roll();
        s.controller().pieceChosen(s.piece());
        assertEquals(1, s.prompt().asked.size(), "one question, no chain");
        assertEquals(level, s.prompt().asked.get(0).level());
        assertEquals(1, s.prompt().results.size());
        AnswerResult r = s.prompt().results.get(0);
        assertTrue(r.correct());
        assertEquals(steps, r.steps());
        assertEquals(new Model.Move(s.piece(), s.q(), s.q() + steps), r.move());
        assertEquals(s.q() + steps, s.piece().getSteps());
        assertEquals(TurnOutcome.MOVED, s.game().getOutcome());
        assertFalse(s.game().getCurrentPlayer() == mor, "a roll of 2 passes the turn after the answer");
        assertTrue(s.view().isRollEnabled());
        assertTrue(s.view().getTurnText().startsWith("Noy - Roll the die"), s.view().getTurnText());
    }

    @Test
    @DisplayName("a wrong answer moves the piece back and the next player rolls")
    void wrongAnswer() {
        Setup s = medium(BANK, new ScriptedPrompt(0));
        Player mor = s.game().getPlayers().get(0);
        Difficulty level = s.game().getBoard().squareAt(PlayerColor.GREEN, s.q()).getQuestionLevel();
        int steps = Game.questionSteps(level);
        s.controller().roll();
        s.controller().pieceChosen(s.piece());
        assertEquals(1, s.prompt().asked.size(), "one question, no chain");
        AnswerResult r = s.prompt().results.get(0);
        assertFalse(r.correct());
        assertEquals(new Model.Move(s.piece(), s.q(), s.q() - steps), r.move());
        assertEquals(s.q() - steps, s.piece().getSteps());
        assertFalse(s.game().canAnswer(mor));
        assertEquals(TurnOutcome.MOVED, s.game().getOutcome());
        assertFalse(s.game().getCurrentPlayer() == mor);
        assertTrue(s.view().isRollEnabled());
        assertTrue(s.view().getTurnText().startsWith("Noy - Roll the die"), s.view().getTurnText());
    }

    @Test
    @DisplayName("the answer's walk is animated in its own direction: back for a wrong answer, forward for a right one")
    void animationDirection() {
        for (int answer : new int[] {0, 2}) {
            GameController[] gc = new GameController[1];
            ScriptedPrompt prompt = new ScriptedPrompt(answer) {
                @Override
                public void showResult(Player player, AnswerResult result) {
                    super.showResult(player, result);
                    gc[0].setStepDelay(60_000);   // hold the walk on its first square
                }
            };
            Setup s = medium(BANK, prompt);
            gc[0] = s.controller();
            s.controller().roll();
            s.controller().pieceChosen(s.piece());
            View.BoardView bv = s.view().getBoardView();
            bv.setSize(760, 760);
            assertTrue(bv.isAnimating(), "a walk of 2 or 3 squares is animated");
            java.awt.geom.Ellipse2D shape = bv.pieceShapes().get(s.piece());
            int firstStep = answer == 2 ? s.q() + 1 : s.q() - 1;
            assertTrue(bv.cellBounds(s.game().getBoard().cellAt(PlayerColor.GREEN, firstStep))
                    .contains(shape.getCenterX(), shape.getCenterY()),
                    (answer == 2 ? "right" : "wrong") + " answer: the walk starts on step " + firstStep);
            bv.animateMove(s.piece(), List.of(), 0, () -> { });
            s.controller().stop();
        }
    }

    @Test
    @DisplayName("no question of the level in the bank: the screen shows the error, the piece stays, and the game goes on (FR-32)")
    void noQuestion() {
        Setup s = medium(List.of(), new ScriptedPrompt());
        Difficulty level = s.game().getBoard().squareAt(PlayerColor.GREEN, s.q()).getQuestionLevel();
        s.controller().roll();
        s.controller().pieceChosen(s.piece());
        assertEquals(List.of(level), s.prompt().missing);
        assertTrue(s.prompt().asked.isEmpty());
        assertEquals(s.q(), s.piece().getSteps());
        assertTrue(s.view().isRollEnabled());
        assertTrue(s.view().getTurnText().startsWith("Noy"));
    }

    @Test
    @DisplayName("while the question is open the Roll button is off")
    void rollOffWhileAsking() {
        Setup[] holder = new Setup[1];
        boolean[] rollWasOn = {true};
        ScriptedPrompt prompt = new ScriptedPrompt(2, 2, 2, 2) {
            @Override
            public int ask(Player player, Question question) {
                rollWasOn[0] = holder[0].view().isRollEnabled();
                return super.ask(player, question);
            }
        };
        holder[0] = medium(BANK, prompt);
        holder[0].controller().roll();
        holder[0].controller().pieceChosen(holder[0].piece());
        assertFalse(rollWasOn[0]);
        assertFalse(prompt.asked.isEmpty());
    }

    @Test
    @DisplayName("each new game reads questions.csv again, so a change reaches the next game (answer 53)")
    void appLoadsTheBankForEveryGame(@TempDir Path dir) throws Exception {
        QuestionBankFile file = new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME));
        file.add(Question.draft("First", Difficulty.EASY, List.of("a", "b", "c", "d"), 0));
        AppController app = new AppController(new HistoryFile(dir.resolve("history.csv")),
                new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))), file);
        Game first = start(app);
        assertEquals(List.of("First"), first.getQuestions().stream().map(Question::text).toList());
        file.add(Question.draft("Second", Difficulty.HARD, List.of("a", "b", "c", "d"), 3));
        assertEquals(1, first.getQuestions().size(), "the running game keeps its questions");
        app.gameController().stop();
        Game second = start(app);
        assertEquals(List.of("First", "Second"), second.getQuestions().stream().map(Question::text).toList());
        app.gameController().stop();
    }

    /*
     * Changed by T2.7. Until T2.7 a missing questions.csv stayed missing and the game had no questions. The team
     * decision recorded for T2.7 is that a missing questions.csv is created from the built-in questions, so the jar works
     * on its own on any computer. The test now checks that the file is created with exactly those questions and that the
     * game asks from them, with no warning.
     */
    @Test
    @DisplayName("no questions.csv: it is created with the built-in questions and the game asks from them (T2.7)")
    void appWithoutBankFile(@TempDir Path dir) throws Exception {
        Path f = dir.resolve(QuestionBankFile.FILE_NAME);
        AppController app = app(dir, f);
        List<String> warnings = new ArrayList<>();
        app.onQuestionFileWarning(warnings::add);
        Game g = start(app);
        assertSame(g, app.gameController().getGame());
        app.gameController().stop();
        assertEquals(Model.BuiltInQuestions.all(), g.getQuestions());
        assertTrue(Files.isRegularFile(f), "questions.csv was created next to the game");
        Model.CsvFileStore.Rows<Question> rows = new QuestionBankFile(f).load();
        assertEquals(Model.BuiltInQuestions.all(), rows.records());
        assertEquals(0, rows.skippedRows());
        assertNull(rows.error());
        assertEquals(List.of(), warnings);
        try (var leftovers = Files.list(dir)) {
            assertTrue(leftovers.noneMatch(p -> p.getFileName().toString().endsWith(".tmp")), "no temporary file is left");
        }
    }

    @Test
    @DisplayName("a questions.csv that the admin emptied, or that is damaged, is never replaced by the built-in questions")
    void existingFileIsNeverReplaced(@TempDir Path dir) throws Exception {
        Path f = dir.resolve(QuestionBankFile.FILE_NAME);
        Files.write(f, HEADER.getBytes(StandardCharsets.UTF_8));
        AppController app = app(dir, f);
        List<String> warnings = new ArrayList<>();
        app.onQuestionFileWarning(warnings::add);
        Game g = start(app);
        assertTrue(g.getQuestions().isEmpty(), "a header-only file stays the bank, so there are no questions");
        assertArrayEquals(HEADER.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(f));
        assertEquals(1, warnings.size(), "since PK-6 the empty bank is warned about");
    }

    /** PK-6: an empty questions.csv used to give a game without questions and no warning. */
    @Test
    @DisplayName("an empty questions.csv (0 bytes, or only the header) is warned about and left exactly as it is")
    void emptyFileWarns(@TempDir Path dir) throws Exception {
        for (String content : List.of("", HEADER, "\uFEFF" + HEADER + "\n\n")) {
            List<String> warnings = warningsFor(dir.resolve("case" + content.length()), content.getBytes(StandardCharsets.UTF_8));
            assertEquals(1, warnings.size(), "content " + content.length() + " chars");
            assertTrue(warnings.get(0).startsWith("The question file has no questions in it"), warnings.get(0));
            assertTrue(warnings.get(0).contains("left as it is"), warnings.get(0));
        }
        assertNull(AppController.questionFileWarning(new Model.CsvFileStore.Rows<>(BANK.subList(0, 1), List.of(), null)),
                "one question is a bank: question squares of the other levels say so themselves (FR-32)");
    }

    @Test
    @DisplayName("questions.csv missing and its folder missing too, so it can't be created: a warning says so and the game still starts")
    void cannotCreateWarns(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("no-such-folder").resolve(QuestionBankFile.FILE_NAME);
        AppController app = app(dir, f);
        List<String> warnings = new ArrayList<>();
        app.onQuestionFileWarning(warnings::add);
        Game g = start(app);
        app.gameController().stop();
        assertTrue(g.getQuestions().isEmpty());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).startsWith("The question file questions.csv was missing and couldn't be created"),
                warnings.get(0));
        assertTrue(warnings.get(0).endsWith("Question squares won't ask any questions in this game."), warnings.get(0));
        assertFalse(Files.exists(f.getParent()), "nothing is created");
    }

    private static final String HEADER = "id,level,question,answer_1,answer_2,answer_3,answer_4,correct_answer\n";

    private static AppController app(Path dir, Path questions) {
        return new AppController(new HistoryFile(dir.resolve("history.csv")),
                new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))), new QuestionBankFile(questions));
    }

    /** Starts a game with this questions.csv and returns the warnings shown, checking the file wasn't changed. */
    private static List<String> warningsFor(Path dir, byte[] content) throws Exception {
        Files.createDirectories(dir);
        Path f = dir.resolve(QuestionBankFile.FILE_NAME);
        if (content != null) {
            Files.write(f, content);
        }
        AppController app = app(dir, f);
        List<String> warnings = new ArrayList<>();
        app.onQuestionFileWarning(warnings::add);
        start(app);
        app.gameController().stop();
        if (content != null) {
            assertArrayEquals(content, Files.readAllBytes(f), "the question file is never changed");
        } else {
            // changed by T2.7: a missing questions.csv is now created from the built-in questions (team decision)
            assertEquals(Model.BuiltInQuestions.all(), new QuestionBankFile(f).load().records(),
                    "a missing question file is created with the built-in questions");
        }
        return warnings;
    }

    @Test
    @DisplayName("only the empty and header-only banks warn when all files can be read")
    void warningForEmptyBankOnly(@TempDir Path dir) throws Exception {
        assertEquals(List.of(), warningsFor(dir.resolve("missing"), null));
        assertEquals(1, warningsFor(dir.resolve("empty"), new byte[0]).size());
        assertEquals(1, warningsFor(dir.resolve("header"), HEADER.getBytes(StandardCharsets.UTF_8)).size());
        assertEquals(List.of(), warningsFor(dir.resolve("valid"),
                (HEADER + "1,easy,Q,a,b,c,d,1\n").getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("a questions.csv with the wrong header is reported as unreadable, not as an empty bank (NFR-04)")
    void wrongHeaderWarns(@TempDir Path dir) throws Exception {
        List<String> w = warningsFor(dir, "foo,bar\n1,easy,Q,a,b,c,d,1\n".getBytes(StandardCharsets.UTF_8));
        assertEquals(1, w.size());
        assertTrue(w.get(0).contains("first line isn't the expected header"), w.get(0));
        assertTrue(w.get(0).endsWith("Question squares won't ask any questions in this game."), w.get(0));
    }

    @Test
    @DisplayName("a questions.csv that isn't UTF-8 is reported with the advice to save it as CSV UTF-8 (NFR-04)")
    void notUtf8Warns(@TempDir Path dir) throws Exception {
        List<String> w = warningsFor(dir, (HEADER + "1,easy,Caf\u00e9,a,b,c,d,1\n").getBytes(StandardCharsets.ISO_8859_1));
        assertEquals(1, w.size());
        assertTrue(w.get(0).contains("isn't saved as UTF-8"), w.get(0));
        assertTrue(w.get(0).contains("CSV UTF-8"), w.get(0));
        assertTrue(w.get(0).endsWith("Question squares won't ask any questions in this game."), w.get(0));
    }

    @Test
    @DisplayName("a questions.csv that can't be opened at all is reported (NFR-04)")
    void unreadableWarns(@TempDir Path dir) throws Exception {
        Path f = dir.resolve(QuestionBankFile.FILE_NAME);
        Files.createDirectories(f);
        AppController app = app(dir, f);
        List<String> warnings = new ArrayList<>();
        app.onQuestionFileWarning(warnings::add);
        Game g = start(app);
        app.gameController().stop();
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).startsWith("Couldn't read the question file"), warnings.get(0));
        assertTrue(g.getQuestions().isEmpty());
        assertTrue(Files.isDirectory(f), "left as it was");
    }

    @Test
    @DisplayName("bad rows: the good questions are used, the skipped lines are named, and a fixed file stops the warning")
    void badRowsWarn(@TempDir Path dir) throws Exception {
        byte[] content = (HEADER + "1,easy,Q1,a,b,c,d,1\n2,medium,broken row\n3,hard,Q3,a,b,c,d,9\n4,hard,Q4,a,b,c,d,2\n")
                .getBytes(StandardCharsets.UTF_8);
        Path f = dir.resolve(QuestionBankFile.FILE_NAME);
        Files.write(f, content);
        AppController app = app(dir, f);
        List<String> warnings = new ArrayList<>();
        app.onQuestionFileWarning(warnings::add);
        Game g = start(app);
        app.gameController().stop();
        assertEquals(List.of("Q1", "Q4"), g.getQuestions().stream().map(Question::text).toList());
        assertEquals(List.of("Lines 3, 4 of the question file couldn't be read, so those questions were left out of this game."
                + "\nThe other 2 questions are used."), warnings);
        assertArrayEquals(content, Files.readAllBytes(f), "the file is never repaired or rewritten");

        Files.write(f, (HEADER + "1,easy,Q1,a,b,c,d,1\n").getBytes(StandardCharsets.UTF_8));
        warnings.clear();
        start(app);
        app.gameController().stop();
        assertEquals(List.of(), warnings, "once the file is fixed the next game starts without a warning");
    }

    @Test
    @DisplayName("the warning text for one skipped line, and none when everything was read")
    void warningWording() {
        assertEquals("Line 5 of the question file couldn't be read, so that question was left out of this game.\n"
                + "The other 1 question is used.",
                AppController.questionFileWarning(new Model.CsvFileStore.Rows<>(List.of(BANK.get(0)), List.of(5), null)));
        assertNull(AppController.questionFileWarning(new Model.CsvFileStore.Rows<>(BANK, List.of(), null)));
    }

    @Test
    @DisplayName("the real question dialog: Confirm with nothing picked, or closing the window with an answer picked, doesn't answer")
    void dialogNeedsConfirm() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a screen");
        GamePanel panel = new GamePanel();
        Question q = BANK.get(1);
        int[] result = {-99};
        List<String> seen = new ArrayList<>();
        Thread driver = new Thread(() -> {
            try {
                JDialog first = nextDialog(null);
                SwingUtilities.invokeAndWait(() -> {
                    radios(first);
                    button(first, "Confirm").doClick();
                });
                JDialog second = nextDialog(first);
                SwingUtilities.invokeAndWait(() -> {
                    seen.add(levelText(second));
                    radios(second).get(3).setSelected(true);
                    second.dispatchEvent(new WindowEvent(second, WindowEvent.WINDOW_CLOSING));
                });
                JDialog third = nextDialog(second);
                SwingUtilities.invokeAndWait(() -> {
                    seen.add(levelText(third));
                    radios(third).get(1).setSelected(true);
                    button(third, "Confirm").doClick();
                });
            } catch (Exception | AssertionError e) {
                seen.add("driver failed: " + e);
            }
        });
        driver.setDaemon(true);
        driver.start();
        SwingUtilities.invokeAndWait(() -> result[0] = panel.askQuestion("Mor", q));
        driver.join(10_000);
        assertEquals(1, result[0], "only the answer confirmed with the button counts, not the one picked before closing");
        assertEquals(2, seen.size(), seen.toString());
        assertTrue(seen.get(0).endsWith("pick an answer first"), seen.get(0));
        assertTrue(seen.get(1).endsWith("pick an answer and press Confirm"), seen.get(1));
    }

    private static JDialog nextDialog(JDialog previous) throws Exception {
        long end = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < end) {
            JDialog[] found = new JDialog[1];
            SwingUtilities.invokeAndWait(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog d && d.isShowing() && d != previous) {
                        found[0] = d;
                    }
                }
            });
            if (found[0] != null) {
                return found[0];
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no dialog showed up");
    }

    private static AbstractButton button(JDialog d, String text) {
        List<AbstractButton> bs = new ArrayList<>();
        collect(d.getContentPane(), AbstractButton.class, bs);
        return bs.stream().filter(x -> text.equals(x.getText())).findFirst().orElseThrow();
    }

    private static List<JRadioButton> radios(JDialog d) {
        List<JRadioButton> rs = new ArrayList<>();
        collect(d.getContentPane(), JRadioButton.class, rs);
        if (rs.size() != 4) {
            throw new AssertionError("four answers to pick from, got " + rs.size());
        }
        return rs;
    }

    private static String levelText(JDialog d) {
        List<JLabel> labels = new ArrayList<>();
        collect(d.getContentPane(), JLabel.class, labels);
        return labels.stream().map(JLabel::getText).filter(t -> t != null && t.contains("question for")).findFirst().orElse("");
    }

    /** Fills in two players on the real setup screen and presses Start Game. */
    private static Game start(AppController app) {
        List<JTextField> fields = new ArrayList<>();
        collect(app.setupPanel(), JTextField.class, fields);
        fields.get(0).setText("Mor");
        fields.get(1).setText("Noy");
        List<AbstractButton> buttons = new ArrayList<>();
        collect(app.setupPanel(), AbstractButton.class, buttons);
        buttons.stream().filter(b -> "Start Game".equals(b.getText())).findFirst().orElseThrow().doClick();
        return app.gameController().getGame();
    }

    private static <T> void collect(Container c, Class<T> type, List<T> out) {
        for (Component k : c.getComponents()) {
            if (type.isInstance(k)) {
                out.add(type.cast(k));
            }
            if (k instanceof Container cc) {
                collect(cc, type, out);
            }
        }
    }
}
