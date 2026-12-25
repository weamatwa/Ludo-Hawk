package View.skybound.app;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrikeLayoutTest {

    private static final double[][] WINDOWS = {{1024, 640}, {1280, 720}, {1366, 768}, {1920, 1080}};
    private static final double[] SCALES = {0.9, 1, 1.4};

    @Test
    @DisplayName("the places for the words are inside the band and inside the window at every size and scale")
    void wordsInside() {
        for (double[] w : WINDOWS) {
            for (double scale : SCALES) {
                StrikeLayout at = new StrikeLayout(w[0], w[1], scale);
                for (Rectangle2D box : List.of(at.speech(), at.answer())) {
                    assertTrue(box.getWidth() > w[0] * 0.2);
                    assertTrue(box.getMinY() > -at.tall() / 2 && box.getMaxY() < at.tall() / 2);
                    for (double x : new double[]{box.getMinX(), box.getMaxX()}) {
                        for (double y : new double[]{box.getMinY(), box.getMaxY()}) {
                            Point2D p = at.inWindow(x, y);
                            assertTrue(p.getX() >= 0 && p.getX() <= w[0] && p.getY() >= 0 && p.getY() <= w[1],
                                    p + " in " + w[0] + "x" + w[1]);
                        }
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("each player's words stay on their own side of the cut")
    void ownSide() {
        for (double[] w : WINDOWS) {
            StrikeLayout at = new StrikeLayout(w[0], w[1], 1.4);
            Rectangle2D mine = at.speech();
            Rectangle2D theirs = at.answer();
            assertTrue(mine.getMaxX() < at.cut(mine.getMaxY()));
            assertTrue(theirs.getMinX() > at.cut(theirs.getMinY()));
        }
    }

    @Test
    @DisplayName("words of any size fit after shrinking, and small words are not enlarged")
    void fits() {
        Rectangle2D box = new StrikeLayout(1024, 640, 1.4).speech();
        for (double wide : new double[]{40, 300, 900, 4000}) {
            for (double high : new double[]{10, 80, 300}) {
                double k = StrikeLayout.fit(wide, high, box);
                assertTrue(k > 0 && k <= 1);
                assertTrue(wide * k <= box.getWidth() + 1e-9 && high * k <= box.getHeight() + 1e-9);
            }
        }
        assertEquals(1, StrikeLayout.fit(40, 10, box));
        assertEquals(1, StrikeLayout.fit(0, 0, box));
    }

    @Test
    @DisplayName("the band covers the window from side to side and leaves the board free above and below")
    void coversTheWidth() {
        for (double[] w : WINDOWS) {
            StrikeLayout at = new StrikeLayout(w[0], w[1], 1);
            for (double y : new double[]{-at.tall() / 2, at.tall() / 2}) {
                assertTrue(at.inWindow(-at.length() / 2, y).getX() < 0);
                assertTrue(at.inWindow(at.length() / 2, y).getX() > w[0]);
            }
            assertTrue(at.inWindow(-w[0] / 2, -at.tall() / 2).getY() > 0);
            assertTrue(at.inWindow(w[0] / 2, at.tall() / 2).getY() < w[1]);
        }
    }

    @Test
    @DisplayName("the attacker stands left of the cut and the other rider right of it")
    void sides() {
        StrikeLayout at = new StrikeLayout(1280, 720, 1);
        assertTrue(at.attacker() < at.cut(at.tall() / 2) && at.victim() > at.cut(-at.tall() / 2));
    }
}
