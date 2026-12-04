package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.Game;
import Model.GameResult;
import Model.GameSetup;
import Model.HistoryException;
import Model.HistoryFile;
import Model.HistoryRecord;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.QuestionBankFile;
import Model.TestKit;
import java.awt.GraphicsEnvironment;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Saving a finished game to the history from the results screen. The file is written away from the event thread, so
 * the window never freezes on a slow or locked file (CR-9).
 */
@DisplayName("Saving a finished game to the history (CR-9)")
class HistorySaveTest {

    @TempDir
    Path dir;
    private Path file;

    @BeforeEach
    void needsScreen() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a screen");
        file = dir.resolve("history.csv");
    }

    @Test
    @DisplayName("CR-9: the event thread doesn't write the file; the screen says Saving... until the answer is back")
    void savesAwayFromTheEventThread() throws Exception {
        List<Runnable> saves = new ArrayList<>();
        AppController app = onEdt(() -> {
            AppController a = app(new HistoryFile(file));
            a.runSavesOn(saves::add);
            playToTheEnd(a);
            return a;
        });
        onEdt(() -> {
            assertTrue(app.isShowingResults(), "the results show at once");
            assertEquals("Saving to history...", app.resultsPanel().getSaveStatus());
            return null;
        });
        assertEquals(1, saves.size(), "the save was handed to the background");
        assertFalse(Files.exists(file), "and nothing was written on the event thread");

        saves.get(0).run(); // on this test thread, not the event thread
        assertEquals(2, Files.readAllLines(file, StandardCharsets.UTF_8).size(), "header and the game");
        onEdt(() -> {
            String status = app.resultsPanel().getSaveStatus();
            assertTrue(status.startsWith("Saved to history as game 1"), status);
            return null;
        });
    }

    @Test
    @DisplayName("CR-9: the app's own background thread writes the file, then the result reaches the screen")
    void realBackgroundThread() throws Exception {
        List<Thread> writers = new ArrayList<>();
        CountDownLatch written = new CountDownLatch(1);
        HistoryFile watched = new HistoryFile(file) {
            @Override
            public HistoryRecord save(GameResult result) throws HistoryException {
                writers.add(Thread.currentThread());
                HistoryRecord row = super.save(result);
                written.countDown();
                return row;
            }
        };
        AppController app = onEdt(() -> {
            AppController a = app(watched);
            playToTheEnd(a);
            return a;
        });
        assertTrue(written.await(10, TimeUnit.SECONDS), "the game was saved");
        assertEquals(1, writers.size());
        assertNotNull(writers.get(0));
        assertFalse(writers.get(0).getName().contains("AWT-EventQueue"), "not on the event thread: " + writers.get(0));
        String status = waitForStatus(app);
        assertTrue(status.startsWith("Saved to history as game 1"), status);
    }

    @Test
    @DisplayName("CR-9: an answer for an older game doesn't replace the message of the game showing now")
    void lateAnswerForAnOlderGame() throws Exception {
        List<Runnable> saves = new ArrayList<>();
        AppController app = onEdt(() -> {
            AppController a = app(new HistoryFile(file));
            a.runSavesOn(saves::add);
            playToTheEnd(a);
            playToTheEnd(a);
            return a;
        });
        // the second game's save happens to finish first, so it gets id 1; the first game's then gets id 2
        saves.get(1).run();
        onEdt(() -> null);
        saves.get(0).run();
        String status = onEdt(() -> app.resultsPanel().getSaveStatus());
        assertTrue(status.startsWith("Saved to history as game 1 "), "the game on screen keeps its own message: " + status);
        assertEquals(3, Files.readAllLines(file, StandardCharsets.UTF_8).size(), "both games were saved");
    }

    // ---------------------------------------------------------------- helpers

    private AppController app(HistoryFile history) {
        AppController a = new AppController(history,
                new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))),
                new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME)));
        a.onQuestionFileWarning(w -> { });
        return a;
    }

    /** An Easy game for Mor and Noy where Mor's last piece walks home: the game ends and the results open. */
    static void playToTheEnd(AppController app) {
        GameSetup setup = new GameSetup();
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("Noy", PlayerColor.YELLOW);
        Game game = setup.createGame();
        game.setStepDie(new TestKit.FixedDie(1));
        game.start();
        Player first = game.getPlayers().get(0);
        for (int i = 1; i <= 3; i++) {
            Piece p = first.getPiece(i);
            p.enterBoard();
            p.moveTo(56);
            p.reachHome();
        }
        first.getPiece(4).enterBoard();
        first.getPiece(4).moveTo(55);
        GameController gc = app.gameController();
        gc.setStepDelay(0);
        gc.start(game);
        gc.roll();
        gc.pieceChosen(first.getPiece(4));
        gc.afterPause();
        gc.stop();
    }

    private static String waitForStatus(AppController app) throws Exception {
        long until = System.currentTimeMillis() + 10_000;
        String status;
        do {
            status = onEdt(() -> app.resultsPanel().getSaveStatus());
            if (!status.startsWith("Saving")) {
                return status;
            }
            Thread.sleep(20);
        } while (System.currentTimeMillis() < until);
        return status;
    }

    interface EdtTask<T> {
        T run() throws Exception;
    }

    static <T> T onEdt(EdtTask<T> task) throws Exception {
        List<T> out = new ArrayList<>();
        List<Exception> failed = new ArrayList<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    out.add(task.run());
                } catch (Exception e) {
                    failed.add(e);
                }
            });
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Error err) {
                throw err;
            }
            throw (Exception) e.getCause();
        }
        if (!failed.isEmpty()) {
            throw failed.get(0);
        }
        return out.isEmpty() ? null : out.get(0);
    }
}
