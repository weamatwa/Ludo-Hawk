package View;

import Model.AnswerResult;
import Model.Difficulty;
import Model.Question;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.WindowConstants;

/**
 * The question window of a question square (FR-28 - FR-30). Its band has the question's level color: green for easy,
 * yellow for medium, red for hard (FR-28). Everyone at the computer sees the question; only the player who landed
 * answers (FR-30, answer 55). The player picks one answer and confirms it once, with no time limit. Only Confirm with an
 * answer picked counts: Confirm with nothing picked, or closing the window, shows the question again with a hint, since
 * the turn can't go on without an answer. After the answer, the result window says whether it was right and which
 * answer is correct (FR-30).
 * <p>
 * A question and its answers can be of any length, so both windows fit inside the usable part of the screen (the
 * screen without the taskbar): the question and answers scroll, while the band and the Confirm or Continue button
 * always stay on screen (CR-1).
 */
public class QuestionWindow extends JDialog {

    /** The band color of each level (FR-28). */
    public static Color levelColor(Difficulty level) {
        return switch (level) {
            case EASY -> Theme.GREEN;
            case MEDIUM -> Theme.YELLOW;
            case HARD -> Theme.RED;
        };
    }

    /** Whether the last question window was left with Confirm (true) or closed (false). */
    private boolean confirmed;

    /** The screen area the windows must fit in, set by the tests to try a small screen; null means the real screen. */
    static Rectangle screenForTests;

