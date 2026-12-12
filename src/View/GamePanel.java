package View;

import Model.AnswerResult;
import Model.Board;
import Model.DiceStrategy;
import Model.Difficulty;
import Model.Piece;
import Model.PieceCounts;
import Model.Player;
import Model.Question;
import Model.StepDie;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** The game screen: the board on the left, turn info, die and players on the right. */
public class GamePanel extends JPanel {

    private static final int SIDE_WIDTH = 290;
    private static final int PAD = 16;
    private static final int GAP = 20;

    private final BoardView boardView = new BoardView();
    private final DieView dieView = new DieView();
    /** The Boost die on Medium, the UltraBoost die on Hard; hidden on Easy, which rolls the step die only (FR-09). */
    private final DieView multiplierView = new DieView();
    private final JLabel stepCaption = new JLabel("STEP");
    private final JLabel multiplierCaption = new JLabel("BOOST");
    private final JPanel multiplierBox = new JPanel();
    /** Name of the multiplier die of this game's dice rule, for its tooltip: "Boost" or "UltraBoost". */
    private String multiplierName = "Boost";
    /** The latest capture or answer, so nobody misses it (FR-18, FR-30). */
    private final NameFitLabel news = new NameFitLabel();
    private final RoundButton rollButton = new RoundButton("Roll", true);
    private final RoundButton leaveButton = new RoundButton("Leave Game", false);
    private final JLabel clock = new JLabel("00:00:00");
    private final JLabel level = new JLabel();
    private final JLabel turnName = Theme.plainText(new JLabel());
    private final StatusLabel turnStatus = new StatusLabel();
    private final NameFitLabel rollInfo = new NameFitLabel();
    private final ColorStripe turnStripe = new ColorStripe();
    private final JPanel playerList = new JPanel(new GridLayout(0, 1, 0, 4));
    private final List<PlayerItem> items = new ArrayList<>();

    private final JPanel side = new JPanel();
    private String rollText = "";
    private String newsText = "";

