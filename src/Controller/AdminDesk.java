package Controller;

import Model.AdminAuth;
import Model.QuestionStore;
import View.AdminLoginView;
import View.AdminView;

import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Question management for a front end with screens of its own. It is the same {@link AdminController} as in the classic
 * game: one implementation of the admin rules (FR-43 to FR-48), whatever they look like. Everything here is called on the
 * thread of the screens.
 */
public final class AdminDesk {

    private final AdminController admin;

    private AdminDesk(AdminController admin) {
        this.admin = admin;
    }

    /**
     * Asks for the admin's login first, then shows the questions of {@code bank}.
     *
     * @param show called with true when the questions are to be seen, with false for the login
     * @param leave called when the admin leaves; the login has ended by then
     * @param screenThread brings an answer to the thread of the screens
     */
    public static AdminDesk ask(AdminAuth login, QuestionStore bank, AdminLoginView form, AdminView view,
            Consumer<Boolean> show, Runnable leave, Executor screenThread) {
        AdminDesk desk = desk(login, bank, form, view, show, leave, screenThread);
        desk.admin.open();
        return desk;
    }

    /**
     * For an admin who is signed in to the game: shows the questions at once. Leaving them doesn't end the game's
     * sign-in.
     *
     * @return null for anyone else; then nothing is shown
     */
    public static AdminDesk open(AdminAuth alreadyIn, QuestionStore bank, AdminLoginView form, AdminView view,
            Consumer<Boolean> show, Runnable leave, Executor screenThread) {
        if (!alreadyIn.isLoggedIn()) {
            return null;
        }
        AdminDesk desk = desk(borrowed(alreadyIn), bank, form, view, show, leave, screenThread);
        desk.admin.showManagement();
        return desk;
    }

    private static AdminDesk desk(AdminAuth auth, QuestionStore bank, AdminLoginView form, AdminView view,
            Consumer<Boolean> show, Runnable leave, Executor screenThread) {
        return new AdminDesk(new AdminController(auth, bank, form, view,
                screen -> show.accept(screen.equals(AppController.ADMIN)), leave, screenThread));
    }

    /** Ends the login and takes the questions off the screen, however it was left. */
    public void close() {
        admin.endSession();
    }

    /**
     * The game's login as the question management sees it: open as long as the game's is, but logging out here ends it
     * only here. Every question action still asks the game's login first (NFR-05).
     */
    static AdminAuth borrowed(AdminAuth game) {
        return new AdminAuth(null) {
            private volatile boolean left;

            @Override
            public synchronized Attempt logIn(String username, char[] password) {
                throw new IllegalStateException("there is no login here");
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
