package View;

import Model.Difficulty;
import Model.PlayerColor;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** New game screen: player count, difficulty, and a name and color for each player. */
public class SetupPanel extends JPanel {

    private static final int CARD_WIDTH = 660;

    private final SegmentedControl<Integer> playerCount = new SegmentedControl<>(List.of(2, 3, 4));
    private final SegmentedControl<Difficulty> difficulty = new SegmentedControl<>(List.of(Difficulty.values()));
    private final List<PlayerRow> rows = new ArrayList<>();
    private final JLabel formError = new JLabel(" ");
    private final RoundButton startButton = new RoundButton("Start Game", true);
    private final RoundButton backButton = new RoundButton("Back", false);

    public SetupPanel() {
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
                BorderFactory.createEmptyBorder(32, 40, 28, 40)));

        JLabel title = new JLabel("New Game");
        title.setFont(Theme.title(30));
        title.setForeground(Theme.TEXT);
        card.add(left(title));
        card.add(Box.createVerticalStrut(22));

        JPanel options = new JPanel(new java.awt.GridLayout(1, 2, 32, 0));
        options.setOpaque(false);
        options.add(section("Players", playerCount));
        options.add(section("Difficulty", difficulty));
        card.add(left(options));
        card.add(Box.createVerticalStrut(24));

        card.add(left(sectionLabel("Names and colors")));
        card.add(Box.createVerticalStrut(10));
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < 4; i++) {
            PlayerRow row = new PlayerRow(i + 1, colors[i]);
            rows.add(row);
            card.add(left(row));
        }

        formError.setFont(Theme.body(13));
        formError.setForeground(Theme.ERROR);
        card.add(left(formError));
        card.add(Box.createVerticalStrut(14));

        JPanel actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.add(backButton, BorderLayout.WEST);
        actions.add(startButton, BorderLayout.EAST);
        card.add(left(actions));

        add(card);

        playerCount.onChange(n -> showRows(n));
        showRows(playerCount.getSelected());
    }

    private void showRows(int count) {
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setVisible(i < count);
        }
        clearErrors();
        revalidate();
    }

    public int getPlayerCount() {
        return playerCount.getSelected();
    }

    public Difficulty getDifficulty() {
        return difficulty.getSelected();
    }

    public String getPlayerName(int index) {
        return rows.get(index).getPlayerName();
    }

    public PlayerColor getPlayerColor(int index) {
        return rows.get(index).getPlayerColor();
    }

    public void showNameError(int index, String message) {
        rows.get(index).showError(message, true);
    }

    public void showColorError(int index, String message) {
        rows.get(index).showError(message, false);
    }

    public void showFormError(String message) {
        formError.setText(message);
    }

    public void clearErrors() {
        rows.forEach(PlayerRow::clearError);
        formError.setText(" ");
    }

    public void focusPlayer(int index) {
        rows.get(index).focusName();
    }

    /**
     * While the questions are loaded from the online database, Start Game and Back wait and say so; the window stays
     * usable. False puts both buttons back.
     */
    public void setLoading(boolean loading) {
        startButton.setEnabled(!loading);
        backButton.setEnabled(!loading);
        startButton.setText(loading ? "Loading questions..." : "Start Game");
    }

    public boolean isLoading() {
        return !startButton.isEnabled();
    }

    /**
     * The questions couldn't be loaded: Retry or Cancel. True for Retry. Nothing has started yet, and the players stay
     * as typed.
     */
    public boolean askRetry(String message) {
        Object[] options = {"Retry", "Cancel"};
        return JOptionPane.showOptionDialog(SwingUtilities.getWindowAncestor(this), message, "Questions not loaded",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]) == 0;
    }

    public void onStart(ActionListener listener) {
        startButton.addActionListener(listener);
    }

    public void onBack(ActionListener listener) {
        backButton.addActionListener(listener);
    }

    private static JComponent section(String label, JComponent control) {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.add(sectionLabel(label), BorderLayout.NORTH);
        p.add(control, BorderLayout.CENTER);
        return p;
    }

    private static JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text.toUpperCase());
        l.setFont(Theme.bold(12));
        l.setForeground(Theme.MUTED);
        return l;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }
}
