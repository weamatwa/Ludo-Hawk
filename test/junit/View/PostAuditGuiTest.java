package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.BoardFactory;
import Model.Difficulty;
import Model.GameResult;
import Model.GameSetup;
import Model.HistoryRecord;
import Model.Player;
import Model.PlayerColor;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Insets;
import java.awt.Rectangle;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JToolTip;
import javax.swing.plaf.basic.BasicHTML;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The GUI findings left after the Iteration 2 audit:
 * M1, the FR-10 choice "Rolled a 6: bring a piece out, or move one" cut off in the turn card;
 * M2, white text on the green question band at 3.42:1;
 * M3, a name starting with "&lt;html&gt;" drawn as markup, pushing Leave Game off the screen.
 * Everything is checked on the smallest window (1000x700, the game panel then 984x661) with four players.
 */
@DisplayName("Post-audit GUI fixes M1-M3")
class PostAuditGuiTest {

    private static final String ROLLED_SIX = "Rolled a 6: bring a piece out, or move one";
    private static final String WIDE_30 = "W".repeat(30);
    private static final String HUGE = "<html><font size=7>HUGE";

    private static GamePanel screen(Difficulty level, String firstName) {
        GamePanel panel = new GamePanel();
        List<Player> players = List.of(new Player(firstName, PlayerColor.GREEN), new Player("Noy", PlayerColor.YELLOW),
                new Player("Ali", PlayerColor.BLUE), new Player("Dana", PlayerColor.RED));
        panel.showGame(BoardFactory.create(level, new Random(1)), players, level);
        panel.setSize(984, 661);
        layoutAll(panel);
        return panel;
    }

    private static Player first(GamePanel panel, String name) {
        return new Player(name, PlayerColor.GREEN);
    }

    /** Lays the screen out again from scratch, as a window would after the texts changed. */
    private static void layoutAll(Container c) {
        invalidateAll(c);
        doLayoutAll(c);
    }

    private static void doLayoutAll(Container c) {
        c.doLayout();
        for (Component k : c.getComponents()) {
            if (k instanceof Container cc) {
                doLayoutAll(cc);
            }
        }
    }

    private static void invalidateAll(Container c) {
        c.invalidate();
        for (Component k : c.getComponents()) {
            if (k instanceof Container cc) {
                invalidateAll(cc);
            }
        }
    }

    private static boolean fits(JLabel label) {
        Insets in = label.getInsets();
        return label.getWidth() > 0 && label.getFontMetrics(label.getFont()).stringWidth(label.getText())
                <= label.getWidth() - in.left - in.right;
    }

    /** Every part of the side panel, Leave Game included, is inside it, and the panel is inside the screen. */
    private static void sidePanelFits(GamePanel p) {
        JComponent side = p.getSidePanel();
        Rectangle s = side.getBounds();
        assertEquals(290, s.width, "the side panel keeps its width");
        assertTrue(s.y >= 0 && s.y + s.height <= p.getHeight(), "side panel " + s + " inside the screen");
        for (Component c : side.getComponents()) {
            Rectangle r = c.getBounds();
            assertTrue(r.y >= 0 && r.y + r.height <= s.height && r.x + r.width <= s.width, c + " inside " + s);
        }
        assertTrue(side.getPreferredSize().height <= s.height, "nothing is squeezed: wants "
                + side.getPreferredSize().height + " px of " + s.height);
    }

    private static List<JLabel> labels(Container c) {
        List<JLabel> out = new ArrayList<>();
        for (Component k : c.getComponents()) {
            if (k instanceof JLabel l) {
                out.add(l);
            }
            if (k instanceof Container cc) {
                out.addAll(labels(cc));
            }
        }
        return out;
    }

    /** Swing keeps the HTML view of a label that draws its text as markup under this key. */
    private static boolean drawnAsHtml(JComponent c) {
        return c.getClientProperty(BasicHTML.propertyKey) != null;
    }

    // ---------------------------------------------------------------- M1

