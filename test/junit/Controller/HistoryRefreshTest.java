package Controller;

import static Controller.HistorySaveTest.onEdt;
import static Controller.HistorySaveTest.playToTheEnd;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.HistoryFile;
import Model.QuestionBankFile;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * History opened while the last game is still being saved in the background (CR-9): the list is read again once the
 * save is done, so the game shows up without opening History again.
 */
@DisplayName("History opened during a background save")
class HistoryRefreshTest {

    @TempDir
    Path dir;
    private Path file;
    /** How often the History screen read the file. */
    private final AtomicInteger loads = new AtomicInteger();
    private final List<Runnable> saves = new ArrayList<>();

    @BeforeEach
    void needsScreen() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a screen");
        file = dir.resolve("history.csv");
    }

    @Test
    @DisplayName("the game shows up once its save is done, with one more read of the file")
    void refreshesWhenTheSaveIsDone() throws Exception {
        AppController app = gameJustFinished();
        onEdt(() -> {
            app.showHistory();
            assertEquals(0, app.historyPanel().getRowCount(), "still being saved");
            return null;
        });
        int before = loads.get();
        saves.get(0).run();
        flushEventThread();
        onEdt(() -> {
            assertTrue(app.isShowing(AppController.HISTORY));
            assertEquals(1, app.historyPanel().getRowCount(), "the saved game is listed");
            assertEquals("Mor", app.historyPanel().getCellText(0, 3));
            return null;
        });
        assertEquals(before + 1, loads.get(), "read once, not again and again");
    }

    @Test
    @DisplayName("History already closed when the save is done: nothing is read and the screen isn't changed")
    void noRefreshAfterLeavingHistory() throws Exception {
        AppController app = gameJustFinished();
        onEdt(() -> {
            app.showHistory();
            app.showMenu();
            return null;
        });
        int before = loads.get();
        saves.get(0).run();
        flushEventThread();
        onEdt(() -> {
            assertTrue(app.isShowing(AppController.MENU), "still on the menu");
            return null;
        });
        assertEquals(before, loads.get());
        onEdt(() -> {
            app.showHistory();
            assertEquals(1, app.historyPanel().getRowCount(), "and the game is there when History opens again");
            return null;
        });
    }

    @Test
    @DisplayName("a failed save doesn't read the file again, and the results screen still offers Retry")
    void failedSave() throws Exception {
        Files.createDirectories(file); // can't be written: a folder where the file should be
        AppController app = gameJustFinished();
        onEdt(() -> {
            app.showHistory();
            return null;
        });
        int before = loads.get();
        saves.get(0).run();
        flushEventThread();
        assertEquals(before, loads.get(), "nothing new to show");
        assertTrue(onEdt(() -> app.isShowing(AppController.HISTORY) && app.resultsPanel().isRetryShown()),
                "History stays open and Retry is still offered");
    }

    private AppController gameJustFinished() throws Exception {
        HistoryFile history = new HistoryFile(file) {
            @Override
            public Loaded load() {
                loads.incrementAndGet();
                return super.load();
            }
        };
        return onEdt(() -> {
            AppController a = new AppController(history,
                    new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME))),
                    new QuestionBankFile(dir.resolve(QuestionBankFile.FILE_NAME)));
            a.onQuestionFileWarning(w -> { });
            a.runSavesOn(saves::add);
            playToTheEnd(a);
            return a;
        });
    }

    private static void flushEventThread() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }
}
