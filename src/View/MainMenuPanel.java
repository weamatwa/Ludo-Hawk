package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Opening screen: new game, game history and question management. */
public class MainMenuPanel extends JPanel {

    private final RoundButton newGameButton = new RoundButton("New Game", true);
    private final RoundButton historyButton = new RoundButton("Game History", false);
    private final RoundButton questionsButton = new RoundButton("Manage Questions", false);

    public MainMenuPanel() {
        super(new GridBagLayout());
        setBackground(Theme.BACKGROUND);

        JPanel card = new JPanel(new BorderLayout(0, 28));
        card.setBackground(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(40, 56, 40, 56)));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JComponent dots = colorDots();
        dots.setAlignmentX(CENTER_ALIGNMENT);
        JLabel title = new JLabel("Ludo", SwingConstants.CENTER);
        title.setFont(Theme.title(44));
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(CENTER_ALIGNMENT);
        header.add(dots);
        header.add(Box.createVerticalStrut(12));
        header.add(title);
        card.add(header, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new GridLayout(3, 1, 0, 12));
        buttons.setOpaque(false);
        buttons.add(newGameButton);
        buttons.add(historyButton);
        buttons.add(questionsButton);
        buttons.setPreferredSize(new Dimension(300, 172));
        card.add(buttons, BorderLayout.CENTER);

        JLabel footer = new JLabel("Team HAWK", SwingConstants.CENTER);
        footer.setFont(Theme.body(12));
        footer.setForeground(Theme.MUTED);
        card.add(footer, BorderLayout.SOUTH);

        add(card);
    }

    private JComponent colorDots() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        row.setOpaque(false);
        for (Color c : new Color[] {Theme.GREEN, Theme.YELLOW, Theme.BLUE, Theme.RED}) {
            row.add(new Dot(c));
        }
        return row;
    }

    public void onNewGame(ActionListener listener) {
        newGameButton.addActionListener(listener);
    }

    public void onHistory(ActionListener listener) {
        historyButton.addActionListener(listener);
    }

    public void onManageQuestions(ActionListener listener) {
        questionsButton.addActionListener(listener);
    }

    private static class Dot extends JComponent {
        private final Color color;

        Dot(Color color) {
            this.color = color;
            setPreferredSize(new Dimension(16, 16));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fillOval(1, 1, 14, 14);
            g2.dispose();
        }
    }
}
