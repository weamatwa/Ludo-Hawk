package Controller;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.BuiltInQuestions;
import Model.CsvFileStore;
import Model.Game;
import Model.GameResult;
import Model.HistoryFile;
import Model.OnlineQuestionBank;
import Model.Question;
import Model.QuestionBankException;
import Model.QuestionBankFile;
import Model.QuestionStore;
import Model.SurpriseSource;
import View.AdminLoginPanel;
import View.AdminPanel;
import View.GamePanel;
import View.HistoryPanel;
import View.MainFrame;
import View.MainMenuPanel;
import View.ResultsPanel;
import View.SetupPanel;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/** Owns the main window and moves the user between screens. */
public class AppController {

    static final String MENU = "menu";
    static final String SETUP = "setup";
    static final String GAME = "game";
    static final String RESULTS = "results";
    static final String HISTORY = "history";
    static final String ADMIN_LOGIN = "adminLogin";
    static final String ADMIN = "admin";

    private final MainFrame frame = new MainFrame();
    private final MainMenuPanel menu = new MainMenuPanel();
    private final SetupPanel setup = new SetupPanel();
    private final GamePanel gamePanel = new GamePanel();
    private final ResultsPanel results = new ResultsPanel();
    private final HistoryPanel historyPanel = new HistoryPanel();
    private final AdminLoginPanel adminLogin = new AdminLoginPanel();
    private final AdminPanel adminPanel = new AdminPanel();
    private final GameController gameController;
    private final HistoryController history;
    private final AdminController admin;
    private final QuestionStore questionBank;
    private Consumer<String> questionFileWarnings = gamePanel::showQuestionFileWarning;
    /** Where history saves run: a thread of their own, so the window never waits for the disk (CR-9). */
    private Executor saveThread = save -> new Thread(save, "history save").start();
    /** Where the online questions are loaded for a new game: a thread of its own, so the window never waits. */
    private Executor questionLoader = load -> {
        Thread t = new Thread(load, "load questions");
        t.setDaemon(true);
        t.start();
    };
    private Executor onEventThread = SwingUtilities::invokeLater;
    private java.util.function.Predicate<String> retryLoad = setup::askRetry;
    private boolean loadingQuestions;
    /** The game on the results screen now; an answer for an older game is not shown over it. */
    private GameResult shownResult;

    /** How long closing the window waits for a history save still running before the app ends anyway. */
    static final long CLOSE_WAIT_MILLIS = 10_000;
    /** Saves handed to the save thread and not finished yet. Guarded by {@link #savesLock}. */
    private int savesRunning;
    private final Object savesLock = new Object();
    private long closeWaitMillis = CLOSE_WAIT_MILLIS;
    private Runnable exit = () -> System.exit(0);

    /**
     * The game as shipped: the history in history.csv, and the questions and the admin login through the online
     * question database (17.12.2026; see {@link OnlineQuestionBank}).
     */
    public AppController() {
        this(new HistoryFile(HistoryFile.defaultPath()), OnlineQuestionBank.open());
    }

    private AppController(HistoryFile historyFile, OnlineQuestionBank online) {
        this(historyFile, online.auth(), online.store());
    }

    /** The app writing its history to {@code historyFile}; the tests use a file in a temp folder. */
    AppController(HistoryFile historyFile) {
        this(historyFile, new AdminAuth(new AdminAccountFile(AdminAccountFile.defaultPath())));
    }

    /** The tests also pass their own admin login, with an admin file in a temp folder and a clock they control. */
    AppController(HistoryFile historyFile, AdminAuth adminAuth) {
        this(historyFile, adminAuth, new QuestionBankFile(QuestionBankFile.defaultPath()));
    }

