package Controller.skybound;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import Analysis.account.Accounts;
import Analysis.account.Session;
import Analysis.league.League;
import Analysis.store.Catalogue;
import Analysis.store.Item;
import Analysis.store.Loadout;
import Controller.AdminDesk;
import View.skybound.art.ArtKit;
import View.skybound.app.AccountSheet;
import View.skybound.app.QuestionsScreen;
import View.skybound.app.SeatSignIn;
import View.skybound.app.SkyboundShell;
import View.skybound.app.Ui;
import View.skybound.app.ViewSettings;
import View.skybound.app.WelcomeScreen;
import View.skybound.app.Words;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.layout.Region;

/**
 * Who is at this computer: the welcome screen, the account sheet and the sign-in at a seat, joined to the accounts and
 * the administrator's login. Everything here runs on the screen's thread; only the passwords are checked beside it.
 */
final class Reception {

    private final SkyboundApp app;
    private final SkyboundShell shell;
    private final Supplier<ViewSettings> settings;
    private final boolean measuring;
    private final Path folder;
    private final Session session = new Session();
    private final AccountStore store;
    private final Door door;
    private final SessionBank bank;
    private final WelcomeScreen welcome;
    private final QuestionsScreen questions;
    /** The question management while it is open, or null. */
    private AdminDesk desk;
    /** What the administrator wears; it is kept nowhere. */
    private Loadout look = Loadout.NONE;
    /** Counts the sign-ins and sign-outs, so a password that was checked too late changes nothing. */
    private int turn;

    Reception(SkyboundApp app, SkyboundShell shell, ArtKit art, Supplier<ViewSettings> settings, Path folder,
              boolean measuring, SessionBank bank) {
        this.app = app;
        this.shell = shell;
        this.settings = settings;
        this.measuring = measuring;
        this.folder = folder;
        store = new AccountStore(folder);
        Accounts accounts = store.load();
        this.bank = bank; // a measuring run has no real administrator
        door = new Door(accounts, store, bank.auth(), bank.admin());
        welcome = new WelcomeScreen(art, settings);
        questions = new QuestionsScreen(settings);
        welcome.setNameNote(this::note);
        welcome.onSignIn((name, password) -> check(() -> door.signIn(name, password), welcome, welcome::setBusy,
                welcome::showProblem, this::enter));
        welcome.onSignUp((name, password) -> check(() -> door.signUp(name, password), welcome, welcome::setBusy,
                welcome::showProblem, this::enter));
        welcome.onGuest(this::guest);
    }

    // ---- who it is ------------------------------------------------------------------------------------------------

    /** Nobody has said who is playing. In a measuring run that means: everybody's things count. */
    boolean isNobody() {
        return session.kind() == Session.Kind.NONE;
    }

    boolean isGuest() {
        return session.kind() == Session.Kind.GUEST;
    }

    boolean isPlayer() {
        return session.kind() == Session.Kind.PLAYER;
    }

    boolean isAdmin() {
        return session.kind() == Session.Kind.ADMIN;
    }

    boolean isAdmin(String name) {
        return session.isAdmin(name);
    }

    /** Whether finished games go to the history now. */
    boolean recordsGames() {
        return session.recordsGames();
    }

    boolean keeps(String name) {
        return measuring && isNobody() || session.keeps(name);
    }

    /** The player's or the administrator's name; empty for a guest. The administrator's never leaves this computer. */
    String name() {
        return session.name();
    }

    /** Everyone whose store can be opened now. */
    List<String> people() {
        return session.unlocked();
    }

    League shownLeague() {
        return session.shownLeague();
    }

    // ---- the administrator's things ---------------------------------------------------------------------------------

    Loadout look() {
        return look;
    }

    void wear(String id) {
        Item item = Catalogue.find(id).orElse(null);
        if (item != null) {
            var items = new java.util.EnumMap<Item.Kind, Item>(Item.Kind.class);
            items.putAll(look.items());
            items.put(item.kind(), item);
            look = new Loadout(items);
        }
    }

