package Controller;

import View.MainFrame;
import View.MainMenuPanel;
import javax.swing.JOptionPane;

/** Owns the main window and moves the user between screens. */
public class AppController {

    static final String MENU = "menu";

    private final MainFrame frame = new MainFrame();
    private final MainMenuPanel menu = new MainMenuPanel();

    public AppController() {
        frame.addScreen(MENU, menu);
        menu.onNewGame(e -> notReadyYet());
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

    private void notReadyYet() {
        JOptionPane.showMessageDialog(frame, "Not ready yet.");
    }
}
