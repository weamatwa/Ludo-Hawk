package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.AnswerResult;
import Model.Board;
import Model.BoostDice;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.GameResult;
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
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Leaving a game while a piece is still walking on screen (audit findings D1, D2, D3). The model moves a piece at once;
 * the screen then walks it and, when it arrives, the controller carries the turn on. Once the players leave, or a new
 * game starts, the walk of the old game must have no effect at all: no results, no history row, no question, no
 * change to the new game.
 *
 * <p>Most tests use a screen that keeps the walk's "arrived" callback instead of animating it, so a test can run that
 * callback at the exact moment it wants: this is the case of a callback already on its way when the game is left. One
 * test drives the whole app with the real Swing timers.
 */
@DisplayName("Leaving a game during a walk (D1, D2, D3)")
class GameLifecycleTest {

    /** A game screen that doesn't animate: it keeps each walk's "arrived" callback for the test to run. */
    private static class HeldWalkPanel extends GamePanel {
        final List<Runnable> walks = new ArrayList<>();

        @Override
        public void animateMove(Piece piece, List<Model.Cell> path, int stepMs, Runnable done) {
            walks.add(done);
        }

        Runnable lastWalk() {
            return walks.get(walks.size() - 1);
        }
    }

    /** Counts the questions it is asked; always answers 0. */
    private static class CountingPrompt implements GameController.QuestionPrompt {
        final AtomicInteger asked = new AtomicInteger();
        final AtomicInteger results = new AtomicInteger();

        @Override
        public int ask(Player player, Question question) {
            asked.incrementAndGet();
            return 0;
        }

        @Override
        public void showResult(Player player, AnswerResult result) {
            results.incrementAndGet();
        }

        @Override
        public void showNoQuestion(Player player, Difficulty level) {
        }
    }

    private static final List<Question> BANK = List.of(
            new Question(1, "Easy one", Difficulty.EASY, List.of("a", "b", "c", "d"), 2),
            new Question(2, "Medium one", Difficulty.MEDIUM, List.of("a", "b", "c", "d"), 2),
            new Question(3, "Hard one", Difficulty.HARD, List.of("a", "b", "c", "d"), 2));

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

