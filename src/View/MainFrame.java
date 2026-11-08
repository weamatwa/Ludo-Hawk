package View;

import java.awt.CardLayout;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.JPanel;

/** The single app window. Screens are swapped inside it with a CardLayout. */
public class MainFrame extends JFrame {

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);

    public MainFrame() {
        super("לודו לימודי - HAWK");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 650));
        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        setContentPane(content);
        setLocationRelativeTo(null);
    }

    /** Adds a screen, or replaces the one already registered under that name. */
    public void addScreen(String name, JPanel screen) {
        screen.applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        content.add(screen, name);
    }

    public void showScreen(String name) {
        cards.show(content, name);
    }
}
