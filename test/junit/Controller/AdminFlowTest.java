package Controller;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.Game;
import Model.GameSetup;
import Model.HistoryFile;
import Model.ManualClock;
import Model.PlayerColor;
import View.AdminLoginPanel;
import View.RoundButton;
import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T2.11 in the real app: Manage Questions asks for the admin login, only a logged-in admin reaches the management
 * screen, the controller checks it on every way in (NFR-05), and leaving logs out (FR-48). Uses the predefined admin
 * on a fresh admin file in a temp folder, and a clock moved by hand for the lockout.
 */
@DisplayName("Admin login in the app (FR-43, FR-48, NFR-05, NFR-06)")
class AdminFlowTest {

    @TempDir
    Path dir;

    private final ManualClock clock = new ManualClock();
    private Path historyFile;
    private AppController app;
    private AdminLoginPanel login;

    @BeforeEach
    void app() {
        historyFile = dir.resolve("history.csv");
        AdminAuth auth = new AdminAuth(new AdminAccountFile(dir.resolve(AdminAccountFile.FILE_NAME)), clock);
        app = new AppController(new HistoryFile(historyFile), auth);
        app.adminController().setLoginExecutor(Runnable::run);
        login = app.adminLoginPanel();
    }

    private void logIn(String username, String password) {
        try {
            SwingUtilities.invokeAndWait(() -> {
                type(username, password);
                click(login, "Log In");
            });
        } catch (InterruptedException | InvocationTargetException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    @DisplayName("login disables the form while authentication is queued and opens management on the event thread")
    void loginRunsInBackground() throws Exception {
        Queue<Runnable> tasks = new ArrayDeque<>();
        app.adminController().setLoginExecutor(tasks::add);
        AtomicBoolean enabledOnEventThread = new AtomicBoolean();
        SwingUtilities.invokeAndWait(() -> {
            click(app.menuPanel(), "Manage Questions");
            passwordField().addPropertyChangeListener("enabled", e -> {
                if (Boolean.TRUE.equals(e.getNewValue())) {
                    enabledOnEventThread.set(SwingUtilities.isEventDispatchThread());
                }
            });
        });
        logIn("test", "test123");

        SwingUtilities.invokeAndWait(() -> {
            assertTrue(app.isShowing(AppController.ADMIN_LOGIN));
            assertFalse(app.adminController().isLoggedIn());
            assertTrue(login.getMessage().contains("Signing in"));
            for (Component c : all(login)) {
                if (c instanceof JTextField || c instanceof RoundButton) {
                    assertFalse(c.isEnabled());
                }
            }
            app.adminController().submit();
        });
        assertTrue(Files.notExists(dir.resolve(AdminAccountFile.FILE_NAME)), "the worker has not run yet");
        assertEquals(1, tasks.size(), "there is only one pending attempt");
        tasks.remove().run();

        SwingUtilities.invokeAndWait(() -> {
            assertTrue(app.isShowing(AppController.ADMIN));
            assertTrue(enabledOnEventThread.get());
            assertTrue(passwordField().isEnabled());
        });
    }

    /** Types into the login screen's own fields, as a user would. */
    private void type(String username, String password) {
        for (Component c : all(login)) {
            if (c instanceof JPasswordField p) {
                p.setText(password);
            } else if (c instanceof JTextField t) {
                t.setText(username);
            }
        }
    }

    @Test
    @DisplayName("Manage Questions opens the login, not the management screen")
    void manageQuestionsAsksForLogin() {
        click(app.menuPanel(), "Manage Questions");
        assertTrue(app.isShowing(AppController.ADMIN_LOGIN));
        assertFalse(app.adminController().isLoggedIn());
    }

    @Test
    @DisplayName("without a login the controller refuses management, whatever calls it")
    void refusedWithoutLogin() {
        AdminController admin = app.adminController();
        assertThrows(SecurityException.class, admin::showManagement);
        assertThrows(SecurityException.class, admin::requireAdmin);
        assertFalse(app.isShowing(AppController.ADMIN));
    }

    @Test
    @DisplayName("a wrong login stays on the login screen with one message for any mistake; the password field empties")
    void wrongLogin() {
        click(app.menuPanel(), "Manage Questions");
        logIn("test", "wrong");
        String wrongPassword = login.getMessage();
        logIn("nobody", "test123");
        String wrongName = login.getMessage();
        logIn("TEST", "TEST123");
        assertEquals(AdminController.WRONG, wrongPassword);
        assertEquals(wrongPassword, wrongName);
        assertEquals(wrongPassword, login.getMessage());
        assertFalse(wrongPassword.contains("test123") || wrongPassword.contains("nobody"));
        assertTrue(app.isShowing(AppController.ADMIN_LOGIN));
        assertEquals(0, passwordField().getPassword().length, "the password field is emptied after each try");
        assertThrows(SecurityException.class, app.adminController()::requireAdmin);
    }

    @Test
    @DisplayName("empty fields ask for both, without counting as a try")
    void blank() {
        click(app.menuPanel(), "Manage Questions");
        logIn("", "");
        assertEquals(AdminController.BLANK, login.getMessage());
        assertTrue(app.isShowing(AppController.ADMIN_LOGIN));
    }

    @Test
    @DisplayName("spaces typed around the username on the login screen are ignored: \" test \" / test123 logs in")
    void usernameSpacesIgnored() {
        click(app.menuPanel(), "Manage Questions");
        logIn(" test ", "test123");
        assertTrue(app.isShowing(AppController.ADMIN));
        assertDoesNotThrow(app.adminController()::requireAdmin);
    }

    @Test
    @DisplayName("test / test123 opens management; Log Out goes to the menu and ends the login; coming back asks again")
    void logInAndOut() {
        click(app.menuPanel(), "Manage Questions");
        logIn("test", "test123");
        assertTrue(app.isShowing(AppController.ADMIN));
        assertDoesNotThrow(app.adminController()::requireAdmin);
        assertEquals("", login.getUsername(), "the login fields are cleared");

        click(app.adminPanel(), "Log Out");
        assertTrue(app.isShowing(AppController.MENU));
        assertFalse(app.adminController().isLoggedIn());
        assertThrows(SecurityException.class, app.adminController()::requireAdmin);
        assertThrows(SecurityException.class, app.adminController()::showManagement);

        click(app.menuPanel(), "Manage Questions");
        assertTrue(app.isShowing(AppController.ADMIN_LOGIN), "a new login is needed (FR-48)");
        logIn("test", "test123");
        assertTrue(app.isShowing(AppController.ADMIN));
    }

    @Test
    @DisplayName("opening the login again ends a live login, even when called straight on the controller")
    void reopeningEndsTheLogin() {
        click(app.menuPanel(), "Manage Questions");
        logIn("test", "test123");
        AdminController admin = app.adminController();
        assertDoesNotThrow(admin::requireAdmin);

        admin.open();
        assertFalse(admin.isLoggedIn());
        assertTrue(app.isShowing(AppController.ADMIN_LOGIN));
        assertThrows(SecurityException.class, admin::requireAdmin);
        assertThrows(SecurityException.class, admin::showManagement);

        logIn("test", "test123");
        assertTrue(app.isShowing(AppController.ADMIN));
        assertDoesNotThrow(admin::requireAdmin);
    }

    @Test
    @DisplayName("going back to the main menu any other way also ends the login")
    void menuEndsTheLogin() {
        click(app.menuPanel(), "Manage Questions");
        logIn("test", "test123");
        app.showMenu();
        assertFalse(app.adminController().isLoggedIn());
        assertThrows(SecurityException.class, app.adminController()::requireAdmin);
    }

    @Test
    @DisplayName("Back on the login screen returns to the menu and clears what was typed")
    void back() {
        click(app.menuPanel(), "Manage Questions");
        type("test", "test1");
        click(login, "Back");
        assertTrue(app.isShowing(AppController.MENU));
        assertEquals("", login.getUsername());
        assertEquals(0, passwordField().getPassword().length);
    }

    @Test
    @DisplayName("5 wrong logins lock the login for 60 seconds, even for the right password; then it works")
    void lockout() {
        click(app.menuPanel(), "Manage Questions");
        for (int i = 0; i < 4; i++) {
            logIn("test", "guess" + i);
            assertEquals(AdminController.WRONG, login.getMessage());
        }
        logIn("test", "guess4");
        assertEquals(AdminController.lockedMessage(60), login.getMessage());
        clock.advance(Duration.ofSeconds(30));
        logIn("test", "test123");
        assertEquals(AdminController.lockedMessage(30), login.getMessage());
        assertTrue(app.isShowing(AppController.ADMIN_LOGIN));
        assertFalse(login.getMessage().contains("username") || login.getMessage().contains("password"),
                "the lock message doesn't say which one was wrong");
        clock.advance(Duration.ofSeconds(30));
        logIn("test", "test123");
        assertTrue(app.isShowing(AppController.ADMIN));
    }

    @Test
    @DisplayName("the lock isn't cleared by leaving the login screen and coming back")
    void lockSurvivesLeaving() {
        click(app.menuPanel(), "Manage Questions");
        for (int i = 0; i < 5; i++) {
            logIn("test", "guess" + i);
        }
        click(login, "Back");
        click(app.menuPanel(), "Manage Questions");
        logIn("test", "test123");
        assertTrue(app.isShowing(AppController.ADMIN_LOGIN));
        assertEquals(AdminController.lockedMessage(60), login.getMessage());
    }

    /*
     * Changed by T2.12. Until T2.12 the management screen had no question list at all, and this test checked that it
     * showed no questions or answers. T2.12 adds the list (FR-44), so the test now checks what FR-43 asks: questions
     * and answers are on the screen only while the admin is logged in, and none are left after logging out.
     */
    @Test
    @DisplayName("questions and answers are shown only to the logged-in admin, and taken off the screen at log out (FR-43)")
    void questionsOnlyWhileLoggedIn() {
        assertEquals(0, app.adminPanel().getRowCount(), "nothing before any login");
        click(app.menuPanel(), "Manage Questions");
        assertEquals(0, app.adminPanel().getRowCount(), "nothing on the login screen");
        logIn("test", "wrong");
        assertEquals(0, app.adminPanel().getRowCount(), "nothing after a wrong login");

        logIn("test", "test123");
        assertTrue(app.adminPanel().getRowCount() > 0, "the logged-in admin sees the questions");

        click(app.adminPanel(), "Log Out");
        assertEquals(0, app.adminPanel().getRowCount());
        for (Component c : all(app.adminPanel())) {
            if (c instanceof JTextComponent t) {
                assertEquals("", t.getText(), "no question or answer is left in the form");
            }
        }
    }

    @Test
    @DisplayName("logging in and out writes only admin.txt: no history or question file is touched")
    void onlyTheAdminFile() throws IOException {
        click(app.menuPanel(), "Manage Questions");
        logIn("test", "wrong");
        logIn("test", "test123");
        click(app.adminPanel(), "Log Out");
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(AdminAccountFile.FILE_NAME), files.map(p -> p.getFileName().toString()).toList());
        }
        assertFalse(Files.readString(dir.resolve(AdminAccountFile.FILE_NAME)).contains("test123"));
    }