    @Nested
    @DisplayName("M1: the turn status is shown whole")
    class TurnStatus {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Difficulty.class)
        @DisplayName("the FR-10 choice fits the turn card on the smallest window, word for word")
        void rolledSixFits(Difficulty level) {
            GamePanel p = screen(level, "Mor");
            p.setTurn(first(p, "Mor"), ROLLED_SIX);
            layoutAll(p);
            JLabel line = p.statusLine();
            assertEquals(ROLLED_SIX, line.getText(), "the text itself is unchanged");
            assertTrue(fits(line), "'" + line.getText() + "' at " + line.getFont().getSize() + " pt fits in "
                    + line.getWidth() + " px");
            assertTrue(line.getFont().getSize() >= GamePanel.StatusLabel.SMALLEST, "and is still readable");
            assertEquals(ROLLED_SIX, line.getToolTipText(), "the smaller line has the text as a tooltip too");
            assertEquals("Mor - " + ROLLED_SIX, p.getTurnText());
            sidePanelFits(p);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"Roll the die", "Pick a piece to move", "Third 6 in a row, turn passes",
                "Finished, 2nd place. Game over"})
        @DisplayName("a status that fits keeps the normal 13 pt font and no tooltip")
        void shortStatusUnchanged(String status) {
            GamePanel p = screen(Difficulty.EASY, "Mor");
            p.setTurn(first(p, "Mor"), status);
            layoutAll(p);
            JLabel line = p.statusLine();
            assertTrue(fits(line), status);
            assertEquals(GamePanel.StatusLabel.SIZE, line.getFont().getSize());
            assertNull(line.getToolTipText());
        }

        @Test
        @DisplayName("the turn card keeps its height, so nothing below it moves between statuses")
        void cardHeightStays() {
            GamePanel p = screen(Difficulty.HARD, "Mor");
            Player mor = first(p, "Mor");
            p.setTurn(mor, "Roll the die");
            layoutAll(p);
            List<Rectangle> before = new ArrayList<>();
            for (Component c : p.getSidePanel().getComponents()) {
                before.add(c.getBounds());
            }
            p.setTurn(mor, ROLLED_SIX);
            layoutAll(p);
            Component[] after = p.getSidePanel().getComponents();
            for (int i = 0; i < after.length; i++) {
                assertEquals(before.get(i), after[i].getBounds(), "part " + i + " of the side panel");
            }
            p.setTurn(mor, "Roll the die");
            layoutAll(p);
            assertEquals(GamePanel.StatusLabel.SIZE, p.statusLine().getFont().getSize(), "back to full size");
        }

        @Test
        @DisplayName("with a 30-character name and the long roll and capture lines, the status is still whole")
        void longNameAndLongStatus() {
            GamePanel p = screen(Difficulty.HARD, WIDE_30);
            Player w = first(p, WIDE_30);
            Player noy = new Player(WIDE_30.toLowerCase(), PlayerColor.YELLOW);
            p.setTurn(w, ROLLED_SIX);
            p.setDice(w, 6, 3, "6 × (3 − 1) = 12 squares");
            p.showCaptureNews(w, noy);
            layoutAll(p);
            assertTrue(fits(p.statusLine()), p.statusLine().getText());
            assertEquals(ROLLED_SIX, p.statusLine().getText());
            sidePanelFits(p);
        }
    }

    // ---------------------------------------------------------------- M2

    @Nested
    @DisplayName("M2: question bands are readable")
    class BandContrast {

        @ParameterizedTest(name = "{0}")
        @EnumSource(Difficulty.class)
        @DisplayName("each level's band reaches WCAG AA 4.5:1 and keeps its level color (FR-28)")
        void levelBands(Difficulty level) {
            Color band = QuestionWindow.levelColor(level);
            Color expected = switch (level) {
                case EASY -> Theme.GREEN;
                case MEDIUM -> Theme.YELLOW;
                case HARD -> Theme.RED;
            };
            assertEquals(expected, band, "the band color is not changed");
            double ratio = GamePanel.contrast(QuestionWindow.textOn(band), band);
            assertTrue(ratio >= 4.5, level + " band text " + ratio + ":1");
        }

        @Test
        @DisplayName("Easy is dark text on the same green (4.65:1, was white at 3.42:1); Medium dark, Hard white as before")
        void inkPerLevel() {
            assertEquals(Theme.TEXT, QuestionWindow.textOn(Theme.GREEN));
            assertEquals(Theme.TEXT, QuestionWindow.textOn(Theme.YELLOW));
            assertEquals(Color.WHITE, QuestionWindow.textOn(Theme.RED));
            assertTrue(GamePanel.contrast(Color.WHITE, Theme.GREEN) < 4.5, "white on green really is too faint");
        }

        @Test
        @DisplayName("the Correct (green) and Wrong answer (red) result bands reach 4.5:1 too")
        void resultBands() {
            for (Color band : new Color[] {Theme.GREEN, Theme.ERROR}) {
                double ratio = GamePanel.contrast(QuestionWindow.textOn(band), band);
                assertTrue(ratio >= 4.5, band + " " + ratio + ":1");
            }
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(Difficulty.class)
        @DisplayName("the band as built draws its title and subtitle in that readable color")
        void bandAsBuilt(Difficulty level) {
            Color color = QuestionWindow.levelColor(level);
            JPanel band = QuestionWindow.band(color, new JLabel("Easy question for Mor"), "subtitle");
            assertEquals(color, band.getBackground());
            for (JLabel l : labels(band)) {
                assertTrue(GamePanel.contrast(l.getForeground(), color) >= 4.5, l.getText() + " on " + level);
            }
        }
    }

    // ---------------------------------------------------------------- M3

    @Nested
    @DisplayName("M3: player names are shown as typed, never as HTML")
    class PlainNames {

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {HUGE, "<HTML><b>Mor</b>", "<html><h1>Mor", "<html>" + "W" + "WWWWWWWWWWWWWWWWWWWWWWW"})
        @DisplayName("such a name is still allowed in setup (FR-02 rules unchanged)")
        void stillAValidName(String name) {
            GameSetup setup = new GameSetup();
            setup.setDifficulty(Difficulty.EASY);
            setup.addPlayer(name, PlayerColor.GREEN);
            setup.addPlayer("Noy", PlayerColor.YELLOW);
            assertTrue(name.length() <= GameSetup.MAX_NAME_LENGTH);
            assertEquals(List.of(), setup.validate());
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {HUGE, "<HTML><b>Mor</b>", "<html><h1>Mor", "<html>" + "W" + "WWWWWWWWWWWWWWWWWWWWWWW"})
        @DisplayName("game screen: turn card, player list, roll and capture lines show the characters; Leave Game stays on screen")
        void gameScreen(String name) {
            GamePanel p = screen(Difficulty.HARD, name);
            Player player = first(p, name);
            Player noy = new Player("Noy", PlayerColor.YELLOW);
            p.setTurn(player, ROLLED_SIX);
            p.setDice(player, 6, 3, "6 × (3 − 1) = 12 squares");
            p.showCaptureNews(player, noy);
            layoutAll(p);

            for (JLabel l : labels(p)) {
                assertFalse(drawnAsHtml(l), "'" + l.getText() + "' is drawn as markup");
            }
            assertEquals(name, p.turnNameLine().getText(), "the turn card has the name as typed");
            assertTrue(labels(p).stream().anyMatch(l -> name.equals(l.getText())), "and so has the player list");
            assertTrue(p.rollLine().getText().endsWith(" rolled 6 × (3 − 1) = 12 squares"), p.rollLine().getText());
            assertTrue(p.newsLine().getText().endsWith(" captured Noy's piece"), p.newsLine().getText());
            assertEquals(name + " captured Noy's piece", p.getNews());
            sidePanelFits(p);
        }

        @Test
        @DisplayName("tooltips with a name, on the roll and news lines, aren't HTML either")
        void tooltips() {
            GamePanel p = screen(Difficulty.EASY, HUGE);
            Player player = first(p, HUGE);
            p.showCaptureNews(player, new Player("Noy", PlayerColor.YELLOW));
            p.setDice(player, 4, 0, "4 squares");
            layoutAll(p);
            for (JLabel line : new JLabel[] {p.newsLine(), p.rollLine()}) {
                assertTrue(line.getToolTipText().startsWith(HUGE));
                JToolTip tip = line.createToolTip();
                tip.setTipText(line.getToolTipText());
                assertFalse(drawnAsHtml(tip), "tooltip '" + tip.getTipText() + "' is drawn as markup");
            }
        }

        @Test
        @DisplayName("results screen: the winner title and standings rows show the names as typed")
        void resultsScreen() {
            List<Player> standings = new ArrayList<>();
            String[] names = {HUGE, "<html><h1>Noy", "Ali"};
            for (int i = 0; i < names.length; i++) {
                Player pl = new Player(names[i], PlayerColor.values()[i]);
                pl.setPlace(i + 1);
                standings.add(pl);
            }
            ResultsPanel r = new ResultsPanel();
            r.showResult(new GameResult(Difficulty.EASY, Instant.parse("2026-12-04T10:00:00Z"), Duration.ofSeconds(60),
                    standings), "00:01:00");
            List<JLabel> all = labels(r);
            for (JLabel l : all) {
                assertFalse(drawnAsHtml(l), "'" + l.getText() + "' is drawn as markup");
            }
            assertTrue(all.stream().anyMatch(l -> (HUGE + " wins").equals(l.getText())), "winner title as typed");
            for (String n : names) {
                assertTrue(all.stream().anyMatch(l -> n.equals(l.getText())), n + " in the standings");
            }
        }

        @Test
        @DisplayName("history screen: the name cells show the names as typed")
        void historyScreen() {
            HistoryPanel h = new HistoryPanel();
            HistoryRecord rec = new HistoryRecord(1, Difficulty.EASY, LocalDateTime.of(2026, 12, 4, 10, 0),
                    List.of(HUGE, "<html><h1>Noy"), Duration.ofSeconds(60));
            h.showHistory(List.of(rec), 0, null, "history.csv", "history.csv");
            JTable t = h.getTable();
            boolean seen = false;
            for (int c = 0; c < t.getColumnCount(); c++) {
                Component cell = t.prepareRenderer(t.getCellRenderer(0, c), 0, c);
                JLabel l = (JLabel) cell;
                assertFalse(drawnAsHtml(l), "column " + c + " '" + l.getText() + "' is drawn as markup");
                seen |= HUGE.equals(l.getText());
            }
            assertTrue(seen, "the winner's name is in the row as typed");
        }

        @Test
        @DisplayName("an ordinary name still looks the same: plain text, nothing changed")
        void ordinaryName() {
            GamePanel p = screen(Difficulty.MEDIUM, "Samir Elias");
            Player s = first(p, "Samir Elias");
            p.setTurn(s, "Roll the die");
            layoutAll(p);
            assertEquals("Samir Elias - Roll the die", p.getTurnText());
            assertTrue(fits(p.statusLine()));
            sidePanelFits(p);
        }
    }
}
