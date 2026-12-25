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
import java.util.function.Supplier;

/**
 * Signing in and up: the one admin login of the game ({@link AdminAuth}, with its own lockout) and the players'
 * accounts behind the same two fields. A wrong admin password gets the same answer as any other wrong password. The
 * admin's password is checked by the online database, so without a connection that sign-in says so; players sign in
 * on this computer.
 * <p>
 * {@link #signIn}, {@link #signInSeat}, {@link #signUp} and {@link #changePassword} take about 0.2 s, and the admin's
 * login as long as the network does: call them on a background thread. {@link #signOut} never waits, not even for a
 * login that is still being checked: that login is ended as soon as its answer comes. They clear the passwords they are
 * given. The {@link Session} isn't changed here: the caller does that on the screen's thread with the result.
 */
final class Door {

    /**
     * What came of it.
     *
     * @param kind PLAYER or ADMIN when it worked, else NONE
     * @param name the name as its owner wrote it, or null when it didn't work
     * @param secondsLeft how long to wait, for {@link Problem#WAIT}
     * @param saved false when a new account or password works now but couldn't be written to the disk
     * @param note something about the admin's login that needs attention, or null; it never tells the admin's name
     */
    record SignIn(Problem problem, Session.Kind kind, String name, long secondsLeft, boolean saved, String note) {

        boolean ok() {
            return problem == Problem.NONE;
        }
    }

    private final Accounts accounts;
    private final AccountStore store;
    private final AdminAuth admin;
    private final Supplier<SessionBank.AdminName> adminName;

    /** One login is checked at a time; held during the check, so never taken on the screen's thread. */
    private final Object checks = new Object();
    /** Guards the fields below; never held during a check. */
    private final Object lock = new Object();
    private boolean checking;
    /** Counts the logins and logouts of the admin: an answer for an older one ends that login. */
    private int newest;
    /** The admin's sign-in that is open, and its number. */
    private SignIn admitted;
    private int admittedAs;

    Door(Accounts accounts, AccountStore store, AdminAuth admin, Supplier<SessionBank.AdminName> adminName) {
        this.accounts = accounts;
        this.store = store;
        this.admin = admin;
        this.adminName = adminName;
    }

    /** With an admin file. The tests move the clock by hand. */
    Door(Accounts accounts, AccountStore store, AdminAccountFile adminFile, Clock clock) {
        this(accounts, store, new AdminAuth(adminFile, clock), () -> SessionBank.nameIn(adminFile));
    }

    /** The main sign-in, for a player or the admin. An admin who was signed in is signed out first. */
    SignIn signIn(String name, char[] password) {
        int mine = begin();
        AdminWindow.close();
        SessionBank.AdminName known = adminName.get();
        if (!isAdminName(known, name)) {
            SignIn s = signInSeat(name, password);
            // said for every wrong name while the admin isn't known, so it tells nothing about names
            return s.problem() != Problem.WRONG || known.problem() == null ? s
                    : new SignIn(s.problem(), s.kind(), null, 0, true, known.problem());
        }
        try {
            AdminAuth.Attempt a = check(mine, name, password);
            if (a == null) {
                return new SignIn(Problem.UNCHECKED, Session.Kind.NONE, null, 0, true, null);
            }
            return switch (a.result()) {
                case LOGGED_IN -> admit(mine, new SignIn(Problem.NONE, Session.Kind.ADMIN, known.name(), 0, true,
                        a.warning()));
                case LOCKED -> new SignIn(Problem.WAIT, Session.Kind.NONE, null, a.secondsLeft(), true, null);
                case WRONG, BLANK -> failed(Problem.WRONG, name);
                case UNAVAILABLE -> new SignIn(Problem.UNCHECKED, Session.Kind.NONE, null, 0, true, a.problem());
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

    /** Whether this is the admin's username, or the usual one while it isn't known, so nobody can sign up with it. */
    boolean isReserved(String name) {
        SessionBank.AdminName known = adminName.get();
        return isAdminName(known.name() != null ? known : new SessionBank.AdminName(SessionBank.USUAL_ADMIN, null), name);
    }

    private static boolean isAdminName(SessionBank.AdminName admin, String name) {
        return admin.name() != null && Careers.key(admin.name()).equals(Careers.key(name));
    }

    // ---- the admin's login ------------------------------------------------------------------------------------------

    /** The admin's login, for {@link AdminWindow#open(AdminAuth, Model.QuestionStore)}. */
    AdminAuth admin() {
        return admin;
    }

    /**
     * The same login for a question window that asks for the password itself, with the same lockout. It ends with that
     * window, or when somebody signs in to or out of the game.
     */
    AdminAuth windowLogin() {
        return new AdminAuth((AdminAccountFile) null) {
            private volatile int mine = -1;

            @Override
            public Attempt logIn(String username, char[] password) {
                int number = begin();
                Attempt a = check(number, username, password);
                mine = a != null && a.result() == Result.LOGGED_IN ? number : -1;
                return a;
            }

            @Override
            public boolean isLoggedIn() {
                return isNewest(mine) && admin.isLoggedIn();
            }

            @Override
            public void logOut() {
                end(mine);
            }

            @Override
            public void requireLoggedIn() {
                if (!isLoggedIn()) {
                    throw new SecurityException("only the logged-in admin can do this");
                }
            }
        };
    }

    /** Ends the admin's login, if there is one, and closes the question window. */
    void signOut() {
        begin();
        AdminWindow.close();
    }

    /** Ends the admin's login that {@code in} brought, unless another one has taken its place. */
    void giveUp(SignIn in) {
        int mine;
        synchronized (lock) {
            if (in != admitted) {
                return;
            }
            mine = admittedAs;
        }
        end(mine);
    }

    private SignIn admit(int mine, SignIn in) {
        synchronized (lock) {
            admitted = in;
            admittedAs = mine;
        }
        return in;
    }

    private boolean isNewest(int number) {
        synchronized (lock) {
            return number == newest;
        }
    }

    /** Ends whatever login there is, and gives the next one its number. */
    private int begin() {
        synchronized (lock) {
            newest++;
            if (!checking) { // else the check itself ends it: logging out would wait for the network
                admin.logOut();
            }
            return newest;
        }
    }

    private void end(int number) {
        synchronized (lock) {
            if (number == newest) {
                begin();
            }
        }
    }

    /** Checks a login; null when it was given up before its answer came. */
    private AdminAuth.Attempt check(int mine, String name, char[] password) {
        synchronized (checks) {
            synchronized (lock) {
                if (mine != newest) {
                    return null;
                }
                checking = true;
            }
            AdminAuth.Attempt a = null;
            try {
                a = admin.logIn(name, password);
            } finally {
                synchronized (lock) {
                    checking = false;
                    if (mine != newest) {
                        admin.logOut();
                        a = null;
                    }
                }
            }
            return a;
        }
    }
}