    /** Runs on the event dispatch thread and rethrows what went wrong there. */
    private static void edt(Runnable r) throws Exception {
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception x) {
                throw x;
            }
            throw (Error) e.getCause();
        }
    }

    /**
     * An Easy game for Mor (green) and Noy (yellow), Mor to play. Three of Mor's pieces are home and the fourth stands
     * 6 squares before the finish; the die always rolls 6, so Mor's next move ends the game.
     */
    private static Game lastMove() {
        Game g = new Game(Difficulty.EASY, List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW)),
                Clock.systemUTC(), new Random(1));
        g.start();
        Player mor = g.getPlayers().get(0);
        int finish = g.getBoard().stepsToFinish(PlayerColor.GREEN);
        for (int i = 2; i <= 4; i++) {
            Piece p = mor.getPiece(i);
            p.enterBoard();
            p.moveTo(finish);
            p.reachHome();
        }
        mor.getPiece(1).enterBoard();
        mor.getPiece(1).moveTo(finish - 6);
        g.setStepDie(always(6, 6));
        return g;
    }

    /**
     * A Medium game, Mor (green) to play: Mor's piece 1 stands 2 squares before a question square and the dice always
     * roll 2 x (Boost 2 - 1) = 2, so the move lands on the question square.
     */
    private static Game beforeQuestion() {
        Game g = new Game(Difficulty.MEDIUM, List.of(new Player("Mor", PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW)),
                Clock.systemUTC(), new Random(4));
        g.start();
        g.useQuestions(BANK);
        g.setDice(new BoostDice(always(6, 2), always(3, 2)));
        Board b = g.getBoard();
        int q = -1;
        for (int step = 4; step < b.stepsToArrow(PlayerColor.GREEN) - 3 && q < 0; step++) {
            if (b.squareAt(PlayerColor.GREEN, step).getType() == SquareType.QUESTION) {
                q = step;
            }
        }
        assertTrue(q > 0, "test setup: the seeded board has a question square");
        Piece piece = g.getPlayers().get(0).getPiece(1);
        piece.enterBoard();
        piece.moveTo(q - 2);
        return g;
    }

    /** A plain new Easy game for Ann (red) and Ben (blue). */
    private static Game fresh() {
        Game g = new Game(Difficulty.EASY, List.of(new Player("Ann", PlayerColor.RED), new Player("Ben", PlayerColor.BLUE)),
                Clock.systemUTC(), new Random(2));
        g.start();
        return g;
    }

    private record Screen(GameController controller, HeldWalkPanel view, List<GameResult> results, CountingPrompt prompt,
            AtomicInteger leaves) { }

    private static Screen screen() throws Exception {
        List<GameResult> results = new ArrayList<>();
        CountingPrompt prompt = new CountingPrompt();
        AtomicInteger leaves = new AtomicInteger();
        Screen[] s = new Screen[1];
        edt(() -> {
            HeldWalkPanel view = new HeldWalkPanel();
            GameController gc = new GameController(view, leaves::incrementAndGet, results::add);
            gc.setStepDelay(50);
            gc.setQuestionPrompt(prompt);
            s[0] = new Screen(gc, view, results, prompt, leaves);
        });
        return s[0];
    }

    /** Rolls and picks Mor's piece 1, so its walk starts on screen. */
    private static void moveMorsPiece(Screen s, Game g) throws Exception {
        edt(() -> {
            s.controller().roll();
            s.controller().pieceChosen(g.getPlayers().get(0).getPiece(1));
        });
        assertEquals(1, s.view().walks.size(), "test setup: the piece is walking");
    }

    // ---------------------------------------------------------------- D1

    @Test
    @DisplayName("D1: after leaving, the last walk of the game shows no result and doesn't end the game on screen")
    void leaveDuringTheLastWalk() throws Exception {
        Screen s = screen();
        Game g = lastMove();
        edt(() -> s.controller().start(g));
        moveMorsPiece(s, g);
        assertTrue(g.isOver(), "test setup: the model has already ended the game");
        String shown = s.view().getTurnText();

        edt(() -> s.controller().stop());
        edt(() -> s.view().lastWalk().run());
        assertEquals(shown, s.view().getTurnText(), "the left game's screen isn't told about the finish");

        edt(() -> s.controller().afterPause());
        assertTrue(s.results().isEmpty(), "no result is sent, so nothing is saved and the results don't open");
    }

    @Test
    @DisplayName("D1: a game that isn't left still ends normally when the last walk arrives")
    void lastWalkWithoutLeaving() throws Exception {
        Screen s = screen();
        Game g = lastMove();
        edt(() -> s.controller().start(g));
        moveMorsPiece(s, g);
        edt(() -> s.view().lastWalk().run());
        assertTrue(s.view().getTurnText().contains("Game over"), s.view().getTurnText());
        edt(() -> s.controller().afterPause());
        assertEquals(1, s.results().size(), "the result is sent once");
        edt(() -> s.controller().stop());
    }

    @Test
    @DisplayName("D1 in the whole app: Leave during the last walk keeps the menu and writes no history (real timers)")
    void leaveInTheApp(@TempDir Path dir) throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a screen");
        Path history = dir.resolve("history.csv");
        AppController[] app = new AppController[1];
        Game[] game = new Game[1];
        edt(() -> {
            app[0] = new AppController(new HistoryFile(history),
                    new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))),
                    new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME)));
            app[0].onQuestionFileWarning(w -> { });
            game[0] = startFromSetup(app[0]);
        });
        GameController gc = app[0].gameController();
        GamePanel screen = gamePanel(app[0]);
        Game g = game[0];
        edt(() -> {
            Player mor = g.getCurrentPlayer();
            int finish = g.getBoard().stepsToFinish(mor.getColor());
            for (int i = 2; i <= 4; i++) {
                Piece p = mor.getPiece(i);
                p.enterBoard();
                p.moveTo(finish);
                p.reachHome();
            }
            mor.getPiece(1).enterBoard();
            mor.getPiece(1).moveTo(finish - 6);
            g.setStepDie(always(6, 6));
            gc.setStepDelay(40);
            gc.roll();
            gc.pieceChosen(mor.getPiece(1));
        });
        assertTrue(g.isOver(), "test setup: the last move ended the game in the model");
        assertTrue(screen.getBoardView().isAnimating(), "test setup: the piece is still walking");

        edt(() -> {
            gc.stop();
            app[0].showMenu();
        });
        assertFalse(screen.getBoardView().isAnimating(), "leaving stops the walk at once");

        // the walk (6 squares x 40 ms) and the message pause (1200 ms) would both be over by now
        long until = System.currentTimeMillis() + 6 * 40 + GameController.PASS_DELAY_MS + 600;
        while (System.currentTimeMillis() < until) {
            edt(() -> { });
            Thread.sleep(50);
        }
        edt(() -> {
            assertTrue(app[0].isShowing(AppController.MENU), "the menu is still showing");
            assertFalse(app[0].isShowingResults(), "the results never open");
        });
        assertFalse(Files.exists(history), "nothing was written to the history");
    }

    // ---------------------------------------------------------------- while the Leave Game dialog is open

    /*
     * The Leave Game dialog is modal, but Swing timers keep firing while it is open. A walk that arrives (or a pause
     * that ends) before the players answer must wait for the answer: otherwise the game ends, is saved and opens the
     * results behind the dialog, and Yes comes too late (Stage A finding A-1).
     */

    @Test
    @DisplayName("A-1: the last walk arriving while Leave Game is asked doesn't end the game; Yes drops it")
    void lastWalkArrivesDuringTheLeaveDialog() throws Exception {
        Screen s = screen();
        Game g = lastMove();
        edt(() -> s.controller().start(g));
        moveMorsPiece(s, g);
        String shown = s.view().getTurnText();
        String[] duringDialog = new String[1];
        s.controller().setLeaveConfirm(() -> {
            s.view().lastWalk().run();
            duringDialog[0] = s.view().getTurnText();
            return true;
        });
        edt(() -> s.controller().confirmLeave());
        assertEquals(shown, duringDialog[0], "nothing happens behind the dialog");
        assertEquals(1, s.leaves().get(), "the players left");
        assertEquals(shown, s.view().getTurnText(), "and the walk's end was dropped");
        edt(() -> s.controller().afterPause());
        assertTrue(s.results().isEmpty(), "no result, so nothing is saved");
        assertEquals(0, g.getListeners().size());
    }

    @Test
    @DisplayName("A-1: answering No to Leave Game lets the walk that arrived meanwhile carry on")
    void noKeepsTheGameGoing() throws Exception {
        Screen s = screen();
        Game g = lastMove();
        edt(() -> s.controller().start(g));
        moveMorsPiece(s, g);
        s.controller().setLeaveConfirm(() -> {
            s.view().lastWalk().run();
            return false;
        });
        edt(() -> s.controller().confirmLeave());
        assertEquals(0, s.leaves().get());
        assertTrue(s.view().getTurnText().contains("Game over"), "the finish is shown after No: " + s.view().getTurnText());
        edt(() -> s.controller().afterPause());
        assertEquals(1, s.results().size(), "and the game ends normally");
        edt(() -> s.controller().stop());
    }

    @Test
    @DisplayName("A-1: a walk onto a question square arriving during Leave Game asks nothing until No, and nothing after Yes")
    void questionWaitsForTheLeaveAnswer() throws Exception {
        for (boolean leave : new boolean[] {true, false}) {
            Screen s = screen();
            Game g = beforeQuestion();
            edt(() -> s.controller().start(g));
            moveMorsPiece(s, g);
            int[] askedDuringDialog = new int[1];
            s.controller().setLeaveConfirm(() -> {
                s.view().lastWalk().run();
                askedDuringDialog[0] = s.prompt().asked.get();
                return leave;
            });
            edt(() -> s.controller().confirmLeave());
            assertEquals(0, askedDuringDialog[0], "no question window on top of the Leave Game dialog");
            assertEquals(leave ? 0 : 1, s.prompt().asked.get(), leave ? "Yes: never asked" : "No: asked after the answer");
            edt(() -> s.controller().stop());
        }
    }

    @Test
    @DisplayName("A-1 in the whole app: with the real Leave Game dialog open past the walk and the pause, Yes saves nothing")
    void realLeaveDialog(@TempDir Path dir) throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a screen");
        Path history = dir.resolve("history.csv");
        AppController[] app = new AppController[1];
        edt(() -> {
            app[0] = new AppController(new HistoryFile(history),
                    new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))),
                    new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME)));
            app[0].onQuestionFileWarning(w -> { });
            app[0].start();
            Game g = startFromSetup(app[0]);
            Player mor = g.getCurrentPlayer();
            int finish = g.getBoard().stepsToFinish(mor.getColor());
            for (int i = 2; i <= 4; i++) {
                Piece p = mor.getPiece(i);
                p.enterBoard();
                p.moveTo(finish);
                p.reachHome();
            }
            mor.getPiece(1).enterBoard();
            mor.getPiece(1).moveTo(finish - 6);
            g.setStepDie(always(6, 6));
            app[0].gameController().setStepDelay(40);
            app[0].gameController().roll();
            app[0].gameController().pieceChosen(mor.getPiece(1));
        });
        Window frame = SwingUtilities.getWindowAncestor(app[0].setupPanel());
        try {
            // the dialog is modal: press Leave Game from a later event so this thread stays free
            SwingUtilities.invokeLater(() -> {
                List<AbstractButton> buttons = new ArrayList<>();
                collect(frame, AbstractButton.class, buttons);
                buttons.stream().filter(b -> "Leave Game".equals(b.getText())).findFirst().orElseThrow().doClick();
            });
            JDialog dialog = waitForDialog("Leave Game");
            long until = System.currentTimeMillis() + 6 * 40 + GameController.PASS_DELAY_MS + 600;
            while (System.currentTimeMillis() < until) {
                Thread.sleep(50);
            }
            edt(() -> {
                assertFalse(app[0].isShowingResults(), "the results don't open behind the dialog");
                assertFalse(Files.exists(history), "and nothing is saved while the players decide");
            });
            edt(() -> {
                List<AbstractButton> buttons = new ArrayList<>();
                collect(dialog.getContentPane(), AbstractButton.class, buttons);
                buttons.stream().filter(b -> "Yes".equals(b.getText())).findFirst().orElseThrow().doClick();
            });
            long after = System.currentTimeMillis() + GameController.PASS_DELAY_MS + 300;
            while (System.currentTimeMillis() < after) {
                edt(() -> { });
                Thread.sleep(50);
            }
            edt(() -> {
                assertTrue(app[0].isShowing(AppController.MENU), "Yes goes to the menu");
                assertFalse(app[0].isShowingResults());
            });
            assertFalse(Files.exists(history), "and the left game is never saved");
        } finally {
            edt(frame::dispose);
        }
    }

    private static JDialog waitForDialog(String title) throws Exception {
        long until = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < until) {
            for (Window w : Window.getWindows()) {
                if (w.isShowing() && w instanceof JDialog d && title.equals(d.getTitle())) {
                    return d;
                }
            }
            Thread.sleep(20);
        }
        throw new AssertionError("no '" + title + "' dialog appeared");
    }

    // ---------------------------------------------------------------- D2

    @Test
    @DisplayName("D2: a walk of the left game that arrives after a new game starts changes nothing in the new game")
    void oldWalkAfterANewGame() throws Exception {
        Screen s = screen();
        Game first = lastMove();
        edt(() -> s.controller().start(first));
        moveMorsPiece(s, first);
        edt(() -> s.controller().stop());

        Game second = fresh();
        edt(() -> s.controller().start(second));
        String shown = s.view().getTurnText();
        boolean canRoll = s.view().isRollEnabled();

        edt(() -> s.view().lastWalk().run());
        assertEquals(shown, s.view().getTurnText(), "the new game's turn is still shown");
        assertEquals(canRoll, s.view().isRollEnabled());
        assertTrue(s.results().isEmpty(), "the old game's result isn't sent");

        edt(() -> s.controller().roll());
        assertTrue(s.view().getTurnText().startsWith("Ann - "), "the new game plays on: " + s.view().getTurnText());
        edt(() -> s.controller().stop());
    }

    @Test
    @DisplayName("D2: a new game started straight from a walk, without Leave, also drops the old walk")
    void newGameWithoutLeave() throws Exception {
        Screen s = screen();
        Game first = beforeQuestion();
        edt(() -> s.controller().start(first));
        moveMorsPiece(s, first);
        Game second = fresh();
        edt(() -> s.controller().start(second));
        String shown = s.view().getTurnText();
        edt(() -> s.view().lastWalk().run());
        assertEquals(shown, s.view().getTurnText());
        assertEquals(0, s.prompt().asked.get(), "the old game's question isn't asked in the new game");
        edt(() -> s.controller().stop());
    }

    // ---------------------------------------------------------------- D3

    @Test
    @DisplayName("D3: leaving while a piece walks onto a question square asks no question, now or after a new game")
    void leaveBeforeAQuestion() throws Exception {
        Screen s = screen();
        Game g = beforeQuestion();
        edt(() -> s.controller().start(g));
        moveMorsPiece(s, g);
        assertEquals(TurnOutcome.QUESTION, g.getOutcome(), "test setup: the move lands on a question square");

        edt(() -> s.controller().stop());
        edt(() -> s.view().lastWalk().run());
        assertEquals(0, s.prompt().asked.get(), "no question after leaving");

        edt(() -> s.controller().start(fresh()));
        edt(() -> s.view().lastWalk().run());
        assertEquals(0, s.prompt().asked.get(), "and none once another game has started");
        assertEquals(0, s.prompt().results.get());
        edt(() -> s.controller().stop());
    }

    @Test
    @DisplayName("D3: without leaving, the walk onto a question square still asks it")
    void questionWithoutLeaving() throws Exception {
        Screen s = screen();
        Game g = beforeQuestion();
        edt(() -> s.controller().start(g));
        moveMorsPiece(s, g);
        edt(() -> s.view().lastWalk().run());
        assertEquals(1, s.prompt().asked.get(), "the question is asked when the piece arrives");
        assertEquals(1, s.prompt().results.get());
        edt(() -> s.controller().stop());
    }

    @Test
    @DisplayName("D3 with the real board: stop() ends the walk at once and the question never comes")
    void realWalkIsStopped() throws Exception {
        CountingPrompt prompt = new CountingPrompt();
        GamePanel[] view = new GamePanel[1];
        GameController[] gc = new GameController[1];
        Game g = beforeQuestion();
        edt(() -> {
            view[0] = new GamePanel();
            gc[0] = new GameController(view[0], () -> { }, r -> { });
            gc[0].setStepDelay(60);
            gc[0].setQuestionPrompt(prompt);
            gc[0].start(g);
            gc[0].roll();
            gc[0].pieceChosen(g.getPlayers().get(0).getPiece(1));
        });
        assertTrue(view[0].getBoardView().isAnimating(), "test setup: the piece is walking");
        edt(() -> gc[0].stop());
        assertFalse(view[0].getBoardView().isAnimating(), "the walk stops with the game");
        long until = System.currentTimeMillis() + 3 * 60 + 400;
        while (System.currentTimeMillis() < until) {
            edt(() -> { });
            Thread.sleep(30);
        }
        assertEquals(0, prompt.asked.get(), "the stopped walk never arrives");
    }

    // ---------------------------------------------------------------- listeners, repeats

    @Test
    @DisplayName("the controller listens to the running game only, and to no game once stopped")
    void listeners() throws Exception {
        Screen s = screen();
        Game first = fresh();
        Game second = fresh();
        edt(() -> s.controller().start(first));
        assertEquals(1, first.getListeners().size());
        edt(() -> s.controller().start(second));
        assertEquals(0, first.getListeners().size(), "a new game replaces the old one");
        assertEquals(1, second.getListeners().size());
        edt(() -> s.controller().stop());
        assertEquals(0, second.getListeners().size(), "stopping removes it");
    }

    @Test
    @DisplayName("leaving twice, and leaving with no walk, is safe")
    void leaveTwice() throws Exception {
        Screen s = screen();
        Game g = lastMove();
        edt(() -> s.controller().start(g));
        edt(() -> s.controller().stop());
        edt(() -> s.controller().stop());
        edt(() -> s.controller().start(g));
        moveMorsPiece(s, g);
        edt(() -> s.controller().stop());
        edt(() -> s.controller().stop());
        edt(() -> s.view().lastWalk().run());
        edt(() -> s.controller().afterPause());
        assertTrue(s.results().isEmpty());
        assertEquals(0, g.getListeners().size());
    }

    @Test
    @DisplayName("many games started and left during walks leave no listener behind and no walk running")
    void manyGames() throws Exception {
        Screen s = screen();
        List<Game> games = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Game g = i % 2 == 0 ? lastMove() : beforeQuestion();
            games.add(g);
            edt(() -> s.controller().start(g));
            moveMorsPiece(s, g);
            edt(() -> s.controller().stop());
            s.view().walks.clear();
        }
        for (Game g : games) {
            assertEquals(0, g.getListeners().size());
        }
        assertFalse(s.view().getBoardView().isAnimating());
        assertTrue(s.results().isEmpty());
        assertEquals(0, s.prompt().asked.get());
    }

    // ---------------------------------------------------------------- helpers

    /** The app's game screen, found in the same window as the setup screen. */
    private static GamePanel gamePanel(AppController app) {
        List<GamePanel> found = new ArrayList<>();
        collect((Container) SwingUtilities.getRoot(app.setupPanel()), GamePanel.class, found);
        return found.get(0);
    }

    /** Fills in two players on the real setup screen and presses Start Game. */
    private static Game startFromSetup(AppController app) {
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