    /** And their own question bank file, so a game's question squares ask from known questions. */
    AppController(HistoryFile historyFile, AdminAuth adminAuth, QuestionStore questionBank) {
        this.questionBank = questionBank;
        history = new HistoryController(historyFile);
        frame.addScreen(MENU, menu);
        frame.addScreen(SETUP, setup);
        frame.addScreen(GAME, gamePanel);
        frame.addScreen(RESULTS, results);
        frame.addScreen(HISTORY, historyPanel);
        frame.addScreen(ADMIN_LOGIN, adminLogin);
        frame.addScreen(ADMIN, adminPanel);
        new SetupController(setup, this::gameReady, this::showMenu);
        gameController = new GameController(gamePanel, this::showMenu, this::showResults);
        results.onMainMenu(e -> showMenu());
        results.onNewGame(e -> frame.showScreen(SETUP));
        results.onRetrySave(e -> retrySave());

        menu.onNewGame(e -> frame.showScreen(SETUP));
        menu.onHistory(e -> showHistory());
        historyPanel.onBack(e -> showMenu());
        admin = new AdminController(adminAuth, questionBank, adminLogin, adminPanel, frame::showScreen, this::showMenu);
        menu.onManageQuestions(e -> admin.open());

        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                closeWindow();
            }
        });
    }

    /**
     * The window's close button. The app ends at once, as before, unless a finished game is still being saved to the
     * history: then the window goes away at once, and the app ends when the save is done, so the game is written
     * unless the save itself fails (FR-40). Ending the app waits on a thread of its own, so the event thread never waits, and for at most
     * {@link #CLOSE_WAIT_MILLIS}, so a save that hangs can't keep the app running.
     */
    void closeWindow() {
        if (!saveRunning()) {
            exit.run();
            return;
        }
        frame.setVisible(false);
        Thread closing = new Thread(() -> {
            waitForSaves(closeWaitMillis);
            exit.run();
        }, "close after history save");
        closing.setDaemon(true);
        closing.start();
    }

    boolean saveRunning() {
        synchronized (savesLock) {
            return savesRunning > 0;
        }
    }

    /** Waits until no history save is running, or the time is up. True if none is running. */
    boolean waitForSaves(long millis) {
        long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        synchronized (savesLock) {
            while (savesRunning > 0) {
                long left = until - System.nanoTime();
                if (left <= 0) {
                    return false;
                }
                try {
                    TimeUnit.NANOSECONDS.timedWait(savesLock, left);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
            return true;
        }
    }

    private void saveStarted() {
        synchronized (savesLock) {
            savesRunning++;
        }
    }

    private void saveFinished() {
        synchronized (savesLock) {
            savesRunning--;
            savesLock.notifyAll();
        }
    }

    /** Replaces ending the app and the longest wait for a save when the window is closed (used by the tests). */
    void onExit(Runnable exit, long closeWaitMillis) {
        this.exit = exit;
        this.closeWaitMillis = closeWaitMillis;
    }

    public void start() {
        frame.showScreen(MENU);
        frame.setVisible(true);
    }

    /** Back on the main menu no admin is logged in, whichever way the user came (FR-48). */
    public void showMenu() {
        admin.endSession();
        frame.showScreen(MENU);
    }

    /**
     * The question bank is read again for every new game, so changes made on the management screen reach the next game
     * (answer 53). When questions.csv is missing it is first created with the built-in questions (T2.7); a file that is
     * already there is never changed. A file with no questions of a level means question squares of that level ask
     * nothing (FR-32). Surprise squares draw their surprises by chance (FR-33).
     */
    private void gameReady(Game game) {
        if (questionBank.isOnline()) {
            loadOnline(game);
            return;
        }
        String notCreated = null;
        try {
            questionBank.createIfMissing(BuiltInQuestions.all());
        } catch (QuestionBankException e) {
            notCreated = e.getMessage() + "\nQuestion squares won't ask any questions in this game.";
        }
        CsvFileStore.Rows<Question> rows = questionBank.load();
        startGame(game, rows, notCreated != null ? notCreated : questionFileWarning(rows));
    }

    /** Starts the game with these questions, and shows the warning, if any, over the board. */
    private void startGame(Game game, CsvFileStore.Rows<Question> rows, String warning) {
        game.useQuestions(rows.records());
        game.useSurprises(SurpriseSource.random(new Random()));
        gameController.start(game);
        frame.showScreen(GAME);
        if (warning != null) {
            questionFileWarnings.accept(warning);
        }
    }

    /**
     * With the online question database the questions are read away from the event thread, so the window never waits
     * for the network (team decision of 17.12.2026: questions are online only). Start Game says it is loading. When the
     * database can't be reached, a game whose board has question squares (medium, hard) doesn't start: the players
     * choose Retry or Cancel, and no old or local questions are used instead. A board without question squares (easy)
     * starts anyway, as it never asks a question.
     */
    private void loadOnline(Game game) {
        if (loadingQuestions) {
            return;
        }
        loadingQuestions = true;
        setup.setLoading(true);
        Runnable load = () -> {
            CsvFileStore.Rows<Question> rows;
            try {
                rows = questionBank.load();
            } catch (RuntimeException e) {
                rows = new CsvFileStore.Rows<>(List.of(), List.of(), "The questions couldn't be loaded.");
            }
            CsvFileStore.Rows<Question> loaded = rows;
            onEventThread.execute(() -> questionsLoaded(game, loaded));
        };
        try {
            questionLoader.execute(load);
        } catch (RuntimeException e) {
            loadingQuestions = false;
            setup.setLoading(false);
            throw e;
        }
    }

    private void questionsLoaded(Game game, CsvFileStore.Rows<Question> rows) {
        loadingQuestions = false;
        setup.setLoading(false);
        if (!frame.isCurrent(SETUP)) {
            return; // the players left the setup screen meanwhile
        }
        boolean asksQuestions = game.getBoard().getQuestionsPerLevel() > 0;
        if (rows.error() != null && asksQuestions) {
            if (retryLoad.test(rows.error() + "\n\nThe game needs the questions of the online database to start. "
                    + "Check the internet connection, then choose Retry.")) {
                loadOnline(game);
            }
            return;
        }
        startGame(game, rows, asksQuestions ? questionDatabaseWarning(rows) : null);
    }

    /**
     * What to tell the players about questions of the online database the game can't use, or when it has none. Null
     * when every question loaded.
     */
    public static String questionDatabaseWarning(CsvFileStore.Rows<Question> rows) {
        if (rows.error() != null) {
            return rows.error() + "\nQuestion squares won't ask any questions in this game.";
        }
        if (rows.skippedRows() > 0) {
            int n = rows.skippedRows();
            return (n == 1 ? "1 question" : n + " questions") + " in the online database couldn't be used, so "
                    + (n == 1 ? "it was" : "they were") + " left out of this game.\nThe other " + rows.records().size()
                    + " " + (rows.records().size() == 1 ? "question is" : "questions are") + " used.";
        }
        if (rows.records().isEmpty()) {
            return "The online question database has no questions, so question squares won't ask any questions in this "
                    + "game.\nAdd questions on the Manage Questions screen.";
        }
        return null;
    }

    /** Replaces the question loader, the event thread and the Retry dialog (used by the tests). */
    void loadQuestionsOn(Executor loader, Executor eventThread, java.util.function.Predicate<String> retry) {
        this.questionLoader = loader;
        this.onEventThread = eventThread;
        this.retryLoad = retry;
    }

    boolean isLoadingQuestions() {
        return loadingQuestions;
    }

    /**
     * What to tell the players when questions.csv couldn't be read, or only in part (NFR-04), so a damaged file never
     * looks like an empty bank, and when it has no questions at all (empty, or only the header line), so a game without
     * questions never starts without a word. Null when the file was read in full and has questions. A level with no
     * questions isn't warned about: then each question square of that level says so (FR-32). The file itself is
     * never changed, not even an empty one.
     */
    static String questionFileWarning(CsvFileStore.Rows<Question> rows) {
        if (rows.error() != null) {
            return rows.error() + "\nQuestion squares won't ask any questions in this game.";
        }
        if (rows.skippedRows() > 0) {
            List<Integer> lines = rows.skippedLines();
            String which = lines.size() == 1 ? "Line " + lines.get(0) + " of the question file couldn't be read"
                    : "Lines " + lines.stream().map(String::valueOf).collect(Collectors.joining(", "))
                            + " of the question file couldn't be read";
            return which + ", so " + (lines.size() == 1 ? "that question was" : "those questions were")
                    + " left out of this game.\nThe other " + rows.records().size() + " "
                    + (rows.records().size() == 1 ? "question is" : "questions are") + " used.";
        }
        if (rows.records().isEmpty()) {
            return "The question file has no questions in it (it is empty, or has only its header line), so question "
                    + "squares won't ask any questions in this game.\nThe file was left as it is. Add questions on the "
                    + "Manage Questions screen, or delete the file to start again from the built-in questions.";
        }
        return null;
    }

    /** Replaces the warning dialog (used by the tests). */
    void onQuestionFileWarning(Consumer<String> warnings) {
        this.questionFileWarnings = warnings;
    }

    /** The game is over: save it to the history and show the places. */
    private void showResults(GameResult result) {
        results.showResult(result, GameController.format(result.duration()));
        frame.showScreen(RESULTS);
        saveToHistory(result);
    }

    /**
     * Saves the game away from the event thread, so a slow disk or a file kept open in Excel never freezes the window
     * (CR-9). The results screen says it is saving until the answer comes back on the event thread. Called from
     * another thread (the TestKit checks drive the app from their own), the save simply runs on that thread.
     */
    private void saveToHistory(GameResult result) {
        shownResult = result;
        results.setRetryShown(false);
        if (!SwingUtilities.isEventDispatchThread()) {
            showSaved(result, saveNow(result));
            return;
        }
        results.setSaveStatus("Saving to history...", true);
        saveStarted();
        AtomicBoolean counted = new AtomicBoolean(true);
        Runnable finished = () -> {
            if (counted.getAndSet(false)) {
                saveFinished();
            }
        };
        try {
            saveThread.execute(() -> {
                HistoryController.Saved saved;
                try {
                    saved = saveNow(result);
                } finally {
                    finished.run();
                }
                SwingUtilities.invokeLater(() -> showSaved(result, saved));
            });
        } catch (RuntimeException | Error e) {
            finished.run(); // the save never started
            throw e;
        }
    }

    /** An unexpected error while saving is shown like any failed save, never left at "Saving...". */
    private HistoryController.Saved saveNow(GameResult result) {
        try {
            return history.save(result);
        } catch (RuntimeException e) {
            return new HistoryController.Saved(false, "Couldn't save the game to the history: " + e.getMessage(),
                    history.fullPath());
        }
    }

    private void showSaved(GameResult result, HistoryController.Saved saved) {
        if (result == shownResult) {
            results.setSaveStatus(saved.message(), saved.ok(), saved.file());
            results.setRetryShown(!saved.ok());
        }
        if (saved.ok() && frame.isCurrent(HISTORY)) {
            loadHistory(); // opened while this game was still being saved
        }
    }

    /**
     * The Retry button on the results screen, shown when the save failed, for example while Excel keeps history.csv
     * open (FR-42). It runs the same save again; a game already in the file is never added twice.
     */
    private void retrySave() {
        if (shownResult != null) {
            saveToHistory(shownResult);
        }
    }

    /** Runs history saves on {@code executor} instead of a new thread (used by the tests). */
    void runSavesOn(Executor executor) {
        this.saveThread = executor;
    }

    GameController gameController() {
        return gameController;
    }

    ResultsPanel resultsPanel() {
        return results;
    }

    boolean isShowingResults() {
        return frame.isCurrent(RESULTS);
    }

    /** Reads the history file again, so games finished since last time show up too. */
    void showHistory() {
        loadHistory();
        frame.showScreen(HISTORY);
    }

    private void loadHistory() {
        HistoryFile.Loaded loaded = history.load();
        historyPanel.showHistory(loaded.records(), loaded.skippedRows(), loaded.error(), history.shortName(), history.fullPath());
    }

    HistoryPanel historyPanel() {
        return historyPanel;
    }

    boolean isShowing(String screen) {
        return frame.isCurrent(screen);
    }

    MainMenuPanel menuPanel() {
        return menu;
    }

    SetupPanel setupPanel() {
        return setup;
    }

    AdminController adminController() {
        return admin;
    }

    AdminLoginPanel adminLoginPanel() {
        return adminLogin;
    }

    AdminPanel adminPanel() {
        return adminPanel;
    }
}
