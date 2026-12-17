package Controller;

import static Controller.HistorySaveTest.onEdt;
import static Controller.HistorySaveTest.playToTheEnd;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.HistoryFile;
import Model.QuestionBankFile;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Closing the window while a finished game is still being saved to the history (FR-40, CR-9): the app ends only once
 * the save is done, so the game isn't lost, without the window freezing and without waiting forever.
 */
@DisplayName("Closing the window during a history save")
class CloseDuringSaveTest {

    @TempDir
    Path dir;
    private Path file;
    private final List<Runnable> saves = new ArrayList<>();
    /** The threads that ended the app; the real app would have called System.exit there. */
    private final List<String> exits = new CopyOnWriteArrayList<>();
    private final CountDownLatch exited = new CountDownLatch(1);

    @BeforeEach
    void needsScreen() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a screen");
        file = dir.resolve("history.csv");
    }

    @Test
    @DisplayName("no save running: the app ends at once, as before")
    void noSaveRunning() throws Exception {
        AppController app = app(5_000);
        onEdt(() -> {
            close(app);
            return null;
        });
        assertEquals(1, exits.size(), "ended straight away");
        assertTrue(exits.get(0).startsWith("AWT-EventQueue"), exits.get(0));
    }

    @Test
    @DisplayName("save running: the window goes, the event thread stays free, and the app ends once the game is saved")
    void waitsForTheSave() throws Exception {
        AppController app = app(5_000);
        onEdt(() -> {
            playToTheEnd(app);
            window(app).setVisible(true);
            assertTrue(window(app).isVisible());
            close(app);
            return null;
        });
        assertTrue(exits.isEmpty(), "not ended while the game is being saved");
        assertFalse(onEdt(() -> window(app).isVisible()), "the window went away at once");
        long start = System.nanoTime();
        onEdt(() -> null);
        assertTrue(System.nanoTime() - start < TimeUnit.SECONDS.toNanos(1), "the event thread isn't waiting");
        assertFalse(exited.await(200, TimeUnit.MILLISECONDS), "still waiting for the save");

        Thread saving = new Thread(saves.get(0), "history save");
        saving.start();
        assertTrue(exited.await(5, TimeUnit.SECONDS), "ended once the save was done");
        assertEquals(List.of("close after history save"), exits);
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        assertEquals(2, lines.size(), "header and the game");
        assertTrue(lines.get(1).contains("Mor"), lines.get(1));
    }

    @Test
    @DisplayName("a save that never finishes doesn't keep the app running: it ends after the longest wait")
    void doesNotWaitForever() throws Exception {
        AppController app = app(300);
        long start = System.nanoTime();
        onEdt(() -> {
            playToTheEnd(app);
            close(app);
            return null;
        });
        assertTrue(exited.await(5, TimeUnit.SECONDS), "ended anyway");
        long waited = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(waited >= 250, "waited for the save first: " + waited + " ms");
        assertEquals(1, exits.size());
    }

    @Test
    @DisplayName("a save thread that can't be started isn't waited for")
    void saveThatNeverStarted() throws Exception {
        AppController app = app(5_000);
        app.runSavesOn(save -> {
            throw new OutOfMemoryError("unable to create native thread");
        });
        onEdt(() -> {
            // the error still reaches the error handler, as before; assertThrows makes the test fail if it doesn't
            assertThrows(OutOfMemoryError.class, () -> playToTheEnd(app));
            assertFalse(app.saveRunning(), "not counted as running");
            close(app);
            return null;
        });
        assertEquals(1, exits.size(), "ended at once");
    }

    @Test
    @DisplayName("a save is counted once, even if the executor runs it and then fails")
    void countedOnce() throws Exception {
        AppController app = app(5_000);
        app.runSavesOn(save -> {
            save.run();
            throw new IllegalStateException("executor failed after running the save");
        });
        onEdt(() -> {
            // reported like any unexpected error; assertThrows makes the test fail if it isn't
            assertThrows(IllegalStateException.class, () -> playToTheEnd(app));
            assertFalse(app.saveRunning());
            return null;
        });
        saves.clear();
        app.runSavesOn(saves::add);
        onEdt(() -> {
            playToTheEnd(app);
            assertTrue(app.saveRunning(), "the next save is still waited for");
            close(app);
            return null;
        });
        assertTrue(exits.isEmpty());
        new Thread(saves.get(0), "history save").start();
        assertTrue(exited.await(5, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("a save started by Retry is waited for too")
    void waitsForARetry() throws Exception {
        Files.createDirectories(file); // the first save fails: a folder where the file should be
        AppController app = app(5_000);
        onEdt(() -> {
            playToTheEnd(app);
            return null;
        });
        saves.get(0).run();
        onEdt(() -> {
            assertTrue(app.resultsPanel().isRetryShown(), "Retry shows after the failed save");
            return null;
        });
        assertFalse(app.saveRunning(), "a failed save isn't running any more");
        Files.delete(file);
        onEdt(() -> {
            retryButton(app.resultsPanel()).doClick();
            close(app);
            return null;
        });
        assertTrue(exits.isEmpty(), "waiting for the retry");
        new Thread(saves.get(1), "history save").start();
        assertTrue(exited.await(5, TimeUnit.SECONDS));
        assertEquals(2, Files.readAllLines(file, StandardCharsets.UTF_8).size(), "the game was saved before the end");
    }

    private AppController app(long closeWaitMillis) throws Exception {
        return onEdt(() -> {
            AppController a = new AppController(new HistoryFile(file),
                    new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))),
                    new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME)));
            a.onQuestionFileWarning(w -> { });
            a.runSavesOn(saves::add);
            a.onExit(() -> {
                exits.add(Thread.currentThread().getName());
                exited.countDown();
            }, closeWaitMillis);
            return a;
        });
    }

    /** The close button, the way the window system sends it. */
    private static void close(AppController app) {
        Window w = window(app);
        w.dispatchEvent(new WindowEvent(w, WindowEvent.WINDOW_CLOSING));
    }

    private static Window window(AppController app) {
        return SwingUtilities.getWindowAncestor(app.resultsPanel());
    }

    private static AbstractButton retryButton(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b && "Retry".equals(b.getText())) {
                return b;
            }
            if (c instanceof Container k) {
                AbstractButton found = retryButton(k);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
