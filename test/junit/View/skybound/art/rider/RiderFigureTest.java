package View.skybound.art.rider;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.PlayerColor;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.LightBase;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The birds as plain numbers, without a window. */
class RiderFigureTest {

    private static final Color OWN = Color.web("#2558A5");

    @Test
    @DisplayName("every player colour has its own bird")
    void oneBirdForEveryColour() {
        Set<Rider> seen = EnumSet.noneOf(Rider.class);
        for (PlayerColor c : PlayerColor.values()) {
            assertTrue(seen.add(Rider.of(c)));
            assertEquals(c, Rider.of(c).color());
        }
    }

    @Test
    @DisplayName("the same input gives the same pose, whatever was shown before and in another figure")
    void samePose() {
        for (Rider r : Rider.values()) {
            RiderFigure one = new RiderFigure(r, OWN);
            RiderFigure two = new RiderFigure(r, OWN);
            one.pose(Mood.CALM, Mood.STRIKE, .4, 3.3);
            double[] first = one.state();
            one.pose(Mood.SAD, Mood.PROUD, .7, 9);
            assertFalse(Arrays.equals(first, one.state()), r + " did not move");
            one.pose(Mood.CALM, Mood.STRIKE, .4, 3.3);
            two.pose(Mood.CALM, Mood.STRIKE, .4, 3.3);
            assertArrayEquals(first, one.state(), r.title());
            assertArrayEquals(first, two.state(), r.title());
        }
    }

    @Test
    @DisplayName("every mood blends into every other without a broken number, and no bird grows out of its room")
    void blends() {
        for (Rider r : Rider.values()) {
            RiderFigure f = new RiderFigure(r, OWN);
            for (Mood a : Mood.values()) {
                for (Mood b : Mood.values()) {
                    for (double k : new double[]{0, .3, .6, 1}) {
                        f.pose(a, b, k, 12.7 * k);
                        for (double v : f.state()) {
                            assertTrue(Math.abs(v) < 95, () -> r + " " + a + " to " + b + " at " + k + ": " + v);
                        }
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("a blend starts at the first mood and ends at the second")
    void ends() {
        double[] out = new double[Feelings.COUNT];
        for (Mood a : Mood.values()) {
            for (Mood b : Mood.values()) {
                Feelings.blend(a, b, 0, 0, out);
                for (int i = 0; i < out.length; i++) {
                    assertEquals(Feelings.at(a, i), out[i], 1e-9);
                }
                Feelings.blend(a, b, 1, 0, out);
                for (int i = 0; i < out.length; i++) {
                    assertEquals(Feelings.at(b, i), out[i], 1e-9);
                }
            }
        }
    }

    @Test
    @DisplayName("the head leads, the wings follow and the crest comes last")
    void overlap() {
        double[] out = new double[Feelings.COUNT];
        Feelings.blend(Mood.CALM, Mood.STRIKE, .4, 0, out);
        double beak = out[Feelings.BEAK];
        double wing = out[Feelings.LEFT];
        double crest = (out[Feelings.CREST] - Feelings.at(Mood.CALM, Feelings.CREST))
                / (1 - Feelings.at(Mood.CALM, Feelings.CREST));
        assertTrue(beak > wing && wing > crest && crest > 0, beak + " " + wing + " " + crest);
    }

    @Test
    @DisplayName("a wrong blend or time is taken as a still picture")
    void wrongNumbers() {
        RiderFigure f = new RiderFigure(Rider.CARDINAL, OWN);
        f.pose(Mood.CALM, Mood.SAD, 1, 0);
        double[] end = f.state();
        f.pose(Mood.CALM, Mood.SAD, Double.NaN, Double.NaN);
        assertArrayEquals(end, f.state());
        f.pose(Mood.CALM, Mood.SAD, 5, 0);
        assertArrayEquals(end, f.state());
    }

    @Test
    @DisplayName("the eyes blink now and then, are open at second 0 and most of the time")
    void blinks() {
        assertEquals(0, Feelings.blink(0));
        int shut = 0;
        int steps = 6000;
        for (int i = 0; i < steps; i++) {
            shut += Feelings.blink(i / 100.0) > .5 ? 1 : 0;
        }
        assertTrue(shut > steps / 100 && shut < steps / 10, shut + " of " + steps);
    }

    /** The lowest (1) or highest (-1) point; the bounds of a turned node would be larger than what is seen. */
    private static double reach(Node n, int way) {
        double far = way * -9;
        if (n instanceof MeshView v) {
            float[] p = ((TriangleMesh) v.getMesh()).getPoints().toArray(null);
            for (int i = 0; i < p.length; i += 3) {
                double y = v.localToScene(new Point3D(p[i], p[i + 1], p[i + 2])).getY();
                far = way > 0 ? Math.max(far, y) : Math.min(far, y);
            }
        } else if (n instanceof Parent g) {
            for (Node c : g.getChildrenUnmodifiable()) {
                double y = reach(c, way);
                far = way > 0 ? Math.max(far, y) : Math.min(far, y);
            }
        }
        return far;
    }

    @Test
    @DisplayName("a figure stays within its triangles and stands about two units tall on the ground")
    void budget() {
        for (Rider r : Rider.values()) {
            RiderFigure f = new RiderFigure(r, OWN);
            assertTrue(f.triangles() < 14_000, r + ": " + f.triangles());
            assertEquals(-RiderFigure.HEIGHT, reach(f.node(), -1), .12, r.title());
            for (Mood m : Mood.values()) {
                f.pose(m, m, 1, 0);
                assertEquals(0, reach(f.node(), 1), .05, r + " " + m + " goes into the ground");
            }
        }
    }

    @Test
    @DisplayName("no figure uses more than the three lights JavaFX can shine on one shape")
    void lights() {
        for (boolean night : new boolean[]{false, true}) {
            long direct = RiderFigure.lights(night).stream().filter(l -> !(l instanceof AmbientLight)).count();
            assertEquals(3, direct);
        }
        LightBase one = RiderFigure.lights(true).get(0);
        assertNotEquals(one, RiderFigure.lights(true).get(0), "a light can be in one scene only");
    }

    @Test
    @DisplayName("birds may be prepared on several threads, and only the last colours are kept")
    void prepared() throws InterruptedException {
        Thread[] helpers = new Thread[3];
        for (int i = 0; i < helpers.length; i++) {
            helpers[i] = new Thread(() -> RiderFigure.prepare(Rider.HOOPOE, Color.ORANGE));
            helpers[i].start();
        }
        for (Thread t : helpers) {
            t.join();
        }
        assertEquals(Blueprint.of(Rider.HOOPOE, Color.ORANGE), Blueprint.of(Rider.HOOPOE, Color.ORANGE));
        for (int i = 0; i < Blueprint.KEPT + 3; i++) {
            RiderFigure.prepare(Rider.CARDINAL, Color.gray(i / 20.0));
        }
        assertEquals(Blueprint.KEPT, Blueprint.kept());
    }
}
