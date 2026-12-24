package Controller;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.QuestionBankFile;
import View.AdminLoginPanel;
import View.AdminPanel;
import View.MainFrame;

import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/**
 * The question management screens (admin login, then the question table) in a window of their own, so any front end
 * can offer them. It is the same screens and the same {@link AdminController} as in the main window: one
 * implementation of the admin rules (FR-40 to FR-48).
 */
public final class AdminWindow {

    /** The window opened with the game's own login, or null. */
    private static volatile MainFrame mine;

    /** The window with a login of its own, and that login; only used on Swing's thread. */
    private static MainFrame asked;
    private static AdminAuth login;

    private AdminWindow() {
    }

    /** Opens the admin login in a new window. Safe to call from any thread. */
    public static void open() {
        SwingUtilities.invokeLater(() -> {
            if (asked != null && asked.isDisplayable()) {
                asked.toFront();
                return;
            }
            if (login == null) { // one for all windows: opening a new one gives no new tries
                login = new AdminAuth(new AdminAccountFile(AdminAccountFile.defaultPath()));
            }
            login.logOut();
            asked = show(login, false);
        });
    }

    /**
     * For an admin who is signed in to the game: opens the questions at once. Anyone else gets the login, as in
     * {@link #open()}. Log Out or closing the window ends only the window, never the game's sign-in; when the admin
     * signs out of the game, {@link #close()} takes the window away. Safe to call from any thread.
     */
    public static void open(AdminAuth alreadyIn) {
        if (!alreadyIn.isLoggedIn()) {
            open();
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (alreadyIn.isLoggedIn()) { // still
                if (mine != null) {
                    mine.dispose();
                }
                mine = show(borrowed(alreadyIn), true);
            }
        });
    }

    /** Closes the window that was opened with the game's own login, if it is open. */
    public static void close() {
        if (mine != null) {
            SwingUtilities.invokeLater(() -> {
                if (mine != null) {
                    mine.dispose();
                    mine = null;
                }
            });
        }
    }

    private static MainFrame show(AdminAuth auth, boolean loggedIn) {
        MainFrame frame = new MainFrame();
        AdminLoginPanel login = new AdminLoginPanel();
        AdminPanel panel = new AdminPanel();
        frame.addScreen(AppController.ADMIN_LOGIN, login);
        frame.addScreen(AppController.ADMIN, panel);
        AdminController admin = new AdminController(auth, new QuestionBankFile(QuestionBankFile.defaultPath()), login,
                panel, frame::showScreen, frame::dispose);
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
