package Controller;

import Model.AdminAuth;
import Model.BuiltInQuestions;
import Model.CsvFileStore;
import Model.Difficulty;
import Model.Question;
import Model.QuestionBankException;
import Model.QuestionBankFile;
import Model.QuestionStore;
import View.AdminLoginView;
import View.AdminView;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;

/**
 * Question management behind the admin login (FR-43 to FR-48, NFR-05, NFR-06). Manage Questions opens the login; only
 * a logged-in admin gets the management screen, and leaving it logs out, so coming back needs a new login.
 * <p>
 * The check is made here, on every way into management and at the start of every question action, not by hiding
 * buttons (NFR-05). The screen shows the questions and reports what was typed; whether a question may be saved, and
 * saving it, are the model's ({@link Question#problem()}, {@link QuestionBankFile}). A change is written to
 * questions.csv at once and reaches the next game, which reads the file again (FR-48, answer 53); a game already being
 * played keeps its questions.
 */
public class AdminController {

    static final String WRONG = "Wrong username or password.";
    static final String BLANK = "Enter the username and password.";

    /** Asks the admin to confirm; the screen shows a Yes/No dialog, the tests answer straight away. */
    interface Confirm {
        boolean ask(String title, String text);
    }

    private final AdminAuth auth;
    private final QuestionStore bank;
    private final AdminLoginView login;
    private final AdminView panel;
    private final Consumer<String> showScreen;
    private final Runnable toMenu;
    private Confirm confirm;
    private Executor loginExecutor = task -> {
        Thread worker = new Thread(task, "admin-login");
        worker.setDaemon(true);
        worker.start();
    };
    private boolean loginPending;
    private boolean loginAbandoned;
    /**
     * Where requests to the online question database run: a thread of their own, so the window never waits for the
     * network. The answer is shown on the event thread. A question file is still read and written at once.
     */
    private Executor storeExecutor = task -> {
        Thread worker = new Thread(task, "question database");
        worker.setDaemon(true);
        worker.start();
    };
    private Executor uiExecutor;
    /** The thread of the screens, where the result of a login is shown. */
    private final Executor screenThread;
    /** Whether a request to the online database is running; the screen waits for it. */
    private boolean storeBusy;
    /** Counts logins, so an answer for an earlier login is never shown after logging out. */
    private int sessionNumber;

    /** The questions in the list, in its order. */
    private List<Question> shown = List.of();
    /** Lines of the file that couldn't be read when the list was loaded. */
    private List<Integer> unreadableLines = List.of();
    /** Whether the list could be read at all; when it couldn't, nothing may be changed. */
    private boolean readable;
    /** The question open in the form, as it was shown, or null for a new question. */
    private Question editing;

    AdminController(AdminAuth auth, QuestionStore bank, AdminLoginView login, AdminView panel,
            Consumer<String> showScreen, Runnable toMenu) {
        this(auth, bank, login, panel, showScreen, toMenu, task -> {
            if (SwingUtilities.isEventDispatchThread()) {
                task.run();
            } else {
                SwingUtilities.invokeLater(task);
            }
        });
    }

    /** @param screenThread brings an answer to the thread of the screens; for screens that aren't Swing's */
    AdminController(AdminAuth auth, QuestionStore bank, AdminLoginView login, AdminView panel,
            Consumer<String> showScreen, Runnable toMenu, Executor screenThread) {
        this.screenThread = screenThread;
        this.uiExecutor = screenThread;
        this.auth = auth;
        this.bank = bank;
        this.login = login;
        this.panel = panel;
        this.showScreen = showScreen;
        this.toMenu = toMenu;
        this.confirm = panel::confirm;
        login.onLogIn(this::submit);
        login.onBack(this::leaveLogin);
        panel.onLogOut(this::logOut);
        panel.onSelect(this::selectRow);
        panel.onNew(this::newQuestion);
        panel.onSave(this::save);
        panel.onDelete(this::delete);
        panel.onReload(this::reloadPressed);
    }

