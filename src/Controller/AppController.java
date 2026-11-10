package Controller;

import Model.Game;
import View.MainFrame;
import View.MainMenuPanel;
import View.SetupPanel;
import javax.swing.JOptionPane;

/** Owns the main window and moves the user between screens. */
public class AppController {

    static final String MENU = "menu";
    static final String SETUP = "setup";

    private final MainFrame frame = new MainFrame();
    private final MainMenuPanel menu = new MainMenuPanel();
    private final SetupPanel setup = new SetupPanel();
    private Game currentGame;

    public AppController() {
        frame.addScreen(MENU, menu);
        frame.addScreen(SETUP, setup);
        new SetupController(setup, this::gameReady, this::showMenu);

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
        currentGame = game;
        JOptionPane.showMessageDialog(frame,
                "Game created with " + game.getPlayers().size() + " players. The board screen isn't ready yet.");
        showMenu();
    }

    private void notReadyYet() {
        JOptionPane.showMessageDialog(frame, "Not ready yet.");
    }
}
