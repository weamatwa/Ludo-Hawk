package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/**
 * The window of a surprise square (FR-33). Its band has the purple of the gift drawn on surprise squares, so it reads as
 * the square the piece just landed on. It says which surprise came up and what it does, and closes with Continue, Enter
 * or Escape. The surprise is already decided: there is nothing to choose here (FR-33).
 */
public class SurpriseWindow extends JDialog {

    /** The color of the surprise squares on the board. */
    public static final Color BAND = new Color(0x8E44AD);

    private SurpriseWindow(Window owner, String title) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        setResizable(false);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    }

    /**
     * Shows one surprise and waits until it is closed.
     *
     * @param heading the band's title, e.g. "Surprise for Mor"
     * @param name the surprise, e.g. "Back 3 squares"
     * @param message what it does to the game, one or two short sentences
     */
    public static void show(Component parent, String heading, String name, String message) {
        Window owner = parent instanceof Window w ? w : parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        SurpriseWindow w = new SurpriseWindow(owner, "Surprise");
        w.build(heading, name, message);
        w.pack();
        w.setLocationRelativeTo(parent);
        w.setVisible(true);
    }

    private void build(String heading, String name, String message) {
        JLabel title = Theme.plainText(new JLabel());
        title.setText(heading);
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(18, 22, 14, 22));
        JLabel text = new JLabel(wrap(message));
        text.setFont(Theme.body(15));
        text.setForeground(Theme.TEXT);
        text.setAlignmentX(LEFT_ALIGNMENT);
        body.add(text);

        RoundButton ok = new RoundButton("Continue", true);
        ok.setFont(Theme.bold(14));
        ok.setBorder(BorderFactory.createEmptyBorder(10, 24, 10, 24));
        ok.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.setOpaque(false);
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 22, 18, 22));
        buttons.add(ok);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.SURFACE);
        root.add(QuestionWindow.band(BAND, title, name), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(ok);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** Plain text wrapped at the window's width; escaped, so a player's name is never read as HTML. */
    private static String wrap(String s) {
        String safe = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html><body style='width:380px'>" + safe + "</body></html>";
    }
}
