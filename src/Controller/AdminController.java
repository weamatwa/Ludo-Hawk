package Controller;

import Model.AdminAuth;
import View.AdminLoginPanel;
import View.AdminPanel;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Question management behind the admin login (FR-43, FR-48, NFR-05, NFR-06). Manage Questions opens the login; only a
 * logged-in admin gets the management screen, and leaving it logs out, so coming back needs a new login.
 * <p>
 * The check is made here, on every way into management, not by hiding buttons. The question actions added later
 * (FR-44 to FR-47) must each start with {@link #requireAdmin()}.
 */
public class AdminController {

    static final String WRONG = "Wrong username or password.";
    static final String BLANK = "Enter the username and password.";

    private final AdminAuth auth;
    private final AdminLoginPanel login;
    private final AdminPanel panel;
    private final Consumer<String> showScreen;
    private final Runnable toMenu;

    AdminController(AdminAuth auth, AdminLoginPanel login, AdminPanel panel, Consumer<String> showScreen,
            Runnable toMenu) {
        this.auth = auth;
        this.login = login;
        this.panel = panel;
        this.showScreen = showScreen;
        this.toMenu = toMenu;
        login.onLogIn(e -> submit());
        login.onBack(e -> leaveLogin());
        panel.onLogOut(e -> logOut());
    }

    /** Manage Questions on the main menu: always asks for the login (FR-48). */
    void open() {
        auth.logOut();
        login.clear();
        showScreen.accept(AppController.ADMIN_LOGIN);
        login.focusUsername();
    }

    /** Log In: checks the fields with the model, never in the screen. */
    void submit() {
        char[] password = login.takePassword();
        AdminAuth.Attempt attempt;
        try {
            attempt = auth.logIn(login.getUsername(), password);
        } finally {
            Arrays.fill(password, '\0');
        }
        switch (attempt.result()) {
            case LOGGED_IN -> {
                login.clear();
                showManagement();
            }
            case WRONG -> login.showMessage(WRONG);
            case BLANK -> login.showMessage(BLANK);
            case LOCKED -> login.showMessage(lockedMessage(attempt.secondsLeft()));
            case UNAVAILABLE -> login.showMessage("Can't log in: " + attempt.problem() + ".");
        }
    }

    static String lockedMessage(long seconds) {
        return "Too many failed attempts. Try again in " + seconds + (seconds == 1 ? " second." : " seconds.");
    }

    /** Shows the management screen, only to the logged-in admin. */
    void showManagement() {
        requireAdmin();
        showScreen.accept(AppController.ADMIN);
    }

    /**
     * Every management action calls this first.
     *
     * @throws SecurityException if the admin isn't logged in
     */
    void requireAdmin() {
        auth.requireLoggedIn();
    }

    /** Log Out on the management screen: the login ends and the main menu comes back. */
    void logOut() {
        auth.logOut();
        toMenu.run();
    }

    /** Ends any admin login without changing the screen; the app calls it whenever the main menu is shown. */
    void endSession() {
        auth.logOut();
    }

    private void leaveLogin() {
        login.clear();
        toMenu.run();
    }

    boolean isLoggedIn() {
        return auth.isLoggedIn();
    }
}
