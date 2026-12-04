package View;

import Model.GameResult;
import Model.Player;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** End of game screen: final places, level and game time (SRS 3.1.1). */
public class ResultsPanel extends JPanel {

    private static final int CARD_WIDTH = 560;
    private static final Color GOLD = new Color(0xE0A800);
    private static final Color SILVER = new Color(0x9AA5B5);
    private static final Color BRONZE = new Color(0xC07A3E);

    private final JLabel title = Theme.plainText(new JLabel());
    private final JPanel chips = new JPanel();
    private final JPanel rows = new JPanel(new GridLayout(0, 1, 0, 8));
    private final JLabel saveStatus = new JLabel(" ");
    private final RoundButton menuButton = new RoundButton("Main Menu", false);
    private final RoundButton newGameButton = new RoundButton("New Game", true);
    private final RoundButton retryButton = new RoundButton("Retry", false);
    private final List<String> rowTexts = new ArrayList<>();
    private final List<String> chipTexts = new ArrayList<>();

    public ResultsPanel() {
        super(new GridBagLayout());
        setBackground(Theme.BACKGROUND);

        JPanel card = new JPanel() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(CARD_WIDTH, super.getPreferredSize().height);
            }
        };
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(30, 36, 28, 36)));

        JLabel label = new JLabel("RESULTS");
        label.setFont(Theme.bold(12));
        label.setForeground(Theme.MUTED);
        title.setFont(Theme.title(30));
        title.setForeground(Theme.TEXT);
        chips.setOpaque(false);
        chips.setLayout(new BoxLayout(chips, BoxLayout.X_AXIS));
        rows.setOpaque(false);

        card.add(left(label));
        card.add(Box.createVerticalStrut(4));
        card.add(left(title));
        card.add(Box.createVerticalStrut(14));
        card.add(left(chips));
        card.add(Box.createVerticalStrut(10));
        saveStatus.setFont(Theme.body(12));
        saveStatus.setForeground(Theme.MUTED);
        retryButton.setFont(Theme.bold(13));
        retryButton.setBorder(BorderFactory.createEmptyBorder(4, 16, 4, 16));
        retryButton.setVisible(false);
        JPanel saveRow = new JPanel(new BorderLayout(10, 0));
        saveRow.setOpaque(false);
        saveRow.add(saveStatus, BorderLayout.CENTER);
        saveRow.add(retryButton, BorderLayout.EAST);
        card.add(left(saveRow));
        card.add(Box.createVerticalStrut(12));
        card.add(left(rows));
        card.add(Box.createVerticalStrut(26));

        JPanel actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.add(menuButton, BorderLayout.WEST);
        actions.add(newGameButton, BorderLayout.EAST);
        card.add(left(actions));
        add(card);
    }

    /** Fills the screen for a finished game. {@code timeText} is the game time as the clock showed it. */
    public void showResult(GameResult result, String timeText) {
        Player winner = result.winner();
        title.setText(winner.getName() + " wins");

        chips.removeAll();
        chipTexts.clear();
        addChip(result.difficulty().toString());
        addChip(timeText);
        addChip(result.standings().size() + " players");

        setSaveStatus(" ", true);
        setRetryShown(false);
        rows.removeAll();
        rowTexts.clear();
        for (Player p : result.standings()) {
            rows.add(new StandingRow(p));
            rowTexts.add(ordinal(p.getPlace()) + " " + p.getName() + " " + p.countHome() + "/4");
        }
        revalidate();
        repaint();
    }

    /** One line under the chips saying whether the game went into the history file. */
    public void setSaveStatus(String text, boolean ok) {
        setSaveStatus(text, ok, null);
    }

    /** Same, with the full path of the history file shown when the mouse is over the line. */
    public void setSaveStatus(String text, boolean ok, String file) {
        saveStatus.setText(text == null || text.isEmpty() ? " " : text);
        saveStatus.setForeground(ok ? Theme.MUTED : Theme.ERROR);
        String tip = file == null ? (ok ? null : text) : (ok ? file : text + " " + file);
        saveStatus.setToolTipText(tip);
    }

    /** Shows the Retry button next to the save line, for when the game couldn't be saved (FR-42). */
    public void setRetryShown(boolean shown) {
        retryButton.setVisible(shown);
        revalidate();
        repaint();
    }

    public boolean isRetryShown() {
        return retryButton.isVisible();
    }

    public void onRetrySave(ActionListener listener) {
        retryButton.addActionListener(listener);
    }

    public String getSaveTooltip() {
        return saveStatus.getToolTipText();
    }

    public String getSaveStatus() {
        return saveStatus.getText();
    }

    public void onMainMenu(ActionListener listener) {
        menuButton.addActionListener(listener);
    }

    public void onNewGame(ActionListener listener) {
        newGameButton.addActionListener(listener);
    }

    public String getTitleText() {
        return title.getText();
    }

    /** One line per player, top to bottom, like "1st Mor 4/4". */
    public List<String> getRowTexts() {
        return List.copyOf(rowTexts);
    }

    public List<String> getChipTexts() {
        return List.copyOf(chipTexts);
    }

    /** 1 becomes "1st", 2 "2nd" and so on. */
    public static String ordinal(int n) {
        String suffix = switch (n) {
            case 1 -> "st";
            case 2 -> "nd";
            case 3 -> "rd";
            default -> "th";
        };
        return n + suffix;
    }

    private void addChip(String text) {
        if (!chipTexts.isEmpty()) {
            chips.add(Box.createHorizontalStrut(8));
        }
        chipTexts.add(text);
        JLabel chip = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BACKGROUND);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight()));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        chip.setFont(Theme.bold(13));
        chip.setForeground(Theme.TEXT);
        chip.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
        chips.add(chip);
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    private static Color medal(int place) {
        return switch (place) {
            case 1 -> GOLD;
            case 2 -> SILVER;
            case 3 -> BRONZE;
            default -> Theme.BORDER;
        };
    }

    /** Place badge, color, name and how many pieces got home. The winner's row is tinted. */
    private static class StandingRow extends JPanel {
        private final Player player;

        StandingRow(Player player) {
            super(new BorderLayout(14, 0));
            this.player = player;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 16));

            JComponent badge = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    int d = Math.min(getWidth(), getHeight()) - 2;
                    int x = (getWidth() - d) / 2;
                    int y = (getHeight() - d) / 2;
                    int place = player.getPlace();
                    g2.setColor(medal(place));
                    g2.fill(new Ellipse2D.Double(x, y, d, d));
                    g2.setColor(place <= 3 ? Color.WHITE : Theme.MUTED);
                    g2.setFont(Theme.bold(16));
                    FontMetrics fm = g2.getFontMetrics();
                    String t = String.valueOf(place);
                    g2.drawString(t, x + (d - fm.stringWidth(t)) / 2f, y + (d + fm.getAscent() - fm.getDescent()) / 2f);
                    g2.dispose();
                }
            };
            badge.setPreferredSize(new Dimension(36, 36));

            JComponent dot = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    Color c = Theme.of(player.getColor());
                    int y = (getHeight() - 18) / 2;
                    g2.setColor(c);
                    g2.fill(new Ellipse2D.Double(1, y, 18, 18));
                    g2.setColor(Theme.lighter(c, 0.4));
                    g2.fill(new Ellipse2D.Double(6, y + 5, 8, 8));
                    g2.dispose();
                }
            };
            dot.setPreferredSize(new Dimension(20, 20));

            JLabel name = Theme.plainText(new JLabel());
            name.setText(player.getName());
            name.setFont(player.getPlace() == 1 ? Theme.bold(17) : Theme.body(16));
            name.setForeground(Theme.TEXT);
            JLabel place = new JLabel(ordinal(player.getPlace()));
            place.setFont(Theme.bold(13));
            place.setForeground(Theme.MUTED);
            JPanel text = new JPanel(new GridLayout(2, 1));
            text.setOpaque(false);
            text.add(name);
            text.add(place);

            JPanel leftSide = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
            leftSide.setOpaque(false);
            leftSide.add(badge);
            leftSide.add(dot);
            leftSide.add(text);

            JLabel home = new JLabel(player.countHome() + "/4 home");
            home.setFont(Theme.body(13));
            home.setForeground(Theme.MUTED);
            home.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 4));

            add(leftSide, BorderLayout.WEST);
            add(home, BorderLayout.EAST);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean winner = player.getPlace() == 1;
            g2.setColor(winner ? Theme.lighter(GOLD, 0.85) : Theme.BACKGROUND);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 14, 14));
            if (winner) {
                g2.setColor(Theme.lighter(GOLD, 0.45));
                g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 14, 14));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
