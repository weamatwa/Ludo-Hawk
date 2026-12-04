package Controller;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Entry point of the game. */
public class Main {

    public static void main(String[] args) {
        installErrorHandler(Main::showError);
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // default look and feel is fine too
        }
        SwingUtilities.invokeLater(() -> new AppController().start());
    }

    /**
     * Sends every error nobody caught, on any thread including the Swing event thread, to {@code dialog} (PK-4).
     * Started with javaw there is no console, so without this an unexpected error would go unseen. Returns the handler
     * so the tests can call it directly.
     */
    static ErrorReporter installErrorHandler(Consumer<String> dialog) {
        ErrorReporter reporter = new ErrorReporter(dialog);
        Thread.setDefaultUncaughtExceptionHandler(reporter);
        return reporter;
    }

    private static void showError(String message) {
        JOptionPane.showMessageDialog(null, message, "Ludo", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Tells the players about an unexpected error in a short message on the event thread. An error that repeats (say,
     * on every timer tick) is shown once, only one message is open at a time, and after {@link #MAX_DIALOGS} messages
     * the rest only go to the console, so a broken screen can't bury the players in dialogs.
     */
    static final class ErrorReporter implements Thread.UncaughtExceptionHandler {

        static final int MAX_DIALOGS = 3;
        private static final int MAX_DETAIL = 200;

        private final Consumer<String> dialog;
        private final Set<String> shown = new HashSet<>();
        private boolean open;

        ErrorReporter(Consumer<String> dialog) {
            this.dialog = dialog;
        }

        @Override
        public void uncaughtException(Thread thread, Throwable error) {
            error.printStackTrace();
            String message = message(error);
            synchronized (this) {
                if (open || shown.size() >= MAX_DIALOGS || !shown.add(message)) {
                    return;
                }
                open = true;
            }
            SwingUtilities.invokeLater(() -> {
                try {
                    dialog.accept(message);
                } catch (RuntimeException e) {
                    e.printStackTrace();
                } finally {
                    synchronized (this) {
                        open = false;
                    }
                }
            });
        }

        /** What the players read: what went wrong in one line, and what to do. */
        static String message(Throwable error) {
            String detail = error.getMessage() == null ? "" : ": " + error.getMessage().strip();
            if (detail.length() > MAX_DETAIL) {
                detail = detail.substring(0, MAX_DETAIL) + "...";
            }
            return "Something went wrong: " + error.getClass().getSimpleName() + detail
                    + "\nThe game may not work as it should. If this happens again, close the game and start it again.";
        }
    }
}
