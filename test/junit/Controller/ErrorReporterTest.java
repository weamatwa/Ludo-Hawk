package Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Errors nobody caught are shown to the players, never lost (PK-4): started with javaw the game has no console. The
 * dialog is replaced by a list, so these tests need no screen.
 */
@DisplayName("Unexpected errors show a message, once (PK-4)")
class ErrorReporterTest {

    private final List<String> dialogs = Collections.synchronizedList(new ArrayList<>());
    private Thread.UncaughtExceptionHandler before;
    private PrintStream err;

    @BeforeEach
    void keepState() {
        before = Thread.getDefaultUncaughtExceptionHandler();
        err = System.err;
        // the reporter also prints each stack trace; keep the test output readable
        System.setErr(new PrintStream(OutputStream.nullOutputStream()));
    }

    @AfterEach
    void restoreState() {
        Thread.setDefaultUncaughtExceptionHandler(before);
        System.setErr(err);
    }

    @Test
    @DisplayName("an error on a background thread shows one short message on the event thread")
    void backgroundThread() throws Exception {
        Main.ErrorReporter reporter = Main.installErrorHandler(this::record);
        assertSame(reporter, Thread.getDefaultUncaughtExceptionHandler(), "installed for every thread");
        Thread t = new Thread(() -> {
            throw new IllegalStateException("board has no squares");
        });
        t.start();
        t.join();
        flushEventThread();
        assertEquals(1, dialogs.size());
        String m = dialogs.get(0);
        assertTrue(m.startsWith("Something went wrong: IllegalStateException: board has no squares"), m);
        assertTrue(m.contains("start it again"), "and says what to do");
    }

    @Test
    @DisplayName("an error inside a Swing event reaches the same message")
    void eventThread() throws Exception {
        Main.installErrorHandler(this::record);
        SwingUtilities.invokeLater(() -> {
            throw new ArithmeticException("/ by zero");
        });
        flushEventThread();
        flushEventThread();
        assertEquals(List.of(Main.ErrorReporter.message(new ArithmeticException("/ by zero"))), dialogs);
    }

    @Test
    @DisplayName("the same error repeating (e.g. on every timer tick) shows one message, not a storm")
    void repeatingError() throws Exception {
        Main.ErrorReporter reporter = new Main.ErrorReporter(this::record);
        for (int i = 0; i < 50; i++) {
            reporter.uncaughtException(Thread.currentThread(), new NullPointerException("piece"));
            flushEventThread();
        }
        assertEquals(1, dialogs.size());
    }

    @Test
    @DisplayName("one message at a time, and at most three in a run")
    void fewDialogs() throws Exception {
        Main.ErrorReporter[] reporter = new Main.ErrorReporter[1];
        reporter[0] = new Main.ErrorReporter(m -> {
            record(m);
            // a second error while the first message is still open is not shown on top of it
            reporter[0].uncaughtException(Thread.currentThread(), new RuntimeException("while open"));
        });
        for (int i = 0; i < 10; i++) {
            reporter[0].uncaughtException(Thread.currentThread(), new RuntimeException("error " + i));
            flushEventThread();
        }
        assertEquals(Main.ErrorReporter.MAX_DIALOGS, dialogs.size());
        assertTrue(dialogs.stream().noneMatch(d -> d.contains("while open")), dialogs.toString());
    }

    @Test
    @DisplayName("a long or empty error text still makes a short, readable message")
    void messageText() {
        String longText = "x".repeat(5000);
        String m = Main.ErrorReporter.message(new RuntimeException(longText));
        assertTrue(m.length() < 400, "short: " + m.length());
        assertTrue(Main.ErrorReporter.message(new OutOfMemoryError()).startsWith("Something went wrong: OutOfMemoryError\n"));
    }

    private void record(String message) {
        assertTrue(SwingUtilities.isEventDispatchThread(), "shown on the event thread");
        dialogs.add(message);
    }

    private static void flushEventThread() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }
}
