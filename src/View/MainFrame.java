package View;

import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import javax.swing.JFrame;
import javax.swing.JPanel;

/** The single app window. Screens are swapped inside it with a CardLayout. */
public class MainFrame extends JFrame {

    /** The window's size on a screen with room for it. */
    static final Dimension FULL_SIZE = new Dimension(1000, 700);

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private String current;

    public MainFrame() {
        super("Ludo");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        content.setBackground(Theme.BACKGROUND);
        setContentPane(content);
        Rectangle work = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Dimension size = fitTo(work);
        setMinimumSize(size);
        setSize(size);
        setLocation(work.x + (work.width - size.width) / 2, work.y + (work.height - size.height) / 2);
    }

    /**
     * 1000x700, made smaller where the usable screen area (the screen without the taskbar) is smaller, so the whole
     * window shows at 150 % and 175 % scaling and on a 1366x768 screen at 125 % (PK-3). Windows reports that area in
     * scaled pixels, so at 150 % a 1920x1080 screen leaves about 1280x680.
     */
    static Dimension fitTo(Rectangle work) {
        return new Dimension(Math.min(FULL_SIZE.width, work.width), Math.min(FULL_SIZE.height, work.height));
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
