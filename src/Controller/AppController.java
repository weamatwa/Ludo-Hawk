package Controller;

import Model.Game;
import Model.GameResult;
import Model.HistoryFile;
import View.GamePanel;
import View.MainFrame;
import View.MainMenuPanel;
import View.ResultsPanel;
import View.SetupPanel;
import javax.swing.JOptionPane;

/** Owns the main window and moves the user between screens. */
public class AppController {

    static final String MENU = "menu";
    static final String SETUP = "setup";
    static final String GAME = "game";
    static final String RESULTS = "results";

    private final MainFrame frame = new MainFrame();
    private final MainMenuPanel menu = new MainMenuPanel();
    private final SetupPanel setup = new SetupPanel();
    private final GamePanel gamePanel = new GamePanel();
    private final ResultsPanel results = new ResultsPanel();
    private final GameController gameController;
    private final HistoryController history;

    public AppController() {
        this(new HistoryFile(HistoryFile.defaultPath()));
    }

    /** The app writing its history to {@code historyFile}; the tests use a file in a temp folder. */
    AppController(HistoryFile historyFile) {
        history = new HistoryController(historyFile);
        frame.addScreen(MENU, menu);
        frame.addScreen(SETUP, setup);
        frame.addScreen(GAME, gamePanel);
        frame.addScreen(RESULTS, results);
        new SetupController(setup, this::gameReady, this::showMenu);
        gameController = new GameController(gamePanel, this::showMenu, this::showResults);
        results.onMainMenu(e -> showMenu());
        results.onNewGame(e -> frame.showScreen(SETUP));

        menu.onNewGame(e -> frame.showScreen(SETUP));
        menu.onHistory(e -> notReadyYet());
        menu.onManageQuestions(e -> JOptionPane.showMessageDialog(frame,
                "Coming in iteration 2.", "Manage Questions", JOptionPane.INFORMATION_MESSAGE));
    }

    public void start() {
        frame.showScreen(MENU);
        frame.setVisible(true);
    }

    public void showMenu() {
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

    private void notReadyYet() {
        JOptionPane.showMessageDialog(frame, "Not ready yet.");
    }
}