    void takeOff(Item.Kind kind) {
        var items = new java.util.EnumMap<Item.Kind, Item>(Item.Kind.class);
        items.putAll(look.items());
        items.remove(kind);
        look = new Loadout(items);
    }

    /** The question management: at once for the administrator, after a login for anyone else. */
    void questions() {
        leaveQuestions();
        Consumer<Boolean> show = in -> {
            questions.showLogin(!in);
            shell.show(questions);
            questions.focusFirst();
        };
        desk = isAdmin()
                ? AdminDesk.open(door.admin(), bank.store(), questions.signIn(), questions, show, app::showMenu,
                        Reception::onScreen)
                : AdminDesk.ask(door.windowLogin(), bank.store(), questions.signIn(), questions, show, app::showMenu,
                        Reception::onScreen);
    }

    /** Ends the question management, if it is open: nothing of the questions stays on its screen. */
    void leaveQuestions() {
        if (desk != null) {
            AdminDesk was = desk;
            desk = null;
            was.close();
        }
    }

    QuestionsScreen questionsScreen() {
        return questions;
    }

    private static void onScreen(Runnable task) {
        if (Platform.isFxApplicationThread()) {
            task.run();
        } else {
            Platform.runLater(task);
        }
    }

    // ---- coming and going -------------------------------------------------------------------------------------------

    /** Seats the player who was here last time, if there is one. */
    boolean remembered() {
        String name = store.remembered();
        if (name == null || name.isBlank() || door.isReserved(name)) {
            return false;
        }
        session.player(name);
        return true;
    }

    void guest() {
        leaveSeat();
        session.guest();
        app.seated();
    }

    /** "Who is playing?", at the start; from the menu there is a way back. */
    void show(boolean fromMenu) {
        welcome.onBack(fromMenu ? app::showMenu : null);
        welcome.clear();
        shell.show(welcome);
        welcome.showChoices();
    }

    void showSignIn() {
        show(true);
        welcome.showSignIn();
    }

    void showSignUp() {
        show(true);
        welcome.showSignUp();
    }

    WelcomeScreen welcome() {
        return welcome;
    }

    /** For a measuring run: an administrator of its own, in its temporary folder. */
    void testAdmin(String line) throws java.io.IOException {
        if (!measuring) {
            throw new IllegalStateException();
        }
        java.nio.file.Files.writeString(folder.resolve("admin.txt"), line);
    }

    private void leaveSeat() {
        turn++;
        door.signOut();
        session.signOut();
        look = Loadout.NONE;
    }

    private void signOut() {
        leaveSeat();
        store.remember(null);
        app.seated();
        show(false);
    }

    private void enter(Door.SignIn in) {
        if (in.kind() == Session.Kind.ADMIN) {
            session.admin(in.name());
            look = Loadout.NONE;
        } else {
            session.player(in.name());
            store.remember(in.name());
        }
        app.seated();
        tell(in);
    }

    /** What went wrong beside a sign-in that worked. */
    private void tell(Door.SignIn in) {
        String text = !in.saved() ? "The account works now, but it couldn't be saved. Is the disk full, or the folder "
                + "read-only?" : in.note();
        if (text != null) {
            shell.confirm("Account", text, "OK", "Close", () -> { }, () -> { });
        }
    }

    // ---- the account sheet and the seats -----------------------------------------------------------------------------

    void openAccount() {
        AccountSheet body = new AccountSheet(settings);
        Region[] own = new Region[1];
        own[0] = shell.sheet(AccountSheet.TITLE, body, Ui.button("Close", "quiet", () -> shell.closeSheet(own[0])));
        Region sheet = own[0];
        fill(body);
        body.onSignIn(() -> {
            shell.closeSheet(sheet);
            showSignIn();
        });
        body.onSignUp(() -> {
            shell.closeSheet(sheet);
            showSignUp();
        });
        body.onSignOut(() -> {
            shell.closeSheet(sheet);
            signOut();
        });
        body.onQuestions(this::questions);
        body.onRank(title -> {
            session.showLeague(Arrays.stream(League.values()).filter(l -> l.title().equals(title)).findFirst()
                    .orElse(null));
            fill(body);
        });
        body.onChangePassword((old, next) -> check(() -> door.changePassword(session.name(), old, next), body,
                body::setBusy, body::showProblem, in -> {
                    body.showChanged();
                    tell(in);
                }));
        body.focusFirst();
    }

