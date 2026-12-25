package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import View.skybound.art.Scenery;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The light behind the 3D board: where it is seen and where it must keep away. */
@DisplayName("The light behind the 3D board")
class VignetteTest {

    private static final double W = 1366;
    private static final double H = 768;
    private static final double SIDE = 690;

    private static Image picture(boolean night) {
        return Vignette.of(W, H, W / 2, H / 2, SIDE, Vignette.Tone.of(night, null));
    }

    private static Color at(Image p, double u, double v) {
        return p.getPixelReader().getColor((int) (u * (p.getWidth() - 1)), (int) (v * (p.getHeight() - 1)));
    }

    @Test
    @DisplayName("the corners' shade starts below the middle, so the buttons above stay on a clear sky")
    void cornersKeepAwayFromTheTop() {
        for (double u = 0; u <= 1; u += 0.1) {
            assertEquals(0, Vignette.corner(u, 0.03), 1e-9);
            assertEquals(0, Vignette.corner(u, 0.5), 1e-9);
        }
        assertTrue(Vignette.corner(0, 1) > 2 * Vignette.corner(0.5, 1));
        assertEquals(0, at(picture(false), 0.8, 0.03).getOpacity(), 0.02);
    }

    @Test
    @DisplayName("the board's shadow is strongest in its middle and gone before the names")
    void shadowStaysAroundTheBoard() {
        assertEquals(1, Vignette.under(0, 0), 1e-9);
        assertEquals(0, Vignette.under(-0.8, 0), 1e-9);
        assertEquals(0, Vignette.under(0, 0.7), 1e-9);
        for (double d = 0.05; d < 1; d += 0.05) {
            assertTrue(Vignette.under(d, 0) <= Vignette.under(d - 0.05, 0) + 1e-9);
        }
    }

    @Test
    @DisplayName("behind the names it is light by day and dark at night, and nothing covers the sun")
    void namesGetTheirGround() {
        assertEquals(1, Vignette.names(100, 230, 338, 0.3), 1e-9);
        assertEquals(0, Vignette.names(75, 54, 338, 0.01), 1e-9);
        assertEquals(0, Vignette.names(445, 230, 338, 0.4), 1e-9);
        assertTrue(at(picture(false), 0.1, 0.35).getBrightness() > 0.9);
        assertTrue(at(picture(true), 0.1, 0.35).getBrightness() < 0.25);
    }

    @Test
    @DisplayName("the picture is small, whatever the window, and every theme has its own colours")
    void smallPicture() {
        Image large = Vignette.of(1920, 1080, 960, 540, 970, Vignette.Tone.of(false, null));
        assertTrue(large.getWidth() * large.getHeight() < 100_000);
        for (String theme : new String[]{"sunset", "frost", "stars"}) {
            for (boolean night : new boolean[]{false, true}) {
                assertTrue(!Vignette.Tone.of(night, Scenery.of(theme, night)).equals(Vignette.Tone.of(night, null)));
            }
        }
    }
}