    /** PK-5: the predefined admin used to be kept in memory without a word when admin.txt couldn't be written. */
    @Test
    @DisplayName("admin.txt that can't be written: the login works and the management screen says it isn't saved")
    void unwritableAdminFileIsReported() {
        AdminAuth auth = new AdminAuth(new AdminAccountFile(dir.resolve("no-such-folder").resolve(AdminAccountFile.FILE_NAME)), clock);
        app = new AppController(new HistoryFile(historyFile), auth);
        app.adminController().setLoginExecutor(Runnable::run);
        login = app.adminLoginPanel();
        click(app.menuPanel(), "Manage Questions");
        logIn("test", "test123");
        assertTrue(app.isShowing(AppController.ADMIN));
        String message = app.adminPanel().getMessage();
        assertTrue(message.startsWith("admin.txt couldn't be created") && message.contains("isn't saved"), message);
    }

    @Test
    @DisplayName("playing needs no login, and a game after logging out has no admin rights")
    void gameplayWithoutLogin() {
        click(app.menuPanel(), "New Game");
        assertTrue(app.isShowing(AppController.SETUP));
        assertFalse(app.adminController().isLoggedIn());

        click(app.menuPanel(), "Manage Questions");
        logIn("test", "test123");
        click(app.adminPanel(), "Log Out");

        GameSetup setup = new GameSetup();
        setup.addPlayer("Mor", PlayerColor.GREEN);
        setup.addPlayer("Noy", PlayerColor.YELLOW);
        Game game = setup.createGame();
        game.start();
        GameController gc = app.gameController();
        gc.setStepDelay(0);
        gc.start(game);
        gc.roll();
        assertNotNull(game.getLastRoll(), "the game rolls without any login");
        gc.stop();
        assertThrows(SecurityException.class, app.adminController()::requireAdmin);
    }

    private JPasswordField passwordField() {
        return all(login).stream().filter(c -> c instanceof JPasswordField).map(c -> (JPasswordField) c)
                .findFirst().orElseThrow();
    }

    private static void click(Container root, String text) {
        for (Component c : all(root)) {
            if (c instanceof RoundButton b && text.equals(b.getText())) {
                b.doClick();
                return;
            }
        }
        throw new IllegalStateException("no button " + text);
    }

    private static List<Component> all(Container root) {
        List<Component> found = new ArrayList<>();
        for (Component c : root.getComponents()) {
            found.add(c);
            if (c instanceof Container k) {
                found.addAll(all(k));
            }
        }
        return found;
    }
}
