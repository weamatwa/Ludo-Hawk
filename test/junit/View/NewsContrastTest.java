package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Player;
import Model.PlayerColor;
import java.awt.Color;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * T2.10 Stage B finding B-1: the news line in the turn card is 13 px text on the white card, so every color it uses
 * must reach WCAG AA contrast (4.5:1). The capture line keeps the capturer's color: the same hue, only darker.
 */
@DisplayName("News line contrast (T2.10, WCAG AA)")
class NewsContrastTest {

    private static GamePanel screen(Player a, Player b) {
        GamePanel p = new GamePanel();
        p.showGame(BoardFactory.create(Difficulty.EASY, new Random(1)), List.of(a, b), Difficulty.EASY);
        return p;
    }

    private static float hue(Color c) {
        return Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null)[0];
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(PlayerColor.class)
    @DisplayName("a capture is told in a darker shade of the capturer's color that reads at 4.5:1 or more")
    void captureColors(PlayerColor color) {
        Player capturer = new Player("Mor", color);
        GamePanel p = screen(capturer, new Player("Noy", PlayerColor.values()[(color.ordinal() + 1) % 4]));
        p.showCaptureNews(capturer, null);
        Color shown = p.newsLine().getForeground();
        Color base = Theme.of(color);
        double ratio = GamePanel.contrast(shown, Theme.SURFACE);
        assertTrue(ratio >= 4.5, color + " news reads at " + ratio + ":1");
        assertEquals(hue(base), hue(shown), 0.01, "still the player's color, only darker");
        if (GamePanel.contrast(Theme.darker(base, 0.15), Theme.SURFACE) >= 4.5) {
            assertEquals(Theme.darker(base, 0.15), shown, "a color that already read well is unchanged");
        }
    }

    @Test
    @DisplayName("yellow (2.76:1 before) is darkened just enough, not more")
    void yellowJustEnough() {
        Color shown = GamePanel.readableShade(Theme.YELLOW);
        assertTrue(GamePanel.contrast(Theme.darker(Theme.YELLOW, 0.15), Theme.SURFACE) < 4.5, "the finding: 15% darker isn't enough");
        assertTrue(GamePanel.contrast(shown, Theme.SURFACE) >= 4.5);
        boolean minimal = false;
        for (int step = 3; step <= 20; step++) {
            if (Theme.darker(Theme.YELLOW, step * 0.05).equals(shown)) {
                minimal = step == 3 || GamePanel.contrast(Theme.darker(Theme.YELLOW, (step - 1) * 0.05), Theme.SURFACE) < 4.5;
            }
        }
        assertTrue(minimal, "the lightest 5% step that passes");
    }

    @Test
    @DisplayName("right and wrong answers read at 4.5:1 or more too")
    void answerColors() {
        Player mor = new Player("Mor", PlayerColor.YELLOW);
        GamePanel p = screen(mor, new Player("Noy", PlayerColor.GREEN));
        p.showAnswerNews(mor, true, 2);
        assertTrue(GamePanel.contrast(p.newsLine().getForeground(), Theme.SURFACE) >= 4.5);
        p.showAnswerNews(mor, false, 2);
        assertTrue(GamePanel.contrast(p.newsLine().getForeground(), Theme.SURFACE) >= 4.5);
    }
}
