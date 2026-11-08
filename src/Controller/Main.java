package Controller;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Entry point of the game. */
public class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // default look and feel is fine too
        }
        SwingUtilities.invokeLater(() -> new AppController().start());
    }
}
