package Controller;

import Model.AdminAuth;
import Model.QuestionStore;
import View.AdminLoginPanel;
import View.AdminPanel;
import View.MainFrame;

import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * The question management screens (admin login, then the question table) in a window of their own, so any front end
 * can offer them. It is the same screens and the same {@link AdminController} as in the main window: one
 * implementation of the admin rules (FR-40 to FR-48).
 */
public final class AdminWindow {

    /** The window opened with the game's own login, or null. */
    private static volatile MainFrame mine;

    /** The window that asked for the login itself, or null. */
    private static volatile MainFrame asked;

    private AdminWindow() {
    }

    /**
     * Opens the admin login in a new window, for the questions of {@code bank}. The login ends with the window. Safe to
     * call from any thread.
     */
    public static void ask(AdminAuth login, QuestionStore bank) {
        SwingUtilities.invokeLater(() -> {
            if (asked != null && asked.isDisplayable()) {
                asked.toFront();
                return;
            }
            asked = show(login, bank, false);
        });
    }

    /**
     * For an admin who is signed in to the game: opens the questions at once, and does nothing for anyone else. Log Out
     * or closing the window ends only the window, never the game's sign-in; when the admin signs out of the game,
     * {@link #close()} takes the window away. Safe to call from any thread.
     */
    public static void open(AdminAuth alreadyIn, QuestionStore bank) {
        SwingUtilities.invokeLater(() -> {
            if (alreadyIn.isLoggedIn()) { // still
                if (mine != null) {
                    mine.dispose();
                }
                mine = show(borrowed(alreadyIn), bank, true);
            }
        });
    }

    /** Closes the question windows that are open: the login they were opened with is over. */
    public static void close() {
        if (mine != null || asked != null) {
            SwingUtilities.invokeLater(() -> {
                if (mine != null) {
                    mine.dispose();
                    mine = null;
                }
                if (asked != null) {
                    asked.dispose();
                    asked = null;
                }
            });
        }
    }

    private static MainFrame show(AdminAuth auth, QuestionStore bank, boolean loggedIn) {
        MainFrame frame = new MainFrame();
        AdminLoginPanel login = new AdminLoginPanel();
        AdminPanel panel = new AdminPanel();
        frame.addScreen(AppController.ADMIN_LOGIN, login);
        frame.addScreen(AppController.ADMIN, panel);
        AdminController admin = new AdminController(auth, bank, login, panel, frame::showScreen, frame::dispose);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                admin.endSession(); // however it was closed
            }
        });
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setTitle("Manage Questions");
        if (loggedIn) {
            admin.showManagement();
        } else {
            admin.open();
        }
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        return frame;
    }

    /**
     * The game's login as one window sees it: open as long as the game's is, but logging out here ends it only here.
     * Every question action still asks the game's login first (NFR-05).
     */
    static AdminAuth borrowed(AdminAuth game) {
        return new AdminAuth(null) {
            private volatile boolean left;

            @Override
            public synchronized Attempt logIn(String username, char[] password) {
                throw new IllegalStateException("this window has no login");
            }

            @Override
            public boolean isLoggedIn() {
                return !left && game.isLoggedIn();
            }

            @Override
            public synchronized void logOut() {
                left = true;
            }

            @Override
            public void requireLoggedIn() {
                if (!isLoggedIn()) {
                    throw new SecurityException("only the logged-in admin can do this");
                }
            }
        };
    }
}