    private QuestionWindow(Window owner, String title) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setResizable(false);
    }

    /**
     * Shows the question until the player confirms an answer. Each try is a fresh window holding the same answers, so
     * a pick made before closing stays picked but only counts once Confirm is pressed.
     *
     * @return index of the confirmed answer, 0 to 3
     */
    public static int ask(Component parent, String playerName, Question question) {
        String heading = question.level() + " question for " + playerName;
        JLabel title = Theme.plainText(new JLabel());
        title.setText(heading);
        List<JRadioButton> options = new ArrayList<>();
        JPanel content = questionContent(question, title, options);
        while (true) {
            QuestionWindow w = new QuestionWindow(owner(parent), question.level() + " question");
            RoundButton confirm = new RoundButton("Confirm", true);
            confirm.setToolTipText("Confirm the answer you picked");
            confirm.addActionListener(e -> {
                w.confirmed = true;
                w.dispose();
            });
            w.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    w.dispose();
                }
            });
            w.layout(content, confirm);
            w.getRootPane().setDefaultButton(confirm);
            w.packToScreen(parent);
            w.setVisible(true);
            int picked = -1;
            for (int i = 0; i < options.size(); i++) {
                if (options.get(i).isSelected()) {
                    picked = i;
                }
            }
            if (w.confirmed && picked >= 0) {
                return picked;
            }
            title.setText(heading + ": " + (w.confirmed ? "pick an answer first" : "pick an answer and press Confirm"));
        }
    }

    /** Shows whether the answer was right, the correct answer, and what it does to the piece. */
    public static void showResult(Component parent, String playerName, AnswerResult result, String movement) {
        QuestionWindow w = new QuestionWindow(owner(parent), result.correct() ? "Correct" : "Wrong answer");
        w.buildResult(playerName, result, movement);
        w.packToScreen(parent);
        w.setVisible(true);
    }

    /**
     * Packs the window, no bigger than the usable screen area, and keeps it whole on that screen. Only the scrolling
     * middle gets smaller, so the band and the button stay visible; a scroll bar that appears gets its room. The size and
     * the place are set once each: on Linux a window that was changed twice sometimes went back to its first size or place.
     */
    private void packToScreen(Component parent) {
        addNotify(); // the preferred size counts the window's frame from here on
        Rectangle area = usableArea(parent);
        int width = getPreferredSize().width;
        int height = getPreferredSize().height;
        if (height > area.height) {
            height = area.height;
            JScrollPane scroll = find(getContentPane(), JScrollPane.class);
            if (scroll != null) {
                width += scroll.getVerticalScrollBar().getPreferredSize().width;
            }
        }
        width = Math.min(width, area.width);
        setPreferredSize(new Dimension(width, height));
        pack();
        Rectangle over = parent != null && parent.isShowing()
                ? new Rectangle(parent.getLocationOnScreen(), parent.getSize()) : area;
        int x = Math.max(area.x, Math.min(over.x + (over.width - width) / 2, area.x + area.width - width));
        int y = Math.max(area.y, Math.min(over.y + (over.height - height) / 2, area.y + area.height - height));
        setLocation(x, y);
    }

    /** The part of the parent's screen (or the main screen) that windows may use, without the taskbar. */
    static Rectangle usableArea(Component parent) {
        if (screenForTests != null) {
            return new Rectangle(screenForTests);
        }
        GraphicsConfiguration gc = parent == null ? null : parent.getGraphicsConfiguration();
        if (gc == null) {
            gc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        }
        Rectangle bounds = gc.getBounds();
        Insets taskbar = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        return new Rectangle(bounds.x + taskbar.left, bounds.y + taskbar.top,
                bounds.width - taskbar.left - taskbar.right, bounds.height - taskbar.top - taskbar.bottom);
    }

    private static <T> T find(Component c, Class<T> type) {
        if (type.isInstance(c)) {
            return type.cast(c);
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                T found = find(child, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static Window owner(Component parent) {
        return parent instanceof Window w ? w : parent == null ? null : javax.swing.SwingUtilities.getWindowAncestor(parent);
    }

    /** The band in the level's color, the question and its four answers, shared by every try of one question. */
    private static JPanel questionContent(Question question, JLabel title, List<JRadioButton> options) {
        JPanel body = body();
        body.add(text(question.text(), Theme.title(17), Theme.TEXT));
        body.add(Box.createVerticalStrut(14));
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < question.answers().size(); i++) {
            JRadioButton option = new JRadioButton(wrap((i + 1) + ". " + question.answers().get(i), 380));
            option.setFont(Theme.body(15));
            option.setOpaque(false);
            option.setAlignmentX(LEFT_ALIGNMENT);
            option.setBorder(BorderFactory.createEmptyBorder(5, 2, 5, 2));
            option.getAccessibleContext().setAccessibleName("Answer " + (i + 1));
            group.add(option);
            options.add(option);
            body.add(option);
        }
        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);
        content.add(band(levelColor(question.level()), title,
                "Answering right moves the piece forward, wrong moves it back"), BorderLayout.NORTH);
        content.add(scroll(body), BorderLayout.CENTER);
        return content;
    }

    private void buildResult(String playerName, AnswerResult result, String movement) {
        Question q = result.question();
        JPanel body = body();
        body.add(text(q.text(), Theme.bold(15), Theme.TEXT));
        body.add(Box.createVerticalStrut(12));
        for (int i = 0; i < q.answers().size(); i++) {
            boolean correct = i == q.correctAnswer();
            boolean picked = i == result.chosen();
            // words and color, no check-mark symbols: the UI font doesn't have them on every computer
            String note = correct && picked ? "  (your answer, correct)" : correct ? "  (correct answer)"
                    : picked ? "  (your answer)" : "";
            JLabel line = text((i + 1) + ". " + q.answers().get(i) + note,
                    correct || picked ? Theme.bold(14) : Theme.body(14),
                    correct ? Theme.darker(Theme.GREEN, 0.15) : picked ? Theme.ERROR : Theme.MUTED);
            line.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
            body.add(line);
        }
        body.add(Box.createVerticalStrut(12));
        body.add(text(movement, Theme.body(14), Theme.TEXT));

        RoundButton ok = new RoundButton("Continue", true);
        ok.addActionListener(e -> dispose());
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        String title = result.correct() ? "Correct, " + playerName + "!" : "Wrong answer, " + playerName;
        Color color = result.correct() ? Theme.GREEN : Theme.ERROR;
        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);
        JLabel heading = Theme.plainText(new JLabel());
        heading.setText(title);
        content.add(band(color, heading, q.level() + " question"), BorderLayout.NORTH);
        content.add(scroll(body), BorderLayout.CENTER);
        layout(content, ok);
        getRootPane().setDefaultButton(ok);
    }

    private void layout(JComponent content, RoundButton button) {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.SURFACE);
        root.add(content, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.setOpaque(false);
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 22, 18, 22));
        button.setFont(Theme.bold(14));
        button.setBorder(BorderFactory.createEmptyBorder(10, 24, 10, 24));
        buttons.add(button);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
    }

    static JPanel band(Color color, JLabel t, String subtitle) {
        JPanel band = new JPanel();
        band.setLayout(new BoxLayout(band, BoxLayout.Y_AXIS));
        band.setBackground(color);
        band.setBorder(BorderFactory.createEmptyBorder(14, 22, 14, 22));
        Color ink = textOn(color);
        t.setFont(Theme.title(18));
        t.setForeground(ink);
        JLabel s = new JLabel(subtitle);
        s.setFont(Theme.body(13));
        s.setForeground(ink);
        band.add(t);
        band.add(Box.createVerticalStrut(2));
        band.add(s);
        return band;
    }

    /**
     * White or dark text on a band, whichever reads better by the WCAG contrast ratio (the rule the news line uses):
     * white on red, dark on yellow and green. Every band then reaches 4.5:1, the WCAG AA level for normal text; the
     * band keeps its level's color (FR-28).
     */
    static Color textOn(Color background) {
        return GamePanel.contrast(Color.WHITE, background) >= GamePanel.contrast(Theme.TEXT, background)
                ? Color.WHITE : Theme.TEXT;
    }

    private static JPanel body() {
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(18, 22, 14, 22));
        body.setMinimumSize(new Dimension(440, 10));
        return body;
    }

    /** The question and answers in a scroll pane, so a long question scrolls instead of growing past the screen. */
    private static JScrollPane scroll(JPanel body) {
        JScrollPane scroll = new JScrollPane(body, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getHorizontalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    private static JLabel text(String s, java.awt.Font font, Color color) {
        JLabel l = new JLabel(wrap(s, 420));
        l.setFont(font);
        l.setForeground(color);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    /** Plain text wrapped at a width; the text is escaped, so a question can never be read as HTML. */
    private static String wrap(String s, int width) {
        String safe = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html><body style='width:" + width + "px'>" + safe + "</body></html>";
    }
}
