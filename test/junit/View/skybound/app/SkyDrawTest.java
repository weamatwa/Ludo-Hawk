package View.skybound.app;

import View.skybound.app.SkyDraw.Plan;
import View.skybound.art.DieShape;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyDrawTest {

    private static final double[][] WINDOWS = {{1024, 640}, {1280, 800}, {1366, 768}, {1920, 1080}, {1024, 900}};

    /** Every window, text size, number of players and direction of reading. */
    private static List<Plan> plans() {
        List<Plan> out = new ArrayList<>();
        for (double[] w : WINDOWS) {
            for (double scale : new double[]{0.9, 1, 1.4}) {
                for (int n = 2; n <= 4; n++) {
                    out.add(Plan.of(w[0], w[1], scale, n, false));
                    out.add(Plan.of(w[0], w[1], scale, n, true));
                }
            }
        }
        return out;
    }

    /** The lowest point of the dish's rim, and its outermost ones. */
    private static Point3D rim(Plan p, int i, double angle) {
        double tip = Math.toRadians(SkyDraw.TIP);
        double r = 0.86;
        double z = r * Math.sin(angle);
        return p.place(i).add(SkyDraw.DISH).add(r * Math.cos(angle), z * -Math.sin(tip), z * Math.cos(tip));
    }

    @Test
    @DisplayName("riders, dishes and texts stay in the window and off each other, also when the camera has moved in")
    void nothingLeavesTheScreen() {
        for (Plan p : plans()) {
            for (int starter = 0; starter < p.players(); starter++) {
                for (double near : new double[]{0, 0.5, 1}) {
                    double[] middles = new double[p.players()];
                    for (int i = 0; i < p.players(); i++) {
                        double textBottom = p.headline() + p.headlineSize() * 0.6;
                        Point2D crest = p.project(p.place(i).add(0, -SkyDraw.CREST, 0), near, starter);
                        assertTrue(crest.getY() > textBottom, p + " crest " + crest);
                        for (double side : new double[]{-1.35, 1.35}) { // half-open wings
                            double x = p.project(p.place(i).add(side, -1.2, 0), near, starter).getX();
                            assertTrue(x > 0 && x < p.width(), p + " wing " + x);
                        }
                        for (int k = 0; k < 24; k++) {
                            Point2D at = p.project(rim(p, i, k * Math.PI / 12), near, starter);
                            assertTrue(at.getX() > 0 && at.getX() < p.width(), p + " dish " + at);
                            assertTrue(at.getY() < p.names() - p.nameSize() * 0.55, p + " dish " + at);
                        }
                        double x = p.project(p.place(i).add(SkyDraw.DISH), near, starter).getX();
                        middles[i] = p.inside(x, p.nameWidth());
                        assertTrue(middles[i] - p.nameWidth() / 2 >= 0);
                        assertTrue(middles[i] + p.nameWidth() / 2 <= p.width());
                    }
                    for (int i = 1; i < p.players(); i++) {
                        assertTrue(Math.abs(middles[i] - middles[i - 1]) > p.nameWidth(), p + " names touch");
                    }
                }
            }
            assertTrue(p.headline() - p.headlineSize() * 0.6 > 0);
            assertTrue(p.names() + p.nameSize() * 0.7 < p.height());
        }
    }

    @Test
    @DisplayName("the first player stands where reading begins")
    void order() {
        for (Plan p : plans()) {
            double step = p.place(1).getX() - p.place(0).getX();
            assertEquals(p.mirrored(), step < 0);
        }
    }

    @Test
    @DisplayName("before they rise and after they sink the stones are out of the window")
    void outOfSight() {
        for (Plan p : plans()) {
            for (int i = 0; i < p.players(); i++) {
                for (double t : new double[]{SkyDraw.RISE, SkyDraw.SECONDS - 0.15}) {
                    Point3D crest = p.place(i).add(0, SkyDraw.down(t, i) * p.below() - SkyDraw.CREST, 0);
                    assertTrue(p.project(crest, t > 2 ? 1 : 0, 0).getY() > p.height(), p + " at " + t);
                }
                Point3D die = p.place(i).add(SkyDraw.DISH).add(0, -p.above(), 0);
                assertTrue(p.project(die, 0, 0).getY() < -p.unit() * 0.7, p + " die begins in sight");
            }
        }
    }

    @Test
    @DisplayName("one die falls after the other, and all are at rest before the result")
    void oneAfterAnother() {
        for (int n = 2; n <= 4; n++) {
            for (int i = 0; i < n; i++) {
                assertTrue(SkyDraw.fall(i, n) + SkyDraw.THROW <= SkyDraw.RESULT + 1e-9);
                assertTrue(i == 0 || SkyDraw.fall(i, n) > SkyDraw.fall(i - 1, n));
                assertEquals(0, SkyDraw.thrown(SkyDraw.FALL, i, n), 1e-9);
            }
        }
    }

    @Test
    @DisplayName("a die falls without a jump, bounces twice, and lies still with its value up")
    void falls() {
        double before = SkyDraw.air(0, 7);
        assertEquals(7, before, 1e-9);
        int bounces = 0;
        boolean rising = false;
        for (int i = 1; i <= 2000; i++) {
            double now = SkyDraw.air(i / 2000.0, 7);
            assertTrue(now >= 0);
            assertTrue(Math.abs(now - before) < 0.03, "jump at " + i);
            if (now > before + 1e-9 && !rising) {
                bounces++;
            }
            rising = now > before + 1e-9;
            before = now;
        }
        assertEquals(2, bounces);
        int[] values = DieShape.values(6);
        for (int value = 1; value <= 6; value++) {
            DiceThrow roll = new DiceThrow(value, 6, 99 + value, 0.24);
            for (double t = SkyDraw.RESULT; t < SkyDraw.SECONDS; t += 0.1) {
                double u = SkyDraw.thrown(t, 3, 4);
                assertEquals(0, SkyDraw.air(u, 7), 1e-9);
                assertArrayEquals(roll.at(1).turn(), roll.at(u).turn(), 1e-12);
            }
            double[] m = roll.at(1).turn();
            double[][] out = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}};
            for (int f = 0; f < 6; f++) {
                double y = m[3] * out[f][0] + m[4] * out[f][1] + m[5] * out[f][2];
                assertEquals(values[f] == value, y < -0.99);
            }
        }
    }

    @Test
    @DisplayName("the first and the last picture are the clear board, and the veil never jumps")
    void veil() {
        assertEquals(0, SkyDraw.veil(0));
        assertEquals(0, SkyDraw.veil(SkyDraw.SECONDS));
        for (double t = SkyDraw.VEIL_IN; t <= SkyDraw.SINK; t += 0.05) {
            assertEquals(1, SkyDraw.veil(t), 1e-9);
        }
        for (double t = 0; t < SkyDraw.SECONDS; t += 1 / 60.0) {
            assertTrue(Math.abs(SkyDraw.veil(t + 1 / 60.0) - SkyDraw.veil(t)) < 0.06);
        }
    }

    @Test
    @DisplayName("everyone else looks at the starter")
    void glances() {
        Plan p = Plan.of(1280, 800, 1, 4, false);
        assertEquals(0, SkyDraw.glance(p, 2, 2));
        // a turn below zero is toward the viewer's right
        assertTrue(SkyDraw.glance(p, 0, 2) < 0 && SkyDraw.glance(p, 1, 2) < 0);
        assertTrue(SkyDraw.glance(p, 3, 2) > 0);
    }

    @Test
    @DisplayName("a player's colour can always be read on the sky, by day and by night")
    void readable() {
        for (String sky : new String[]{"#B5D3EA", "#F6EDDC", "#0B1630", "#2C3F63"}) {
            for (String own : new String[]{"#08765E", "#B6690D", "#2558A5", "#A43249"}) {
                Color made = SkyDraw.legible(Color.web(own), Color.web(sky));
                assertTrue(SkyDraw.contrast(made, Color.web(sky)) >= 4.5, own + " on " + sky);
            }
        }
    }
}