    public GamePanel() {
        super(null);
        turnName.setText(" ");
        setBackground(Theme.BACKGROUND);
        add(boardView);

        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));

        side.add(headerCard());
        side.add(Box.createVerticalStrut(10));
        side.add(turnCard());
        side.add(Box.createVerticalStrut(10));
        side.add(dieCard());
        side.add(Box.createVerticalStrut(10));
        side.add(playersCard());
        side.add(Box.createVerticalGlue());
        leaveButton.setAlignmentX(LEFT_ALIGNMENT);
        leaveButton.setMaximumSize(new Dimension(SIDE_WIDTH, 44));
        side.add(leaveButton);
        add(side);
    }

    /**
     * Board and side panel sit next to each other as one group, centred in the window.
     * The board takes the biggest square that fits next to the panel.
     */
    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        int boardSize = Math.max(0, Math.min(h - 2 * PAD, w - 2 * PAD - GAP - SIDE_WIDTH));
        int total = boardSize + GAP + SIDE_WIDTH;
        int x = Math.max(PAD, (w - total) / 2);
        int y = Math.max(PAD, (h - boardSize) / 2);
        boardView.setBounds(x, y, boardSize, boardSize);
        int sideHeight = Math.min(h - 2 * PAD, Math.max(boardSize, side.getPreferredSize().height));
        int sideY = Math.max(PAD, Math.min(y, h - PAD - sideHeight));
        side.setBounds(x + boardSize + GAP, sideY, SIDE_WIDTH, Math.max(0, sideHeight));
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(420 + GAP + SIDE_WIDTH + 2 * PAD, 600);
    }

    private JComponent headerCard() {
        JPanel card = card(new BorderLayout());
        level.setFont(Theme.bold(13));
        level.setForeground(Theme.ACCENT);
        clock.setFont(Theme.mono(22));
        clock.setForeground(Theme.TEXT);
        clock.getAccessibleContext().setAccessibleName("Game time");
        JLabel timeLabel = small("TIME");
        JPanel right = new JPanel(new GridLayout(2, 1));
        right.setOpaque(false);
        timeLabel.setHorizontalAlignment(JLabel.RIGHT);
        clock.setHorizontalAlignment(JLabel.RIGHT);
        right.add(timeLabel);
        right.add(clock);
        JPanel left = new JPanel(new GridLayout(2, 1));
        left.setOpaque(false);
        left.add(small("LEVEL"));
        left.add(level);
        card.add(left, BorderLayout.WEST);
        card.add(right, BorderLayout.EAST);
        return card;
    }

    private JComponent turnCard() {
        JPanel card = card(new BorderLayout(12, 0));
        card.add(turnStripe, BorderLayout.WEST);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel turnLabel = small("TURN");
        turnName.setFont(Theme.title(20));
        turnName.setForeground(Theme.TEXT);
        turnStatus.setForeground(Theme.MUTED);
        for (JComponent c : new JComponent[] {turnLabel, turnName, turnStatus}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
        }
        news.setFont(Theme.bold(13));
        news.setAlignmentX(LEFT_ALIGNMENT);
        news.getAccessibleContext().setAccessibleName("Latest event");
        text.add(turnLabel);
        text.add(Box.createVerticalStrut(2));
        text.add(turnName);
        text.add(Box.createVerticalStrut(2));
        text.add(turnStatus);
        text.add(Box.createVerticalStrut(2));
        text.add(news);
        card.add(text, BorderLayout.CENTER);
        return card;
    }

    /**
     * The dice: the step die, and next to it the Boost die (Medium) or UltraBoost die (Hard), with the roll button.
     * Under them, on one line so the card keeps its height on the smallest window, what the roll is worth (FR-08,
     * FR-09).
     */
    private JComponent dieCard() {
        JPanel card = card(new BorderLayout(0, 2));
        JPanel dice = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        dice.setOpaque(false);
        dice.add(dieBox(dieView, stepCaption, new JPanel()));
        dice.add(Box.createHorizontalStrut(8));
        dice.add(dieBox(multiplierView, multiplierCaption, multiplierBox));

        JPanel top = new JPanel(new BorderLayout(12, 0));
        top.setOpaque(false);
        top.add(dice, BorderLayout.WEST);
        JPanel button = new JPanel();
        button.setOpaque(false);
        button.setLayout(new BoxLayout(button, BoxLayout.Y_AXIS));
        rollButton.setAlignmentX(LEFT_ALIGNMENT);
        rollButton.setMaximumSize(new Dimension(160, 44));
        rollButton.setToolTipText("Roll the dice");
        button.add(Box.createVerticalStrut(10));
        button.add(rollButton);
        top.add(button, BorderLayout.CENTER);
        card.add(top, BorderLayout.CENTER);

        rollInfo.setFont(Theme.body(13));
        rollInfo.setForeground(Theme.MUTED);
        card.add(rollInfo, BorderLayout.SOUTH);
        return card;
    }

    private static JPanel dieBox(DieView die, JLabel caption, JPanel box) {
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        die.setPreferredSize(new Dimension(56, 56));
        die.setMaximumSize(new Dimension(56, 56));
        die.setAlignmentX(CENTER_ALIGNMENT);
        caption.setFont(Theme.bold(10));
        caption.setForeground(Theme.MUTED);
        caption.setAlignmentX(CENTER_ALIGNMENT);
        box.add(die);
        box.add(caption);
        return box;
    }

    private JComponent playersCard() {
        JPanel card = card(new BorderLayout(0, 8));
        card.add(small("PLAYERS"), BorderLayout.NORTH);
        playerList.setOpaque(false);
        card.add(playerList, BorderLayout.CENTER);
        return card;
    }

    /**
     * Sets up the screen for a new game with the level's own dice rule. For a screen shown without a running game;
     * the controller passes the game's dice, see {@link #showGame(Board, List, Difficulty, DiceStrategy)}.
     */
    public void showGame(Board board, List<Player> players, Difficulty difficulty) {
        showGame(board, players, difficulty,
                DiceStrategy.forDifficulty(difficulty, new StepDie(new Random()), new Random()));
    }

    /**
     * Sets up the screen for a new game. Whether the multiplier die shows, and its caption, come from the game's dice
     * rule ({@link DiceStrategy}, FR-09), so the screen doesn't decide it from the level.
     */
    public void showGame(Board board, List<Player> players, Difficulty difficulty, DiceStrategy dice) {
        boardView.setBoard(board, players);
        level.setText(difficulty.toString());
        playerList.removeAll();
        items.clear();
        for (Player p : players) {
            PlayerItem item = new PlayerItem(p, board);
            items.add(item);
            playerList.add(item);
        }
        dieView.setValue(0);
        multiplierView.setValue(0);
        showDiceRule(dice);
        rollInfo.clear();
        rollText = "";
        clearNews();
        clock.setText("00:00:00");
        revalidate();
        repaint();
    }

    /**
     * Shows the dice of the next roll: the level's own, or for one roll the step die and the UltraBoost die that the
     * UltraBoost surprise gives (FR-37). When the multiplier die changes, it is cleared, so a Boost value is never shown
     * under the UltraBoost caption or the other way round.
     */
    public void showDiceRule(DiceStrategy dice) {
        boolean multiplier = dice.hasMultiplier();
        boolean changed = multiplier != multiplierBox.isVisible()
                || multiplier && !dice.multiplierName().equals(multiplierName);
        multiplierBox.setVisible(multiplier);
        if (multiplier) {
            multiplierName = dice.multiplierName();
            multiplierCaption.setText(multiplierName.toUpperCase(Locale.ROOT));
        }
        stepCaption.setText(multiplier ? "STEP" : "DIE");
        if (changed) {
            multiplierView.setValue(0);
            multiplierView.setToolTipText("Not rolled yet");
            revalidate();
            repaint();
        }
    }

    public void setClock(String text) {
        clock.setText(text);
    }

    /** Shows whose turn it is and what they should do. */
    public void setTurn(Player player, String status) {
        turnName.setText(player.getName());
        turnStatus.setText(status);
        turnStripe.setColor(Theme.of(player.getColor()));
        items.forEach(i -> i.setCurrent(i.player == player));
    }

    /**
     * Shows a roll in the color of the player who made it, so it stays clear after the turn moves on: the step die
     * and, on Medium and Hard, the Boost or UltraBoost die ({@code multiplier} 0 shows none). {@code worth} says what
     * the roll is worth, e.g. "4 \u00d7 (3 \u2212 1) = 8 squares"; the line reads "Mor rolled ...", and a long name is
     * shortened so that what the roll is worth always shows.
     */
    public void setDice(Player roller, int step, int multiplier, String worth) {
        Color pips = Theme.darker(Theme.of(roller.getColor()), 0.1);
        dieView.setValue(step);
        dieView.setPipColor(pips);
        multiplierView.setValue(multiplier);
        multiplierView.setPipColor(pips);
        multiplierView.setToolTipText(multiplier == 0 ? "Not rolled yet" : multiplierName + " die shows " + multiplier);
        rollInfo.show(new String[] {roller.getName(), " rolled " + worth}, new boolean[] {true, false});
        rollText = rollInfo.whole();
    }

    /**
     * A capture, in the turn card, in the color of the player who captured (FR-18): "Mor captured Noy's piece".
     * {@code victim} null says "a piece".
     */
    public void showCaptureNews(Player capturer, Player victim) {
        if (victim == null) {
            news.show(new String[] {capturer.getName(), " captured a piece"}, new boolean[] {true, false});
        } else {
            news.show(new String[] {capturer.getName(), " captured ", victim.getName(), "'s piece"},
                    new boolean[] {true, false, true, false});
        }
        news.setForeground(readableShade(Theme.of(capturer.getColor())));
        newsText = news.whole();
    }

    /** WCAG AA contrast for normal-size text against the card. */
    static final double MIN_TEXT_CONTRAST = 4.5;

    /**
     * The player's color as news text: a darker shade of the same color, just dark enough to read on the white card
     * (at least {@link #MIN_TEXT_CONTRAST}:1). Green, blue and red already are at the usual 15% darker; yellow needs
     * more.
     */
    static Color readableShade(Color color) {
        Color shade = Theme.darker(color, 0.15);
        for (int step = 4; contrast(shade, Theme.SURFACE) < MIN_TEXT_CONTRAST && step <= 20; step++) {
            shade = Theme.darker(color, step * 0.05);
        }
        return shade;
    }

    /** WCAG contrast ratio of two colors, 1 to 21. */
    static double contrast(Color a, Color b) {
        double x = luminance(a);
        double y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    private static double luminance(Color c) {
        return 0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue());
    }

    private static double channel(int value) {
        double v = value / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    /**
     * How an answer went, in the turn card (FR-30), green when right and red when wrong:
     * "Mor answered right, 2 squares forward", or "... piece stays" when the piece couldn't move.
     */
    public void showAnswerNews(Player player, boolean correct, int moved) {
        String result = moved == 0 ? "piece stays" : squares(moved) + (correct ? " forward" : " back");
        news.show(new String[] {player.getName(), (correct ? " answered right, " : " answered wrong, ") + result},
                new boolean[] {true, false});
        news.setForeground(correct ? Theme.darker(Theme.GREEN, 0.15) : Theme.ERROR);
        newsText = news.whole();
    }

    /**
     * What a surprise did, in the turn card, in the purple of the surprise squares (FR-33). {@code player} is the one
     * it happened to, so a piece sent back by an opponent names its owner; {@code text} follows the name as it is,
     * e.g. "'s piece goes back 3 squares".
     */
    public void showSurpriseNews(Player player, String text) {
        news.show(new String[] {player.getName(), text}, new boolean[] {true, false});
        news.setForeground(SurpriseWindow.BAND);
        newsText = news.whole();
    }

    /** Takes the latest capture or answer off the turn card. */
    public void clearNews() {
        news.clear();
        news.setForeground(Theme.TEXT);
        newsText = "";
    }

    public void setRollEnabled(boolean enabled) {
        rollButton.setEnabled(enabled);
    }

    /** Redraws the board and the home counts after pieces moved. */
    public void refreshPieces() {
        boardView.repaint();
        items.forEach(PlayerItem::refresh);
    }

    public void setSelectablePieces(Set<Piece> pieces) {
        boardView.setSelectable(pieces);
    }

    public void onPieceClicked(Consumer<Piece> listener) {
        boardView.onPieceClicked(listener);
    }

    /** Landing square for each piece the player can pick, shown on hover. */
    public void setMoveTargets(java.util.Map<Piece, Model.Cell> targets) {
        boardView.setTargets(targets);
    }

    public void animateMove(Piece piece, List<Model.Cell> path, int stepMs, Runnable done) {
        boardView.animateMove(piece, path, stepMs, done);
    }

    /** Ends a walk that is still on screen; the walk's {@code done} callback is not called. */
    public void stopAnimation() {
        boardView.stopAnimation();
    }

    /** Keeps a captured piece on the square it was taken on until {@link #releaseCaptured} (CR-3). */
    public void keepCapturedOnSquare(Piece piece, Model.Cell cell) {
        boardView.keepOnSquare(piece, cell);
    }

    /** Lets a captured piece go to its castle on screen. */
    public void releaseCaptured(Piece piece) {
        boardView.releaseKept(piece);
    }

    /** Lets every kept piece go to where the model has it. */
    public void releaseAllCaptured() {
        boardView.releaseAllKept();
    }

    public void onRoll(ActionListener listener) {
        rollButton.addActionListener(listener);
    }

    public void onLeave(ActionListener listener) {
        leaveButton.addActionListener(listener);
    }

    public BoardView getBoardView() {
        return boardView;
    }

    /**
     * Shows a question square's question in the question window, in its level's color (FR-28), to everyone at the
     * computer; only {@code playerName} answers (FR-30, answer 55). The player picks one answer and confirms it, with no
     * time limit. Only Confirm with an answer picked counts: Confirm with nothing picked, or closing the window, shows
     * the question again with a hint, since the turn can't go on without an answer.
     *
     * @return index of the confirmed answer, 0 to 3
     */
    public int askQuestion(String playerName, Question question) {
        return QuestionWindow.ask(this, playerName, question);
    }

    /**
     * questions.csv couldn't be read, or only in part (NFR-04). Said once when the game starts, so a damaged file
     * isn't mistaken for an empty question bank.
     */
    public void showQuestionFileWarning(String message) {
        JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this), message, "Question file",
                JOptionPane.WARNING_MESSAGE);
    }

    /** Says whether the answer was right, which answer is correct, and how far the piece moves because of it. */
    public void showAnswer(String playerName, AnswerResult result) {
        int steps = result.steps();
        int moved = result.moved();
        String direction = result.correct() ? "forward" : "back";
        String movement;
        if (moved == steps) {
            movement = "The piece moves " + squares(moved) + " " + direction + ".";
        } else if (moved == 0) {
            movement = "The piece can't move " + direction + ", so it stays where it is.";
        } else {
            movement = "The piece moves only " + squares(moved) + " " + direction + ".";
        }
        QuestionWindow.showResult(this, playerName, result, movement);
    }

    /** The question bank has no question of this level, so none is asked and the piece stays (FR-32). */
    public void showNoQuestion(Difficulty level) {
        JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this),
                "There is no " + level.getCsvName() + " question in the question bank, so no question is asked.\n"
                        + "The piece stays where it is.",
                "No question", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Shows a surprise in the surprise window, to everyone at the computer (FR-33): which surprise came up for
     * {@code playerName} and what it does. The game goes on once the window is closed.
     */
    public void showSurprise(String playerName, String name, String message) {
        SurpriseWindow.show(this, "Surprise for " + playerName, name, message);
    }

    private static String squares(int n) {
        return n + (n == 1 ? " square" : " squares");
    }

    public boolean isRollEnabled() {
        return rollButton.isEnabled();
    }

    public String getTurnText() {
        return turnName.getText() + " - " + turnStatus.getText();
    }

    public int getDieValue() {
        return dieView.getValue();
    }

    /** The Boost or UltraBoost die, 0 before a roll and on Easy. */
    public int getMultiplierValue() {
        return multiplierView.getValue();
    }

    /** Whether the Boost or UltraBoost die is on the screen (Medium and Hard). */
    public boolean isMultiplierShown() {
        return multiplierBox.isVisible();
    }

    /** The caption under the multiplier die: BOOST or ULTRABOOST. */
    public String getMultiplierName() {
        return multiplierCaption.getText();
    }

    /** What the last roll is worth, as shown under the dice. */
    public String getRollText() {
        return rollText;
    }

    /** The latest capture or answer shown in the turn card, "" for none. */
    public String getNews() {
        return newsText;
    }

    /** The roll line under the dice, as drawn (a long name shortened), so tests can check what fits. */
    JLabel rollLine() {
        return rollInfo;
    }

    /** The news line in the turn card, as drawn. */
    JLabel newsLine() {
        return news;
    }

    /** What the current player should do, as drawn under their name. */
    JLabel statusLine() {
        return turnStatus;
    }

    /** The current player's name in the turn card. */
    JLabel turnNameLine() {
        return turnName;
    }

    /** The "n/4 home" text shown next to a player in the list. */
    /** The four counters next to a player, as text: "Castle 3 | Track 1 | Home lane 0 | Finished 0". */
    public String getCountsText(Player player) {
        for (PlayerItem item : items) {
            if (item.player == player) {
                return item.countsText();
            }
        }
        return "";
    }

    /** The row for a player in the list, so its layout can be checked. */
    public JComponent getPlayerRow(Player player) {
        for (PlayerItem item : items) {
            if (item.player == player) {
                return item;
            }
        }
        return null;
    }

    /** The right hand panel, so its placement can be checked against the board. */
    public JComponent getSidePanel() {
        return side;
    }

    private static JPanel card(java.awt.LayoutManager layout) {
        JPanel card = new JPanel(layout) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(SIDE_WIDTH, getPreferredSize().height);
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.SURFACE);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.setColor(Theme.BORDER);
                g2.draw(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        card.setAlignmentX(LEFT_ALIGNMENT);
        return card;
    }

    private static JLabel small(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.bold(11));
        l.setForeground(Theme.MUTED);
        return l;
    }

    /**
     * The line under the player's name saying what to do, always whole: the card is 240 px wide on every window, and
     * the longest status ("Rolled a 6: bring a piece out, or move one", FR-10) needs a little more in the 13 pt body
     * font. A status that doesn't fit is drawn a point or two smaller instead of being cut off with "...". The line
     * keeps the height of the 13 pt font, so the card never changes height and nothing below it moves.
     */
    static final class StatusLabel extends JLabel {
        static final int SIZE = 13;
        static final int SMALLEST = 11;

        StatusLabel() {
            setFont(Theme.body(SIZE));
            setText(" ");
        }

        @Override
        public void setText(String text) {
            super.setText(text);
            fit();
        }

        /** Asks for no width of its own; its height is that of the full-size font. */
        @Override
        public Dimension getPreferredSize() {
            Insets in = getInsets();
            return new Dimension(0, getFontMetrics(Theme.body(SIZE)).getHeight() + in.top + in.bottom);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Short.MAX_VALUE, getPreferredSize().height);
        }

        @Override
        @SuppressWarnings("deprecation")
        public void reshape(int x, int y, int w, int h) {
            super.reshape(x, y, w, h);
            fit();
        }

        private void fit() {
            Insets in = getInsets();
            int room = getWidth() - in.left - in.right;
            String text = getText();
            if (room <= 0 || text == null) {
                return;
            }
            int size = SIZE;
            Font font = Theme.body(size);
            while (size > SMALLEST && width(font, text) > room) {
                size--;
                font = Theme.body(size);
            }
            if (!font.equals(getFont())) {
                setFont(font);
            }
            setToolTipText(size < SIZE ? text : null);
        }

        private int width(Font font, String text) {
            FontMetrics fm = getFontMetrics(font);
            return fm.stringWidth(text);
        }
    }

    /** Thin rounded bar in the current player's color. */
    private static class ColorStripe extends JComponent {
        private Color color = Theme.BORDER;

        ColorStripe() {
            setPreferredSize(new Dimension(6, 10));
        }

        void setColor(Color color) {
            this.color = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 6, 6));
            g2.dispose();
        }
    }

    /** One row in the players list: color, name and how many pieces are home. */
    /**
     * One row in the players list: color and name, then where that player's four pieces are
     * (castle, track, home lane, finished). The numbers come from the model every time the row refreshes.
     */
    private static class PlayerItem extends JPanel {
        private static final String[] LABELS = {"Castle", "Track", "Home lane", "Finished"};

        private final Player player;
        private final Board board;
        private final JLabel name = Theme.plainText(new JLabel());
        private final JLabel[] values = new JLabel[4];
        private boolean current;

        PlayerItem(Player player, Board board) {
            super(new BorderLayout(0, 1));
            this.player = player;
            this.board = board;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));

            JComponent dot = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.of(player.getColor()));
                    int y = (getHeight() - 14) / 2;
                    g2.fill(new Ellipse2D.Double(1, y, 14, 14));
                    g2.dispose();
                }
            };
            dot.setPreferredSize(new Dimension(16, 16));
            name.setText(player.getName());
            name.setFont(Theme.body(14));
            name.setForeground(Theme.TEXT);
            JPanel top = new JPanel(new BorderLayout(10, 0));
            top.setOpaque(false);
            top.add(dot, BorderLayout.WEST);
            top.add(name, BorderLayout.CENTER);

            JPanel counts = new JPanel();
            counts.setLayout(new BoxLayout(counts, BoxLayout.X_AXIS));
            counts.setOpaque(false);
            counts.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
            for (int i = 0; i < 4; i++) {
                if (i > 0) {
                    counts.add(Box.createHorizontalGlue());
                }
                values[i] = new JLabel("0");
                values[i].setFont(Theme.bold(13));
                JLabel label = new JLabel(LABELS[i]);
                label.setFont(Theme.body(10));
                label.setForeground(Theme.MUTED);
                JPanel cell = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                cell.setOpaque(false);
                cell.add(values[i]);
                cell.add(Box.createHorizontalStrut(4));
                cell.add(label);
                cell.getAccessibleContext().setAccessibleName(LABELS[i]);
                cell.setMaximumSize(cell.getPreferredSize());
                counts.add(cell);
            }

            add(top, BorderLayout.NORTH);
            add(counts, BorderLayout.CENTER);
            refresh();
        }

        void setCurrent(boolean current) {
            this.current = current;
            name.setFont(current ? Theme.bold(14) : Theme.body(14));
            repaint();
        }

        /** Reads the counts from the model again. Zeros are dimmed so the eye goes to where the pieces are. */
        void refresh() {
            PieceCounts c = PieceCounts.of(player, board);
            int[] n = {c.castle(), c.track(), c.lane(), c.finished()};
            for (int i = 0; i < 4; i++) {
                values[i].setText(String.valueOf(n[i]));
                values[i].setForeground(n[i] == 0 ? Theme.BORDER : (i == 3 ? Theme.of(player.getColor()) : Theme.TEXT));
            }
            setToolTipText(countsText());
        }

        String countsText() {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                if (i > 0) {
                    text.append(" | ");
                }
                text.append(LABELS[i]).append(' ').append(values[i].getText());
            }
            return text.toString();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (current) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.lighter(Theme.of(player.getColor()), 0.85));
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
