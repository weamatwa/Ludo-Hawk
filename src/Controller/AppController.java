package Controller;

import Model.AdminAccountFile;
import Model.AdminAuth;
import Model.Game;
import Model.GameResult;
import Model.HistoryFile;
import View.AdminLoginPanel;
import View.AdminPanel;
import View.GamePanel;
import View.HistoryPanel;
import View.MainFrame;
import View.MainMenuPanel;
import View.ResultsPanel;
import View.SetupPanel;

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

    public AppController() {
        this(new HistoryFile(HistoryFile.defaultPath()));
    }

    /** The app writing its history to {@code historyFile}; the tests use a file in a temp folder. */
    AppController(HistoryFile historyFile) {
        this(historyFile, new AdminAuth(new AdminAccountFile(AdminAccountFile.defaultPath())));
    }

    /** The tests also pass their own admin login, with an admin file in a temp folder and a clock they control. */
    AppController(HistoryFile historyFile, AdminAuth adminAuth) {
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

        menu.onNewGame(e -> frame.showScreen(SETUP));
        menu.onHistory(e -> showHistory());
        historyPanel.onBack(e -> showMenu());
        admin = new AdminController(adminAuth, adminLogin, adminPanel, frame::showScreen, this::showMenu);
        menu.onManageQuestions(e -> admin.open());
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

    private void gameReady(Game game) {
        gameController.start(game);
        frame.showScreen(GAME);
    }

    /** The game is over: save it to the history and show the places. */
    private void showResults(GameResult result) {
        results.showResult(result, GameController.format(result.duration()));
        HistoryController.Saved saved = history.save(result);
        results.setSaveStatus(saved.message(), saved.ok(), saved.file());
        frame.showScreen(RESULTS);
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
        HistoryFile.Loaded loaded = history.load();
        historyPanel.showHistory(loaded.records(), loaded.skippedRows(), loaded.error(), history.shortName(), history.fullPath());
        frame.showScreen(HISTORY);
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