    private void fill(AccountSheet body) {
        League shown = session.shownLeague();
        body.setData(new AccountSheet.Data(session.name(), isAdmin(), coins(), app.rankText(session.name()),
                Arrays.stream(League.values()).map(League::title).toList(), shown == null ? "" : shown.title()));
    }

    /** The coins of whoever is signed in, as written. */
    String coins() {
        return isAdmin() ? "∞" : isPlayer() ? String.format(java.util.Locale.ROOT, "%,d",
                app.wallet().coins(session.name())) : "";
    }

    /** Another player at this computer signs in to a seat; {@code done} gets the name as its owner writes it. */
    void openSeat(String name, Consumer<String> done) {
        SeatSignIn body = new SeatSignIn(settings, name, false);
        Region[] own = new Region[1];
        own[0] = shell.sheet(SeatSignIn.TITLE, body, Ui.button("Close", "quiet", () -> shell.closeSheet(own[0])));
        Region sheet = own[0];
        body.setNameNote(this::note);
        Consumer<Door.SignIn> in = s -> {
            shell.closeSheet(sheet);
            session.unlock(s.name());
            done.accept(s.name());
            tell(s);
        };
        body.onSignIn((n, p) -> check(() -> door.signInSeat(n, p), body, body::setBusy, body::showProblem, in));
        body.onSignUp((n, p) -> check(() -> door.signUp(n, p), body, body::setBusy, body::showProblem, in));
        body.focusFirst();
    }

    private String note(String name) {
        return app.isKnown(name) ? "This name has already played here. Its rank, trophies and coins become yours." : "";
    }

    /** Checking a password takes a moment, so it is done away from the screen's thread. */
    private void check(Supplier<Door.SignIn> what, Node where, Consumer<Boolean> busy, Consumer<String> problem,
                       Consumer<Door.SignIn> then) {
        int mine = ++turn;
        busy.accept(true);
        Thread t = new Thread(() -> {
            Door.SignIn out;
            try {
                out = what.get();
            } catch (RuntimeException e) {
                System.err.println("Sign-in: " + e);
                out = null;
            }
            Door.SignIn in = out;
            Platform.runLater(() -> {
                if (mine != turn || where.getScene() == null) { // left in the meantime
                    if (in != null && in.kind() == Session.Kind.ADMIN) {
                        door.giveUp(in);
                    }
                    return;
                }
                busy.accept(false);
                if (in != null && in.ok()) {
                    then.accept(in);
                } else {
                    problem.accept(in == null ? "Something went wrong. Try again." : in.note() != null
                            && in.problem() != Accounts.Problem.UNCHECKED
                            ? Words.t(problem(in)) + "\n" + Words.t(in.note()) : problem(in));
                }
            });
        }, "sign-in");
        t.setDaemon(true);
        t.start();
    }

    private static String problem(Door.SignIn in) {
        return switch (in.problem()) {
            case NONE -> "";
            case NAME_EMPTY -> "Write a name";
            case NAME_LONG -> "Keep the name to 20 characters or less.";
            case NAME_TAKEN, NAME_RESERVED -> "This name can't be used. Choose another one, or sign in.";
            case PASSWORD_SHORT -> "The password needs at least 6 characters.";
            case PASSWORD_LONG -> "The password is too long.";
            case WRONG -> "The name or the password is wrong.";
            case WAIT -> "Too many wrong passwords. Try again in " + Math.max(1, in.secondsLeft()) + " seconds.";
            case UNCHECKED -> in.note() == null ? "Something went wrong. Try again."
                    : "Can't sign in now: " + in.note() + (in.note().endsWith(".") ? "" : ".");
        };
    }
}
