package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.Difficulty;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A question square on the Skybound board shows how hard its question is, before anyone lands on it. */
class QuestionSquareArtTest {

    @Test
    @DisplayName("easy is green, medium is yellow and hard is red (FR-28)")
    void coloursOfTheAssignment() {
        assertHue(90, 160, Difficulty.EASY);
        assertHue(40, 65, Difficulty.MEDIUM);
        assertHue(-15, 15, Difficulty.HARD);
    }

    @Test
    @DisplayName("the number of dots tells the levels apart without colour (NFR-08)")
    void dots() {
        assertEquals(1, BoardPainter.levelDots(Difficulty.EASY));
        assertEquals(2, BoardPainter.levelDots(Difficulty.MEDIUM));
        assertEquals(3, BoardPainter.levelDots(Difficulty.HARD));
    }

    private static void assertHue(double from, double to, Difficulty level) {
        Color c = BoardPainter.levelColor(level);
        double hue = c.getHue() > 180 ? c.getHue() - 360 : c.getHue();
        assertTrue(hue >= from && hue <= to && c.getSaturation() > .5, level + " has hue " + hue);
    }
}
