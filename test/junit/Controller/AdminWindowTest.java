package Controller;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.QuestionBankFile;
import View.AdminLoginPanel;
import View.AdminPanel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The question window of an admin who is already signed in to the game. No window is shown. */
class AdminWindowTest {

    @TempDir
    Path dir;

    /** The game's login, switched by hand: the password check has its own tests. */
    private static final class GameLogin extends AdminAuth {
        private boolean in = true;

        GameLogin() {
            super((AdminAccountFile) null);
        }

        @Override
        public boolean isLoggedIn() {
            return in;
        }

        @Override
        public synchronized void logOut() {
            in = false;
        }
    }

    private final GameLogin game = new GameLogin();
    private final List<String> shown = new ArrayList<>();

    private AdminController window() {
        return new AdminController(AdminWindow.borrowed(game), new QuestionBankFile(dir.resolve("questions.csv")),
                new AdminLoginPanel(), new AdminPanel(), shown::add, () -> shown.add("closed"));
    }

    @Test
    @DisplayName("the questions show at once, and Log Out ends the window but not the game's sign-in")
    void logOut() {
        AdminController admin = window();
        admin.showManagement();
        admin.logOut();
        assertEquals(List.of(AppController.ADMIN, "closed"), shown);
        assertThrows(SecurityException.class, admin::reload);
        assertTrue(game.isLoggedIn());
        window().showManagement();
    }

    @Test
    @DisplayName("signing out of the game ends the window's access too")
    void gameSignsOut() {
        AdminController admin = window();
        admin.showManagement();
        game.logOut();
        assertFalse(admin.isLoggedIn());
        assertThrows(SecurityException.class, admin::reload);
        assertThrows(SecurityException.class, () -> window().showManagement());
    }
}
