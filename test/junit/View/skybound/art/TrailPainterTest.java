package View.skybound.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The trails' particles and their small pictures, without a screen. */
@DisplayName("Trail styles")
class TrailPainterTest {

    @ParameterizedTest
    @EnumSource(Look.Style.class)
    @DisplayName("every style paints at every age and leaves the brush as it was")
    void paints(Look.Style style) {
        GraphicsContext g = new Canvas(100, 100).getGraphicsContext2D();
        g.setGlobalAlpha(0.6);
        TrailPainter.prepare(style, Color.RED);
        for (int seed = -3; seed < 60; seed++) {
            for (double age : new double[]{-0.1, 0, 0.05, 0.4, 0.6, 0.8, 0.999, 1, Double.NaN}) {
                TrailPainter.paint(g, style, Color.RED, 50, 50, 20, age, seed);
                assertEquals(0.6, g.getGlobalAlpha());
                assertTrue(g.getTransform().isIdentity());
            }
        }
    }

    @Test
    @DisplayName("the main picture of each new set has light and dark parts, so it shows by day and by night")
    void contrast() {
        for (TrailSprites.Sheet set : List.of(TrailSprites.frost(), TrailSprites.stars(), TrailSprites.embers(),
                TrailSprites.leaves())) {
            double dark = 1;
            double light = 0;
            for (int i = 0; i < set.size()[0] * set.size()[0]; i++) {
                Color c = at(set, 0, i);
                if (c.getOpacity() > 0.8) {
                    double grey = 0.21 * c.getRed() + 0.72 * c.getGreen() + 0.07 * c.getBlue();
                    dark = Math.min(dark, grey);
                    light = Math.max(light, grey);
                }
            }
            assertTrue(dark < 0.45 && light > 0.65, dark + " to " + light);
        }
    }

    @Test
    @DisplayName("no picture is empty, cut off at its border, or a full block that would hide a square")
    void shape() {
        for (TrailSprites.Sheet set : List.of(TrailSprites.frost(), TrailSprites.stars(), TrailSprites.embers(),
                TrailSprites.leaves())) {
            for (int k = 0; k < set.size().length; k++) {
                int size = set.size()[k];
                double ink = 0;
                for (int i = 0; i < size * size; i++) {
                    double a = at(set, k, i).getOpacity();
                    ink += a;
                    if (i < size || i >= size * (size - 1) || i % size == 0 || i % size == size - 1) {
                        assertTrue(a < 0.35, "cut off at " + i % size + ", " + i / size);
                    }
                }
                assertTrue(ink > 0.05 * size * size && ink < 0.7 * size * size, "ink " + ink / size / size);
            }
        }
    }

    private static Color at(TrailSprites.Sheet set, int k, int i) {
        return set.image().getPixelReader().getColor(set.left()[k] + i % set.size()[k], i / set.size()[k]);
    }
}