    /** Manage Questions on the main menu: always asks for the login (FR-48). */
    void open() {
        endSession();
        login.clear();
        login.setBusy(loginPending);
        showScreen.accept(AppController.ADMIN_LOGIN);
        login.focusUsername();
    }

    /** Log In: checks the credentials off the event thread and applies the result on it (FR-43). */
    void submit() {
        if (loginPending) {
            return;
        }
        String username = login.getUsername();
        char[] password = login.takePassword();
        loginPending = true;
        loginAbandoned = false;
        login.setBusy(true);
        try {
            loginExecutor.execute(() -> checkLogin(username, password));
        } catch (RejectedExecutionException e) {
            Arrays.fill(password, '\0');
            finishLogin(null);
        }
    }

    private void checkLogin(String username, char[] password) {
        AdminAuth.Attempt attempt = null;
        try {
            attempt = auth.logIn(username, password);
        } finally {
            Arrays.fill(password, '\0');
            AdminAuth.Attempt result = attempt;
            screenThread.execute(() -> finishLogin(result));
        }
    }

    private void finishLogin(AdminAuth.Attempt attempt) {
        loginPending = false;
        login.setBusy(false);
        if (loginAbandoned || attempt == null) {
            auth.logOut();
            if (!loginAbandoned) {
                login.showMessage("Can't log in. Try again.");
            }
            return;
        }
        switch (attempt.result()) {
            case LOGGED_IN -> {
                login.clear();
                showManagement();
                if (attempt.warning() != null) {
                    panel.showMessage(attempt.warning(), true);
                }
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

    /** Shows the management screen with the questions, only to the logged-in admin (FR-43, FR-44). */
    void showManagement() {
        requireAdmin();
        reload();
        editing = null;
        panel.showForm(null);
        panel.showMessage(null, false);
        showScreen.accept(AppController.ADMIN);
    }

    /**
     * Every management action calls this first.
     *
     * @throws SecurityException if the admin isn't logged in
     */
    void requireAdmin() {
        if (loginPending) {
            throw new SecurityException("only the logged-in admin can do this");
        }
        auth.requireLoggedIn();
    }

    /** Log Out on the management screen: the login ends and the main menu comes back. */
    void logOut() {
        endSession();
        toMenu.run();
    }

    /**
     * Ends any admin login without changing the screen, and takes the questions off the management screen. The app
     * calls it whenever the main menu is shown.
     */
    void endSession() {
        sessionNumber++;
        storeBusy = false;
        panel.setBusy(false);
        if (loginPending) {
            loginAbandoned = true;
        } else {
            auth.logOut();
        }
        shown = List.of();
        unreadableLines = List.of();
        readable = false;
        editing = null;
        panel.clearQuestions();
    }

    private void leaveLogin() {
        login.clear();
        toMenu.run();
    }

    boolean isLoggedIn() {
        return !loginPending && auth.isLoggedIn();
    }

    // ---- the question list (FR-44) ----

    /**
     * Reads questions.csv again and shows every question in it. While there is no file yet, the built-in questions
     * that the file will be created with are shown; nothing is written just by looking.
     */
    void reload() {
        requireAdmin();
        if (bank.isOnline()) {
            panel.showNotice("Loading the questions from " + bank.name() + "...");
            inBackground(bank::load, this::showOnline);
            return;
        }
        String fileName = bank.name();
        if (bank.isMissing()) {
            shown = BuiltInQuestions.all();
            unreadableLines = List.of();
            readable = true;
            panel.showNotice(fileName + " doesn't exist yet. These are the built-in questions: the file is created "
                    + "with them when you save your first change, or when the next game starts.");
        } else {
            CsvFileStore.Rows<Question> rows = bank.load();
            shown = rows.records();
            unreadableLines = rows.skippedLines();
            readable = rows.error() == null;
            if (!readable) {
                panel.showNotice(rows.error() + "\nNothing can be changed here until the file is fixed.");
            } else if (!unreadableLines.isEmpty()) {
                panel.showNotice(lines(unreadableLines) + " of " + fileName + " couldn't be read and "
                        + (unreadableLines.size() == 1 ? "isn't" : "aren't") + " shown. Adding a question keeps "
                        + (unreadableLines.size() == 1 ? "it" : "them") + "; editing or deleting asks first.");
            } else {
                panel.showNotice(null);
            }
        }
        panel.showQuestions(shown, summary(shown));
    }

    /** Like "36 questions: 12 easy, 12 medium, 12 hard". */
    static String summary(List<Question> questions) {
        Map<Difficulty, Integer> per = new EnumMap<>(Difficulty.class);
        for (Difficulty d : Difficulty.values()) {
            per.put(d, 0);
        }
        questions.forEach(q -> per.merge(q.level(), 1, Integer::sum));
        String levels = Arrays.stream(Difficulty.values()).map(d -> per.get(d) + " " + d.getCsvName())
                .collect(Collectors.joining(", "));
        return (questions.size() == 1 ? "1 question" : questions.size() + " questions") + ": " + levels;
    }

    /** The admin selected a row: it opens in the form. */
    void selectRow() {
        requireAdmin();
        int row = panel.getSelectedRow();
        if (row < 0 || row >= shown.size()) {
            return;
        }
        editing = shown.get(row);
        panel.showForm(editing);
        panel.showMessage(null, false);
    }

    /** New: an empty form for a new question. */
    void newQuestion() {
        requireAdmin();
        editing = null;
        panel.showForm(null);
        panel.showMessage(null, false);
    }

    // ---- adding and editing (FR-45, FR-46) ----

    /** Add Question or Save Changes. An invalid question isn't saved and the reason is shown; the form keeps what was typed. */
    void save() {
        requireAdmin();
        Question typed = typed();
        String problem = typed.withId(1).problem();
        if (problem != null) {
            panel.showMessage((editing == null ? "The question wasn't added: " : "The question wasn't changed: ")
                    + problem + ".", true);
            return;
        }
        if (!canChange()) {
            return;
        }
        if (bank.isOnline()) {
            saveOnline(typed);
            return;
        }
        try {
            Question saved;
            String done;
            if (editing == null) {
                createFileIfMissing();
                saved = bank.add(typed);
                done = "Question " + saved.id() + " was added.";
            } else {
                if (sameAs(editing, typed)) {
                    panel.showMessage("Nothing to save: the question is unchanged.", false);
                    return;
                }
                Boolean drop = dropUnreadableRows();
                if (drop == null) {
                    return;
                }
                createFileIfMissing();
                saved = bank.update(editing, typed, drop);
                done = "Question " + saved.id() + " was saved.";
            }
            reload();
            select(saved.id());
            panel.showMessage(done + " It is used from the next game.", false);
        } catch (QuestionBankException e) {
            reload();
            reselectEditing();
            panel.showMessage(withAdvice(e), true);
        }
    }

    // ---- deleting (FR-47) ----

    /**
     * Delete: asks first, then deletes the question open in the form. A delete the bank's rules refuse (30 questions,
     * the last of a level; FR-47) is refused at once with the reason, without first asking to confirm it.
     */
    void delete() {
        requireAdmin();
        if (editing == null) {
            panel.showMessage("Choose a question in the list first.", true);
            return;
        }
        if (!canChange()) {
            return;
        }
        Question target = editing;
        String refused = QuestionBankFile.deleteRefusal(shown, target.id());
        if (refused != null) {
            panel.showMessage(refused, true);
            return;
        }
        if (!confirm.ask("Delete question " + target.id(),
                "Delete question " + target.id() + "?\n\n" + target.text() + "\n\nThis can't be undone.")) {
            panel.showMessage("Question " + target.id() + " wasn't deleted.", false);
            return;
        }
        if (bank.isOnline()) {
            deleteOnline(target);
            return;
        }
        Boolean drop = dropUnreadableRows();
        if (drop == null) {
            return;
        }
        try {
            createFileIfMissing();
            bank.delete(target, drop);
            editing = null;
            reload();
            panel.showForm(null);
            panel.showMessage("Question " + target.id() + " was deleted. The next game won't ask it.", false);
        } catch (QuestionBankException e) {
            reload();
            reselectEditing();
            panel.showMessage(withAdvice(e), true);
        }
    }

    // ---- shared steps ----

    /** Whether the file could be read when the list was loaded; if not, says what to do. */
    private boolean canChange() {
        if (storeBusy) {
            return false;
        }
        if (!readable && bank.isOnline()) {
            panel.showMessage("Nothing was saved, because the questions couldn't be loaded from " + bank.name()
                    + " (see the message above). Press Reload to try again.", true);
            return false;
        }
        if (!readable) {
            panel.showMessage("Nothing was saved, because the question file can't be read (see the message above). "
                    + "Fix the file, then open Manage Questions again.", true);
            return false;
        }
        return true;
    }

    /**
     * When the file has rows that can't be read, editing or deleting writes the file again without them, so the admin
     * is asked first. True to drop them, false when there are none, null when the admin said no (nothing is saved).
     */
    private Boolean dropUnreadableRows() {
        if (unreadableLines.isEmpty()) {
            return false;
        }
        String which = lines(unreadableLines);
        if (confirm.ask("Rows that can't be read", which + " of the question file couldn't be read. Saving writes "
                + "the file again without " + (unreadableLines.size() == 1 ? "it" : "them") + "; the text is kept in "
                + QuestionBankFile.FILE_NAME + ".dropped.txt.\n\nSave anyway?")) {
            return true;
        }
        panel.showMessage("Nothing was saved. Fix " + which.toLowerCase() + " in the question file, or save again and "
                + "choose Yes to drop " + (unreadableLines.size() == 1 ? "it" : "them") + ".", true);
        return null;
    }

    /** The first change creates questions.csv from the built-in questions, so the bank never starts from one question. */
    private void createFileIfMissing() throws QuestionBankException {
        bank.createIfMissing(BuiltInQuestions.all());
    }

    private void select(int id) {
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).id() == id) {
                panel.selectRow(i);
                editing = shown.get(i);
                panel.showForm(editing);
                return;
            }
        }
        editing = null;
        panel.showForm(null);
    }

