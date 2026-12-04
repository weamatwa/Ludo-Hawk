package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Player;
import Model.PlayerColor;
import java.awt.Component;
import java.awt.Container;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.List;
import java.util.Random;
import javax.swing.JLabel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T2.10 Stage A: names may be 30 characters long (FR-02), but the roll line under the dice and the news line in the
 * turn card must still show what the roll is worth (FR-09) and who captured whom (FR-18), on the smallest window
 * (1000x700, the panel then 984x661). A long name is shortened with "..."; the rest of the line never is.
 */
@DisplayName("Long player names on the game screen (T2.10)")
class LongNameLinesTest {

    private static final String WIDE_30 = "W".repeat(30);

    private static GamePanel screen(Player first, Player second) {
        GamePanel panel = new GamePanel();
        panel.showGame(BoardFactory.create(Difficulty.HARD, new Random(1)), List.of(first, second), Difficulty.HARD);
        panel.setSize(984, 661);
        layoutAll(panel);
        return panel;
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component k : c.getComponents()) {
            if (k instanceof Container cc) {
                layoutAll(cc);
            }
        }
    }

    private static boolean fits(JLabel label) {
        Insets in = label.getInsets();
        return label.getWidth() > 0 && label.getFontMetrics(label.getFont()).stringWidth(label.getText())
                <= label.getWidth() - in.left - in.right;
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Mor", "Samir Elias", "Alexandra Montgomery", "WWWWWWWWWWWWWWWWWWWWWWWWWWWWWW"})
    @DisplayName("the roll line always shows what the roll is worth; only a name too long for the line is shortened")
    void rollLine(String name) {
        Player roller = new Player(name, PlayerColor.GREEN);
        GamePanel p = screen(roller, new Player("Noy", PlayerColor.YELLOW));
        String worth = "5 × (6 − 1) = 25 squares";
        p.setDice(roller, 5, 6, worth);
        layoutAll(p);
        JLabel line = p.rollLine();
        String whole = name + " rolled " + worth;
        assertTrue(fits(line), "'" + line.getText() + "' fits in " + line.getWidth() + " px");
        assertTrue(line.getText().endsWith(" rolled " + worth), line.getText());
        assertEquals(whole, p.getRollText(), "the full line is kept");
        assertEquals(whole, line.getToolTipText(), "and is in the tooltip");
        if (line.getFontMetrics(line.getFont()).stringWidth(whole) <= line.getWidth()) {
            assertEquals(whole, line.getText(), "a name that fits is not shortened");
        } else {
            assertTrue(line.getText().startsWith(name.substring(0, 1)) && line.getText().contains("..."), line.getText());
        }
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Noy", "Alexandra Montgomery", "WWWWWWWWWWWWWWWWWWWWWWWWWWWWWW"})
    @DisplayName("the capture line keeps both players and the word captured, however long the names")
    void captureLine(String name) {
        Player capturer = new Player(name, PlayerColor.GREEN);
        Player victim = new Player(WIDE_30, PlayerColor.YELLOW);
        GamePanel p = screen(capturer, victim);
        p.showCaptureNews(capturer, victim);
        layoutAll(p);
        JLabel line = p.newsLine();
        assertTrue(fits(line), "'" + line.getText() + "' fits in " + line.getWidth() + " px");
        assertTrue(line.getText().contains(" captured ") && line.getText().endsWith("'s piece"), line.getText());
        assertTrue(line.getText().startsWith(name.substring(0, 1)), "the capturer is still named: " + line.getText());
        assertEquals(name + " captured " + WIDE_30 + "'s piece", p.getNews());
        assertEquals(p.getNews(), line.getToolTipText());
    }

    @ParameterizedTest(name = "correct = {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("the answer line keeps the result with a 30-character name")
    void answerLine(boolean correct) {
        Player player = new Player(WIDE_30, PlayerColor.GREEN);
        GamePanel p = screen(player, new Player("Noy", PlayerColor.YELLOW));
        p.showAnswerNews(player, correct, 2);
        layoutAll(p);
        JLabel line = p.newsLine();
        String result = correct ? " answered right, 2 squares forward" : " answered wrong, 2 squares back";
        assertTrue(fits(line), line.getText());
        assertTrue(line.getText().endsWith(result), line.getText());
        assertEquals(WIDE_30 + result, p.getNews());
        p.clearNews();
        assertEquals("", p.getNews());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Mor", "WWWWWWWWWWWWWWWWWWWWWWWWWWWWWW"})
    @DisplayName("with long lines shown, nothing in the side panel is cut off on the smallest window")
    void sidePanelStillFits(String name) {
        Player a = new Player(name, PlayerColor.GREEN);
        Player b = new Player(WIDE_30, PlayerColor.YELLOW);
        GamePanel p = screen(a, b);
        p.setDice(a, 6, 6, "6 × (6 − 1) = 30 squares");
        p.showCaptureNews(a, b);
        layoutAll(p);
        Rectangle side = p.getSidePanel().getBounds();
        for (Component c : p.getSidePanel().getComponents()) {
            Rectangle r = c.getBounds();
            assertTrue(r.y >= 0 && r.y + r.height <= side.height && r.x + r.width <= side.width, c + " inside " + side);
        }
        assertEquals(290, side.width, "the long lines don't widen the panel");
    }
}
