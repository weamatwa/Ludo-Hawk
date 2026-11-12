package View;

import java.awt.CardLayout;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.JPanel;

/** The single app window. Screens are swapped inside it with a CardLayout. */
public class MainFrame extends JFrame {

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private String current;

    public MainFrame() {
        super("Ludo");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1000, 700));
        content.setBackground(Theme.BACKGROUND);
        setContentPane(content);
        setLocationRelativeTo(null);
    }

    /** Adds a screen, or replaces the one already registered under that name. */
    public void addScreen(String name, JPanel screen) {
        content.add(screen, name);
    }

    public void showScreen(String name) {
        current = name;
        cards.show(content, name);
    }

    /** Name of the screen showing now. */
    public boolean isCurrent(String name) {
        return name.equals(current);
    }
}
