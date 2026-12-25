package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The flight behind the hawk: smooth, over the board, exact at the grab, and hidden while the scenes change. */
class HawkCamPathTest {

    private static final double CELL = 40;
    private static final Point2D TARGET = new Point2D(500, 420);

    private static HawkCamPath from(double angle) {
        return new HawkCamPath(TARGET.add(300 * Math.cos(angle), 300 * Math.sin(angle)), TARGET, CELL);
    }

    @Test
    @DisplayName("from every side the claws reach the piece exactly at the grab")
    void grab() {
        for (double a = 0; a < 6.3; a += 0.4) {
            HawkCamPath p = from(a);
            Point3D h = p.at(HawkCamPath.GRAB).hawk();
            assertEquals(TARGET.getX(), h.getX(), 1e-6);
            assertEquals(-TARGET.getY(), h.getZ(), 1e-6);
            assertEquals(-p.hold(), h.getY(), 1e-6);
            assertEquals(1, p.at(HawkCamPath.GRAB).pose().reach(), 0.05);
        }
    }

    @Test
    @DisplayName("hawk and camera never jump, and the camera stays above the board with the hawk in view")
    void smooth() {
        for (double a = 0; a < 6.3; a += 0.7) {
            HawkCamPath p = from(a);
            HawkCamPath.Moment before = p.at(0);
            for (double k = 0.002; k <= 1; k += 0.002) {
                HawkCamPath.Moment m = p.at(k);
                assertTrue(m.hawk().distance(before.hawk()) < 0.2 * CELL, "hawk at " + k);
                assertTrue(m.eye().distance(before.eye()) < 0.25 * CELL, "camera at " + k);
                assertTrue(m.eye().getY() <= -1.5 * CELL, "camera height at " + k);
                assertTrue(m.hawk().getY() < 0, "hawk height at " + k);
                if (k < HawkCamPath.CLOSED) {
                    Point3D see = m.look().subtract(m.eye());
                    double off = see.angle(m.hawk().subtract(m.eye()));
                    assertTrue(off < m.angle() / 2, "the hawk is " + off + " degrees off at " + k);
                }
                before = m;
            }
        }
    }

    @Test
    @DisplayName("the mist is closed at the start and when the board comes back, open in between and at the end")
    void mist() {
        HawkCamPath p = from(1);
        assertEquals(1, p.at(0).mist(), 1e-9);
        assertEquals(1, p.at(HawkCamPath.CLOSED).mist(), 1e-9);
        assertEquals(0, p.at(1).mist(), 1e-9);
        for (double k = 0.12; k < 0.92; k += 0.01) {
            assertEquals(0, p.at(k).mist(), 1e-9);
        }
    }

    @Test
    @DisplayName("the flight takes about six seconds, never stands still, and is slowest at the catch")
    void slowMotion() {
        assertEquals(6, HawkCamPath.SECONDS, 0.6);
        assertEquals(0, HawkCamPath.wayAt(0), 1e-9);
        assertEquals(1, HawkCamPath.wayAt(99), 1e-9);
        double before = 0;
        for (double t = 0.02; t < HawkCamPath.SECONDS; t += 0.02) {
            double k = HawkCamPath.wayAt(t);
            assertTrue(k > before);
            before = k;
        }
        double grab = HawkCamPath.secondsAt(HawkCamPath.GRAB);
        assertEquals(HawkCamPath.GRAB, HawkCamPath.wayAt(grab), 1e-3);
        assertTrue(HawkCamPath.wayAt(grab) - HawkCamPath.wayAt(grab - 0.1) < 0.5 * HawkCamPath.wayAt(0.1));
    }

    @Test
    @DisplayName("the speed goes 1, 2, 3 and back, also from an older settings file")
    void speeds() {
        ViewSettings s = ViewSettings.defaults();
        assertEquals(2, s.faster().times());
        assertEquals(3, s.faster().faster().times());
        assertEquals(1, s.faster().faster().faster().times());
        assertEquals(2, s.withSpeed(1.75).times());
        assertEquals(0.5, s.faster().dur(1), 1e-9);
    }

    @Test
    @DisplayName("a capture on the taker's own doorstep still has a direction")
    void near() {
        HawkCamPath.Moment m = new HawkCamPath(TARGET, TARGET, CELL).at(0.4);
        assertTrue(Double.isFinite(m.heading()) && Double.isFinite(m.eye().getX()));
    }
}