    /** After a failed save the list is read again; the form keeps what was typed and the same question stays open. */
    private void reselectEditing() {
        if (editing == null) {
            return;
        }
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).id() == editing.id()) {
                Question typed = typed();
                panel.selectRow(i);
                editing = shown.get(i);
                panel.showForm(typed.withId(editing.id()));
                return;
            }
        }
    }

    /** The question as typed in the form, each text on one line (see {@link #oneLine(String)}). */
    private Question typed() {
        return Question.draft(oneLine(panel.getQuestionText()), panel.getLevel(),
                panel.getAnswers().stream().map(AdminController::oneLine).toList(), panel.getCorrectAnswer());
    }

    private static boolean sameAs(Question original, Question typed) {
        return original.equals(typed.withId(original.id()));
    }

    /**
     * Line breaks become spaces: every question stays on one line of the file, so it stays safe to edit in Excel
     * (T2.6, T2.7).
     */
    static String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\R", " ");
    }

    /**
     * The message of a failed change. When the file itself couldn't be read or written, it also says how to fix that
     * (NFR-04, NFR-08); the other messages already say what to do.
     */
    private String withAdvice(QuestionBankException e) {
        Throwable cause = e.getCause();
        boolean fileProblem = cause instanceof SecurityException
                || cause instanceof IOException && !(cause instanceof CharacterCodingException);
        if (!fileProblem) {
            return e.getMessage();
        }
        String name = bank.name();
        return e.getMessage() + " Close " + name + " if it is open in another program such as Excel, check that " + name
                + ", " + name + ".bak and their folder aren't read-only, then try again.";
    }

    /** Like "Line 4" or "Lines 4, 7". */
    private static String lines(List<Integer> lines) {
        return (lines.size() == 1 ? "Line " : "Lines ")
                + lines.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    /** The tests answer confirmations themselves instead of a dialog. */
    void setConfirm(Confirm confirm) {
        this.confirm = confirm;
    }

    // ---- the online question database (17.12.2026) ----

    /** What a change to the online database did, and the questions read right after it. */
    private record Change(Question saved, QuestionBankException error, CsvFileStore.Rows<Question> rows) {
    }

    /** Reload on the management screen: the questions are read again; after a failed connection it is the retry. */
    void reloadPressed() {
        requireAdmin();
        if (!storeBusy) {
            reload();
        }
    }

    /** Shows the questions loaded from the online database, or why they couldn't be loaded. */
    private void showOnline(CsvFileStore.Rows<Question> rows) {
        shown = rows.records();
        unreadableLines = rows.skippedLines();
        readable = rows.error() == null;
        if (!readable) {
            panel.showNotice(rows.error() + "\nNothing can be changed until the questions are loaded. Press Reload "
                    + "to try again.");
        } else if (!unreadableLines.isEmpty()) {
            int n = unreadableLines.size();
            panel.showNotice((n == 1 ? "1 question" : n + " questions") + " in " + bank.name() + " couldn't be used and "
                    + (n == 1 ? "isn't" : "aren't") + " shown.");
        } else {
            panel.showNotice(null);
        }
        panel.showQuestions(shown, summary(shown));
    }

    private void saveOnline(Question typed) {
        Question was = editing;
        if (was != null && sameAs(was, typed)) {
            panel.showMessage("Nothing to save: the question is unchanged.", false);
            return;
        }
        inBackground(() -> {
            try {
                Question saved = was == null ? bank.add(typed) : bank.update(was, typed, false);
                return new Change(saved, null, bank.load());
            } catch (QuestionBankException e) {
                return new Change(null, e, bank.load());
            }
        }, change -> {
            showOnline(change.rows());
            if (change.error() == null) {
                select(change.saved().id());
                panel.showMessage("Question " + change.saved().id() + (was == null ? " was added." : " was saved.")
                        + " It is used from the next game.", false);
            } else {
                editing = was;
                reselectEditing();
                panel.showMessage(change.error().getMessage(), true);
            }
        });
    }

    private void deleteOnline(Question target) {
        inBackground(() -> {
            try {
                bank.delete(target, false);
                return new Change(target, null, bank.load());
            } catch (QuestionBankException e) {
                return new Change(null, e, bank.load());
            }
        }, change -> {
            showOnline(change.rows());
            if (change.error() == null) {
                editing = null;
                panel.showForm(null);
                panel.showMessage("Question " + target.id() + " was deleted. The next game won't ask it.", false);
            } else {
                editing = target;
                reselectEditing();
                panel.showMessage(change.error().getMessage(), true);
            }
        });
    }

    /**
     * Runs {@code work} on the database thread and gives its answer to {@code done} on the event thread. Meanwhile the
     * screen waits ({@link AdminView#setBusy}); an answer that comes after a logout is dropped.
     */
    private <T> void inBackground(java.util.function.Supplier<T> work, Consumer<T> done) {
        if (storeBusy) {
            return;
        }
        storeBusy = true;
        panel.setBusy(true);
        int session = sessionNumber;
        Runnable task = () -> {
            T result;
            try {
                result = work.get();
            } catch (RuntimeException e) {
                result = null;
            }
            T answer = result;
            uiExecutor.execute(() -> {
                if (session != sessionNumber) {
                    return;
                }
                storeBusy = false;
                panel.setBusy(false);
                if (answer == null) {
                    panel.showMessage("Something went wrong with " + bank.name() + ". Press Reload to try again.", true);
                    return;
                }
                done.accept(answer);
            });
        };
        try {
            storeExecutor.execute(task);
        } catch (RejectedExecutionException e) {
            storeBusy = false;
            panel.setBusy(false);
            panel.showMessage("The request couldn't be started. Press Reload to try again.", true);
        }
    }

    boolean isStoreBusy() {
        return storeBusy;
    }

    /** The tests run the database requests and their answers on threads they choose. */
    void setStoreExecutors(Executor work, Executor ui) {
        this.storeExecutor = work;
        this.uiExecutor = ui;
    }

    /** The tests control when the login task runs. */
    void setLoginExecutor(Executor loginExecutor) {
        this.loginExecutor = loginExecutor;
    }

    /** The questions in the list, for the tests. */
    List<Question> shownQuestions() {
        return new ArrayList<>(shown);
    }
}
