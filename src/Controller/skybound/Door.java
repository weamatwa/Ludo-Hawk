package Controller.skybound;

import Analysis.account.Accounts;
import Analysis.account.Accounts.Problem;
import Analysis.account.Session;
import Analysis.league.Careers;
import Controller.AdminWindow;
import Model.AdminAccountFile;
import Model.AdminAuth;

import java.time.Clock;
import java.util.Arrays;

/**
 * Signing in and up: the one admin login of the game ({@link AdminAuth}, with its own lockout) and the players'
 * accounts behind the same two fields. A wrong admin password gets the same answer, after the same time, as any other
 * wrong password, so the admin's name isn't given away.
 * <p>
 * {@link #signIn}, {@link #signInSeat}, {@link #signUp} and {@link #changePassword} take about 0.2 s: call them on a
 * background thread. They clear the passwords they are given. The {@link Session} isn't changed here: the caller does
 * that on the screen's thread with the result.
 */
final class Door {

    /**
     * What came of it.
     *
     * @param kind PLAYER or ADMIN when it worked, else NONE
     * @param name the name as its owner wrote it, or null when it didn't work
     * @param secondsLeft how long to wait, for {@link Problem#WAIT}
     * @param saved false when a new account or password works now but couldn't be written to the disk
     * @param note something about the admin file that needs attention, or null; it never tells the admin's name
     */
    record SignIn(Problem problem, Session.Kind kind, String name, long secondsLeft, boolean saved, String note) {

        boolean ok() {
            return problem == Problem.NONE;
        }
    }

    private final Accounts accounts;
    private final AccountStore store;
    private final AdminAccountFile adminFile;
    private final AdminAuth admin;

    Door(Accounts accounts, AccountStore store, AdminAccountFile adminFile) {
        this(accounts, store, adminFile, Clock.systemUTC());
    }

    /** The tests move the clock by hand. */
    Door(Accounts accounts, AccountStore store, AdminAccountFile adminFile, Clock clock) {
        this.accounts = accounts;
        this.store = store;
        this.adminFile = adminFile;
        this.admin = new AdminAuth(adminFile, clock);
    }

    /** The main sign-in, for a player or the admin. An admin who was signed in is signed out first. */
    SignIn signIn(String name, char[] password) {
        signOut();
        AdminAccountFile.Loaded file = adminFile.load();
        if (!isAdminName(file, name)) {
            SignIn s = signInSeat(name, password);
            // said for every wrong name while the admin file is damaged, so it tells nothing about names
            return s.problem() != Problem.WRONG || file.ok() ? s
                    : new SignIn(s.problem(), s.kind(), null, 0, true, file.error());
        }
        try {
            AdminAuth.Attempt a = admin.logIn(name, password);
            return switch (a.result()) {
                case LOGGED_IN -> new SignIn(Problem.NONE, Session.Kind.ADMIN, file.credential().getUsername(), 0, true,
                        a.warning());
                case LOCKED -> new SignIn(Problem.WAIT, Session.Kind.NONE, null, a.secondsLeft(), true, null);
                case WRONG, BLANK -> failed(Problem.WRONG, name);
                case UNAVAILABLE -> new SignIn(Problem.WRONG, Session.Kind.NONE, null, 0, true, a.problem());
            };
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }

    /** Somebody else at this computer signs in to their seat: players only, and whoever is signed in stays so. */
    SignIn signInSeat(String name, char[] password) {
        store.refresh(accounts);
        Problem p = accounts.signIn(name, password);
        return p == Problem.NONE ? player(name, true) : failed(p, name);
    }

    /** Makes an account and saves it. Whoever signs up is signed in with it. */
    SignIn signUp(String name, char[] password) {
        store.refresh(accounts);
        Problem p = accounts.signUp(name, password, this::isReserved);
        return p == Problem.NONE ? player(name, store.save(accounts)) : failed(p, name);
    }

    SignIn changePassword(String name, char[] old, char[] next) {
        store.refresh(accounts);
        Problem p = accounts.changePassword(name, old, next);
        return p == Problem.NONE ? player(name, store.save(accounts)) : failed(p, name);
    }

    private SignIn player(String name, boolean saved) {
        return new SignIn(Problem.NONE, Session.Kind.PLAYER, accounts.written(name), 0, saved, null);
    }

    private SignIn failed(Problem p, String name) {
        return new SignIn(p, Session.Kind.NONE, null, p == Problem.WAIT ? accounts.secondsLeft(name) : 0, true, null);
    }

    /** Whether this is the admin's username (capitals don't matter), so nobody can sign up with it. */
    boolean isReserved(String name) {
        return isAdminName(adminFile.load(), name);
    }

    private static boolean isAdminName(AdminAccountFile.Loaded file, String name) {
        return file.ok() && Careers.key(file.credential().getUsername()).equals(Careers.key(name));
    }

    /** The admin's login, for {@link AdminWindow#open(AdminAuth)}. */
    AdminAuth admin() {
        return admin;
    }

    /** Ends the admin's login, if there is one, and closes the question window that was opened with it. */
    void signOut() {
        admin.logOut();
        AdminWindow.close();
    }
}
